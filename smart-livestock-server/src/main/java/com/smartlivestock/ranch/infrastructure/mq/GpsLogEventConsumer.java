package com.smartlivestock.ranch.infrastructure.mq;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.fence.FenceAlertContext;
import com.smartlivestock.ranch.application.fence.FenceAlertEngine;
import com.smartlivestock.ranch.application.quality.StaticDriftGate;
import com.smartlivestock.ranch.application.quality.WindowedMotionClassifier;
import com.smartlivestock.ranch.application.service.MovementProfileService;
import com.smartlivestock.ranch.application.signal.SignalLocationProjectionService;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.model.LivestockMovementLog;
import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.ranch.domain.port.dto.InstallationInfo;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.shared.domain.MovementPhysics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * RocketMQ consumer: listens on "gps-log-updated" and evaluates each GPS fix
 * of an installed animal against the farm's fences under the movement rules
 * ruled on issue #23 (2026-11-30).
 *
 * <ul>
 *   <li>Safe inside the union: a fix inside any active fence resolves every
 *       fence alert of the animal and raises none.</li>
 *   <li>Exit attribution: a fence alert is only raised for fences the animal
 *       actually left on this fix (previous credible fix inside, current fix
 *       outside). Fences the fix merely happens to be outside do not fan out.</li>
 *   <li>Transition: a fix inside some fence's buffer (heading for that
 *       paddock) raises no breach; the breach fires only in open ground,
 *       outside every polygon and buffer.</li>
 *   <li>Plausibility is judged per animal against its own movement profile
 *       (species ceiling until learned). An implausible fix is GPS DRIFT: it
 *       never moves the credible position. Three drift fixes in a row whose
 *       last two steps head the same way make a TRANSPORT, tracked but not
 *       alerted; anything else stays DRIFT.</li>
 *   <li>Continuity broken by drift, transport or a gap longer than 12 h
 *       re-baselines the position without any alert (rulings R8 / D5); only
 *       a NORMAL → NORMAL trusted fix is evaluated against the fences.</li>
 *   <li>Stale or redelivered fixes (not newer than the latest processed fix)
 *       are skipped entirely.</li>
 * </ul>
 */
@Slf4j
@Component
@RocketMQMessageListener(
        topic = "gps-log-updated",
        consumerGroup = "ranch-gps-consumer"
)
@RequiredArgsConstructor
public class GpsLogEventConsumer implements RocketMQListener<String> {

    /** How far ahead of real time a fix stamp may hold the stale clock. */
    static final Duration FUTURE_FIX_TOLERANCE = Duration.ofMinutes(5);

    /** Ruling D4: two drift steps head "the same way" when this close. */
    static final double HEADING_TOLERANCE_DEGREES = 60.0;

    /** Ruling R5: this many drift fixes in a row, same heading, make a transport. */
    static final int TRANSPORT_DRIFT_FIXES = 3;

    /** P1 static gate: look at this many recent telemetry frames. */
    static final int STATIC_GATE_RECENT_FRAMES = 5;
    static final int STATIC_GATE_MIN_REST_FRAMES = 3;

    /**
     * OFF / SHADOW / ENFORCE. SHADOW is the production default: it logs the
     * decision but does not change alerts.
     */
    @Value("${smartlivestock.gps.static-gate.mode:SHADOW}")
    private String staticGateMode = "SHADOW";

    /**
     * P1.5 window-median evidence. The 26 h query runs only for suspicious
     * static frames (step 0 + rest accel + excursion >= 30 m), not every fix.
     */
    @Value("${smartlivestock.gps.window-motion.enabled:true}")
    private boolean windowMotionEnabled = true;

    private final ObjectMapper objectMapper;
    private final IoTQueryPort ioTQueryPort;
    private final LivestockRepository livestockRepository;
    private final IdentityQueryPort identityQueryPort;
    private final List<FenceAlertEngine> alertEngines;
    private final SignalLocationProjectionService locationProjectionService;
    private final LivestockMovementLogRepository movementLogRepository;
    private final MovementProfileService movementProfileService;
    private final DeviceGpsQualityRepository qualityRepository;

    @Override
    @Transactional
    public void onMessage(String message) {
        try {
            JsonNode root = objectMapper.readTree(message);

            Long deviceId = root.path("deviceId").asLong();
            BigDecimal latitude = new BigDecimal(root.path("latitude").asText());
            BigDecimal longitude = new BigDecimal(root.path("longitude").asText());

            // NIX-79/D6: historical backfill must not re-fire fence alerts or
            // rewrite the livestock's current position. Missing source means the
            // message predates the field → treat as AGENTIC_PLATFORM (original path).
            String source = root.path("source").isTextual()
                    ? root.path("source").asText() : "AGENTIC_PLATFORM";
            if ("MANUAL_IMPORT".equals(source)) {
                log.debug("Skipping MANUAL_IMPORT GPS log for device [{}] - no fence detection, no position update", deviceId);
                return;
            }

            // A null or out-of-range fix is no position at all (GpsNoFixRule):
            // it must neither move the animal nor count as a re-baseline.
            if (!MovementPhysics.isValidCoordinate(latitude, longitude)) {
                log.debug("Skipping GPS log for device [{}] - invalid coordinates ({}, {})",
                        deviceId, latitude, longitude);
                return;
            }

            log.debug("Processing GPS log for device [{}]", deviceId);

            InstallationInfo installation = ioTQueryPort.findActiveInstallation(deviceId).orElse(null);
            if (installation == null) {
                log.debug("No active installation for device [{}] - skipping", deviceId);
                return;
            }

            Long livestockId = installation.livestockId();
            // Serialize fixes per animal. Concurrent consumers otherwise read
            // the same previous position and the last commit wins, breaking
            // the movement log chain and moving the credible position to an
            // arbitrary frame of the burst.
            Livestock livestock = livestockRepository.findByIdForUpdate(livestockId).orElse(null);
            if (livestock == null) {
                log.warn("Livestock [{}] not found - skipping", livestockId);
                return;
            }

            Long farmId = livestock.getFarmId();
            Instant recordedAt = root.path("recordedAt").isTextual()
                    ? Instant.parse(root.path("recordedAt").asText())
                    : Instant.now();

            // Stale (out-of-order) or redelivered fix: a fix at or past this
            // moment was already processed. Compared against the raw latest
            // fix so a redelivered drift fix is dropped as well. Only that
            // clock: the credible position's time was stamped with the SERVER
            // clock before issue #23, and a device whose clock runs behind it
            // would otherwise lose every frame after the upgrade.
            Instant previousAt = livestock.getLastPositionAt();
            Instant latestProcessedAt = livestock.getLastFixAt();
            if (latestProcessedAt != null && !recordedAt.isAfter(latestProcessedAt)) {
                log.info("Skipping stale GPS log for livestock [{}] at {} (already processed through {})",
                        livestockId, recordedAt, latestProcessedAt);
                return;
            }

            BigDecimal previousRawLatitude = livestock.getLastFixLatitude();
            BigDecimal previousRawLongitude = livestock.getLastFixLongitude();
            GpsCoordinate previousRaw = previousRawLatitude != null && previousRawLongitude != null
                    ? new GpsCoordinate(previousRawLatitude, previousRawLongitude) : null;
            BigDecimal accuracy = root.path("accuracy").isNumber()
                    ? root.path("accuracy").decimalValue() : null;
            // #141: per-frame GNSS quality indicators. Null for legacy firmware
            // and for in-flight messages published before the fields existed.
            BigDecimal hdop = root.path("hdop").isNumber()
                    ? root.path("hdop").decimalValue() : null;
            Integer satelliteCount = root.path("satelliteCount").isNumber()
                    ? root.path("satelliteCount").intValue() : null;

            // Assess BEFORE the projection overwrites the credible position. The
            // ruler is the animal's own threshold: its learned profile, else the
            // species ceiling. The profile is only ever recomputed by the
            // scheduler, so this fix is judged by the picture that preceded it.
            BigDecimal previousLatitude = livestock.getLastLatitude();
            BigDecimal previousLongitude = livestock.getLastLongitude();
            double threshold = movementProfileService.thresholdFor(livestock);
            MovementPhysics.Assessment assessment = MovementPhysics.assess(
                    previousLatitude, previousLongitude, previousAt,
                    latitude, longitude, recordedAt, threshold);
            boolean trusted = assessment.trusted();
            // A speed can only be inferred from a previous credible fix at most
            // 12 h old; otherwise continuity is broken.
            boolean continuous = assessment.speedMps() != null;

            // P1 static-drift gate. SHADOW logs only; ENFORCE downgrades a
            // stationary-but-large-excursion fix to untrusted, so the DRIFT
            // state holds the credible position and no fence alert fires.
            // The motion evidence is queried once here and shared: the static
            // gate consumes the rest/step picture, the fence engine consumes
            // stepNumber for the graded first-frame exit (design §3.4) — the
            // query runs even when the gate mode is OFF.
            StaticDriftGate.Decision staticGate;
            Integer gradingStepNumber = null;
            try {
                var motionEvidence = assessment.distanceMeters() > 0
                        ? ioTQueryPort.findMotionEvidence(
                                deviceId, recordedAt, STATIC_GATE_RECENT_FRAMES)
                        : java.util.Optional.<com.smartlivestock.ranch.domain.port.dto.MotionEvidence>empty();
                gradingStepNumber = motionEvidence
                        .map(com.smartlivestock.ranch.domain.port.dto.MotionEvidence::stepNumber)
                        .orElse(null);
                staticGate = evaluateStaticGate(
                        deviceId, livestockId, recordedAt, assessment.distanceMeters(),
                        motionEvidence);
            } catch (RuntimeException e) {
                // SHADOW must not turn an evidence query failure into a lost
                // fix. Treat it as no evidence and keep the pre-gate path.
                log.warn("audit.gps.staticGate query failed device={} livestock={} treating as no evidence: {}",
                        deviceId, livestockId, e.toString());
                staticGate = noEvidence(assessment.distanceMeters());
            }
            boolean staticSuppressed = "ENFORCE".equalsIgnoreCase(staticGateMode)
                    && staticGate.suppress();
            boolean effectiveTrusted = trusted && !staticSuppressed;
            if (staticGate.suppress()) {
                log.info("audit.gps.staticGate device={} livestock={} mode={} excursion={}m envelope={}m restFrames={} windowStable={} windowDistance={}m suppress={}",
                        deviceId, livestockId, staticGateMode,
                        fmt(staticGate.excursionMeters()),
                        fmt(staticGate.envelopeMeters()),
                        staticGate.restFrameCount(), staticGate.windowStable(),
                        fmt(staticGate.windowShortToLongMeters()),
                        staticSuppressed);
            } else if (staticGate.staticEvidence()) {
                log.debug("audit.gps.staticGate evidence-only device={} livestock={} excursion={}m envelope={}m restFrames={} windowAvailable={} windowStable={} windowDistance={}m",
                        deviceId, livestockId, fmt(staticGate.excursionMeters()),
                        fmt(staticGate.envelopeMeters()), staticGate.restFrameCount(),
                        staticGate.windowAvailable(), staticGate.windowStable(),
                        fmt(staticGate.windowShortToLongMeters()));
            }

            // Heading of this drift step, from the previous raw fix (which keeps
            // advancing while the credible position is held).
            Double stepBearing = null;
            if (!effectiveTrusted && livestock.getLastFixLatitude() != null && livestock.getLastFixLongitude() != null) {
                double bearing = MovementPhysics.bearingDegrees(
                        livestock.getLastFixLatitude().doubleValue(), livestock.getLastFixLongitude().doubleValue(),
                        latitude.doubleValue(), longitude.doubleValue());
                // NaN: the same point reported again. It has no direction, so it
                // never satisfies the three-fixes-same-heading rule.
                stepBearing = Double.isNaN(bearing) ? null : bearing;
            }
            int streak = effectiveTrusted ? 0 : livestock.getDriftStreak() + 1;
            Double previousBearing = livestock.getDriftPrevBearing();
            boolean sameHeading = !effectiveTrusted && !staticSuppressed
                    && streak >= TRANSPORT_DRIFT_FIXES
                    && transportMovementEvidence(staticGate)
                    && previousBearing != null && stepBearing != null
                    && MovementPhysics.headingDifference(previousBearing, stepBearing) <= HEADING_TOLERANCE_DEGREES;

            MovementState current = livestock.getMovementState();
            MovementState nextState = MovementState.next(current, effectiveTrusted, continuous, sameHeading);

            // DRIFT keeps the credible position where it was; every other state advances it.
            if (nextState.advancesPosition()) {
                locationProjectionService.projectCurrentFix(
                        livestockId, farmId, deviceId, latitude, longitude, null, recordedAt, source);
                livestock.updatePosition(latitude, longitude, recordedAt);
            }
            // The raw fix always advances, so the next fix can be compared against it.
            // A fix stamped in the future must not hold the stale clock ahead of
            // real time for longer than the tolerance (device clock defect).
            Instant clockLimit = Instant.now().plus(FUTURE_FIX_TOLERANCE);
            livestock.recordFix(latitude, longitude,
                    recordedAt.isAfter(clockLimit) ? clockLimit : recordedAt);
            livestock.setMovementState(nextState);
            livestock.recordDrift(effectiveTrusted, stepBearing);
            livestockRepository.save(livestock);

            MovementPhysics.Assessment effectiveAssessment = new MovementPhysics.Assessment(
                    assessment.distanceMeters(), assessment.speedMps(), effectiveTrusted);
            recordMovement(livestockId, farmId, deviceId, previousLatitude, previousLongitude,
                    previousAt, recordedAt, effectiveAssessment, nextState, source);

            GpsCoordinate position = new GpsCoordinate(latitude, longitude);
            boolean hasPrevious = previousLatitude != null && previousLongitude != null;
            GpsCoordinate previous = hasPrevious ? new GpsCoordinate(previousLatitude, previousLongitude) : null;
            FenceAlertContext context = new FenceAlertContext(
                    livestock, farmId, deviceId, position, previous, previousRaw,
                    current, nextState, effectiveTrusted, continuous, previousAt,
                    recordedAt, source, accuracy, gradingStepNumber,
                    hdop, satelliteCount);
            FenceAlertEngine engine = engineFor(farmId);

            if (!MovementState.evaluatesAlerts(current, nextState, continuous)) {
                // Re-baseline: no continuous exit to attribute. The engine decides
                // whether the frame re-establishes or closes the open alerts.
                log.debug("Fence alerts not evaluated for livestock [{}] - {} -> {} (speed {} m/s, threshold {})",
                        livestockId, current, nextState,
                        assessment.speedMps() == null ? "n/a" : String.format("%.1f", assessment.speedMps()),
                        String.format("%.1f", threshold));
                engine.onRebaseline(context);
                return;
            }

            engine.onFix(context);

        } catch (Exception e) {
            log.error("Failed to process GPS log message: {}", e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    private StaticDriftGate.Decision evaluateStaticGate(Long deviceId, Long livestockId,
                                                        Instant recordedAt,
                                                        double excursionMeters,
                                                        java.util.Optional<com.smartlivestock.ranch.domain.port.dto.MotionEvidence> evidence) {
        if ("OFF".equalsIgnoreCase(staticGateMode) || excursionMeters <= 0
                || evidence == null || evidence.isEmpty()) {
            return noEvidence(excursionMeters);
        }
        DeviceGpsQuality quality = qualityRepository.findById(deviceId).orElse(null);
        BigDecimal deviceE = quality == null ? null : quality.getEP95M();
        StaticDriftGate.Decision base = StaticDriftGate.evaluate(
                evidence.get(), deviceE, excursionMeters, STATIC_GATE_MIN_REST_FRAMES);
        if (!windowMotionEnabled || !base.staticEvidence() || excursionMeters < 30) {
            return base;
        }

        // Only suspicious static frames pay for the 26 h query. A stable
        // window is the evidence that a 100 m single-frame spike is drift;
        // an unstable window vetoes suppression even if steps look rest.
        var points = ioTQueryPort.findGpsPointsByLivestockId(
                livestockId, recordedAt.minus(Duration.ofHours(26)), recordedAt);
        if (points == null || points.isEmpty()) {
            return base;
        }
        WindowedMotionClassifier.Result window =
                WindowedMotionClassifier.classify(points, recordedAt);
        log.info("audit.gps.windowMotion livestock={} state={} shortToLong={}m currentToShort={}m shortSamples={} longSamples={}",
                livestockId, window.state(),
                fmt(window.shortToLongMeters()),
                fmt(window.currentToShortMeters()),
                window.shortSamples(), window.longSamples());
        return StaticDriftGate.evaluate(
                evidence.get(), deviceE, excursionMeters, STATIC_GATE_MIN_REST_FRAMES, window);
    }

    private static StaticDriftGate.Decision noEvidence(double excursionMeters) {
        return new StaticDriftGate.Decision(
                false, false, excursionMeters, 0, 0, false, false, Double.NaN, null, null);
    }

    /**
     * TRANSPORT must not adopt a location on heading alone: a stationary LBS
     * fallback can repeat a far point with a steady heading. Only a positive
     * step count is trusted; a single acceleration spike (>=2 g) is noise.
     */
    private static boolean transportMovementEvidence(StaticDriftGate.Decision gate) {
        return gate.stepNumber() != null && gate.stepNumber() > 0;
    }

    private static String fmt(double meters) {
        return Double.isFinite(meters) ? String.format("%.1f", meters) : "n/a";
    }

    /**
     * Same transaction as the position update: a fix either advances the
     * animal and is recorded, or neither. Never swallowed here — catching a
     * persistence failure inside the transaction would still leave it
     * rollback-only, so a failed insert must fail the fix (RocketMQ redelivers).
     */
    private void recordMovement(Long livestockId, Long farmId, Long deviceId,
                                BigDecimal previousLatitude, BigDecimal previousLongitude,
                                Instant previousAt, Instant recordedAt,
                                MovementPhysics.Assessment assessment, MovementState state, String source) {
        // A re-baseline frame (no speed could be inferred: first fix or a gap
        // over 12 h) has no segment, and an untrusted fix covers no ground:
        // the distance is withheld, the implied speed is kept for analysis.
        // Both are capped to what the columns hold, so a fix a thousand
        // kilometres away or a millisecond apart can never overflow the row.
        boolean segment = assessment.speedMps() != null;
        BigDecimal distance = segment && assessment.trusted()
                ? scale(Math.min(assessment.distanceMeters(), MAX_DISTANCE_M), 2)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal speed = segment ? scale(Math.min(assessment.speedMps(), MAX_SPEED_MPS), 2) : null;
        movementLogRepository.save(new LivestockMovementLog(
                livestockId, deviceId, farmId,
                segment && previousLatitude != null && previousLongitude != null ? previousAt : null,
                recordedAt, distance, speed, state, source));
    }

    /** Column bounds: distance_m NUMERIC(8,2) and speed_mps NUMERIC(6,2). */
    static final double MAX_DISTANCE_M = 999_999.99;
    static final double MAX_SPEED_MPS = 9_999.99;

    private static BigDecimal scale(double value, int scale) {
        return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP);
    }

    /**
     * farms.alert_mode selects the engine. A missing farm row or an unknown
     * mode falls back to LEGACY: the rollout switch must never silently
     * change alert semantics on a data anomaly.
     */
    private FenceAlertEngine engineFor(Long farmId) {
        String mode = identityQueryPort.findFarmById(farmId)
                .map(FarmInfo::alertMode)
                .orElse("LEGACY");
        for (FenceAlertEngine engine : alertEngines) {
            if (engine.mode().equalsIgnoreCase(mode)) {
                return engine;
            }
        }
        log.warn("Unknown alert_mode '{}' for farm [{}]; using LEGACY", mode, farmId);
        return alertEngines.stream()
                .filter(engine -> "LEGACY".equals(engine.mode()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No LEGACY fence alert engine"));
    }
}
