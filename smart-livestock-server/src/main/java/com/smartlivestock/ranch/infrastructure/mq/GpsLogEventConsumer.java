package com.smartlivestock.ranch.infrastructure.mq;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.service.MovementProfileService;
import com.smartlivestock.ranch.application.signal.AlertCreatedEvent;
import com.smartlivestock.ranch.application.signal.SignalEventType;
import com.smartlivestock.ranch.application.signal.SignalLocationProjectionService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.LivestockMovementLog;
import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.InstallationInfo;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceBreachDetector;
import com.smartlivestock.shared.domain.MovementPhysics;
import org.springframework.context.ApplicationEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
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

    private final ObjectMapper objectMapper;
    private final IoTQueryPort ioTQueryPort;
    private final LivestockRepository livestockRepository;
    private final FenceRepository fenceRepository;
    private final AlertRepository alertRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final FenceBreachDetector fenceBreachDetector;
    private final SignalLocationProjectionService locationProjectionService;
    private final SignalRevisionService signalRevisionService;
    private final LivestockMovementLogRepository movementLogRepository;
    private final MovementProfileService movementProfileService;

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
            Livestock livestock = livestockRepository.findById(livestockId).orElse(null);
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

            // Heading of this drift step, from the previous raw fix (which keeps
            // advancing while the credible position is held).
            Double stepBearing = null;
            if (!trusted && livestock.getLastFixLatitude() != null && livestock.getLastFixLongitude() != null) {
                double bearing = MovementPhysics.bearingDegrees(
                        livestock.getLastFixLatitude().doubleValue(), livestock.getLastFixLongitude().doubleValue(),
                        latitude.doubleValue(), longitude.doubleValue());
                // NaN: the same point reported again. It has no direction, so it
                // never satisfies the three-fixes-same-heading rule.
                stepBearing = Double.isNaN(bearing) ? null : bearing;
            }
            int streak = trusted ? 0 : livestock.getDriftStreak() + 1;
            Double previousBearing = livestock.getDriftPrevBearing();
            boolean sameHeading = !trusted && streak >= TRANSPORT_DRIFT_FIXES
                    && previousBearing != null && stepBearing != null
                    && MovementPhysics.headingDifference(previousBearing, stepBearing) <= HEADING_TOLERANCE_DEGREES;

            MovementState current = livestock.getMovementState();
            MovementState nextState = MovementState.next(current, trusted, continuous, sameHeading);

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
            livestock.recordDrift(trusted, stepBearing);
            livestockRepository.save(livestock);

            recordMovement(livestockId, farmId, deviceId, previousLatitude, previousLongitude,
                    previousAt, recordedAt, assessment, nextState, source);

            GpsCoordinate position = new GpsCoordinate(latitude, longitude);
            if (!MovementState.evaluatesAlerts(current, nextState, continuous)) {
                // Re-baseline: no exit to attribute. An animal that lands back
                // inside a fence is safe, so its open fence alerts are closed.
                log.debug("Fence alerts not evaluated for livestock [{}] - {} -> {} (speed {} m/s, threshold {})",
                        livestockId, current, nextState,
                        assessment.speedMps() == null ? "n/a" : String.format("%.1f", assessment.speedMps()),
                        String.format("%.1f", threshold));
                if (nextState.advancesPosition()) {
                    resolveIfInsideAnyFence(livestockId, farmId, position);
                }
                return;
            }

            boolean hasPrevious = previousLatitude != null && previousLongitude != null;
            GpsCoordinate previous = hasPrevious ? new GpsCoordinate(previousLatitude, previousLongitude) : null;
            evaluateFences(livestock, farmId, previous, hasPrevious, position, source);

        } catch (Exception e) {
            log.error("Failed to process GPS log message: {}", e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    private List<Fence> activeFences(Long farmId) {
        return fenceRepository.findByFarmId(farmId).stream().filter(Fence::isActive).toList();
    }

    private boolean insideAny(List<Fence> fences, GpsCoordinate position) {
        return fences.stream().anyMatch(fence -> fence.contains(position));
    }

    /** Close the animal's open fence alerts when the fix lands inside an active fence. */
    private void resolveIfInsideAnyFence(Long livestockId, Long farmId, GpsCoordinate position) {
        List<Fence> fences = activeFences(farmId);
        if (!fences.isEmpty() && insideAny(fences, position)) {
            autoResolveFenceAlerts(livestockId, farmId);
        }
    }

    /**
     * Fence evaluation under the exit-attribution rules. Only called for a
     * NORMAL → NORMAL trusted, continuous fix.
     *
     * @param previous    credible position before this fix, null on the first fix
     */
    private void evaluateFences(Livestock livestock, Long farmId, GpsCoordinate previous,
                                boolean hasPrevious, GpsCoordinate position, String source) {
        List<Fence> fences = activeFences(farmId);
        if (fences.isEmpty()) return;

        // Inside any active fence → safe: resolve everything, raise nothing.
        if (insideAny(fences, position)) {
            autoResolveFenceAlerts(livestock.getId(), farmId);
            return;
        }

        // First fix of the animal: nothing has been exited yet.
        if (!hasPrevious) return;

        // Fences the animal actually left on this fix.
        List<Fence> exited = fences.stream()
                .filter(fence -> fence.contains(previous))
                .toList();

        boolean inAnyBuffer = fences.stream().anyMatch(fence -> fence.containsBuffer(position));
        if (!inAnyBuffer) {
            // Open ground. Breach every fence left on this fix; when the exit
            // itself landed in a buffer on an earlier fix (approach warning),
            // escalate that warning now that the animal is fully out.
            List<Fence> breached = exited.isEmpty()
                    ? fencesWithActiveApproach(livestock.getId(), previous, fences)
                    : exited;
            for (Fence fence : breached) {
                createAlertIfNeeded(livestock, fence, AlertType.FENCE_BREACH,
                        Severity.CRITICAL, position, source);
            }
            if (!breached.isEmpty()) {
                // Only escalation to FENCE_BREACH supersedes FENCE_APPROACH.
                autoResolveOppositeTypeAlerts(livestock.getId(), breached);
            }
            return;
        }

        // Still inside some fence's buffer. A fix in the buffer of a fence the
        // animal did NOT just leave is a transition toward that paddock (no
        // alert, rule 1) — even when the buffers overlap and the fix is inside
        // the exited fence's buffer as well. Only a fence just left on this
        // fix, with no other fence ahead, raises the approach warning.
        boolean headingToAnotherPaddock = fences.stream()
                .anyMatch(fence -> !exited.contains(fence) && fence.containsBuffer(position));
        if (headingToAnotherPaddock) return;
        for (Fence fence : exited) {
            if (fenceBreachDetector.isApproaching(fence, position)) {
                createAlertIfNeeded(livestock, fence, AlertType.FENCE_APPROACH,
                        Severity.WARNING, position, source);
            }
        }
    }

    /**
     * Active fences of the animal carrying an unresolved FENCE_APPROACH alert
     * whose buffer held the previous credible fix — i.e. the animal really was
     * leaving that fence. Approach alerts left over from the per-fix fan-out
     * that preceded issue #23 were raised for fences the animal was never near;
     * those are not escalated when the animal is next seen in open ground.
     */
    private List<Fence> fencesWithActiveApproach(Long livestockId, GpsCoordinate previous, List<Fence> fences) {
        List<Long> approachFenceIds = alertRepository
                .findByLivestockIdAndTypeAndStatus(livestockId, AlertType.FENCE_APPROACH, AlertStatus.ACTIVE)
                .stream().map(Alert::getFenceId).toList();
        return fences.stream()
                .filter(fence -> approachFenceIds.contains(fence.getId()))
                .filter(fence -> previous != null && fence.containsBuffer(previous))
                .toList();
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
     * Auto-resolve all active fence alerts (FENCE_BREACH + FENCE_APPROACH) for a livestock.
     */
    private void autoResolveFenceAlerts(Long livestockId, Long farmId) {
        List<Alert> breachAlerts = alertRepository.findByLivestockIdAndTypeAndStatus(
                livestockId, AlertType.FENCE_BREACH, AlertStatus.ACTIVE);
        List<Alert> approachAlerts = alertRepository.findByLivestockIdAndTypeAndStatus(
                livestockId, AlertType.FENCE_APPROACH, AlertStatus.ACTIVE);

        for (Alert alert : breachAlerts) {
            alert.autoResolve();
            alertRepository.save(alert);
            signalRevisionService.bumpStatus(
                    farmId, SignalEventType.ALERT_CHANGED, "ALERT", alert.getId());
            log.info("Auto-resolved FENCE_BREACH alert [{}] for livestock [{}] - returned to safe zone",
                    alert.getId(), livestockId);
        }
        for (Alert alert : approachAlerts) {
            alert.autoResolve();
            alertRepository.save(alert);
            signalRevisionService.bumpStatus(
                    farmId, SignalEventType.ALERT_CHANGED, "ALERT", alert.getId());
            log.info("Auto-resolved FENCE_APPROACH alert [{}] for livestock [{}] - returned to safe zone",
                    alert.getId(), livestockId);
        }
    }

    /**
     * Create fence alert if there isn't already an active one for this livestock+fence+type.
     */
    private void createAlertIfNeeded(Livestock livestock, Fence fence, AlertType type,
                                      Severity severity, GpsCoordinate position, String source) {
        // Check for existing active alert of same type for this livestock
        List<Alert> existing = alertRepository.findByLivestockIdAndTypeAndStatus(
                livestock.getId(), type, AlertStatus.ACTIVE);
        // Only create if no existing alert for this specific fence
        boolean hasExistingForFence = existing.stream()
                .anyMatch(a -> fence.getId().equals(a.getFenceId()));
        if (hasExistingForFence) return;

        String typeLabel = type == AlertType.FENCE_BREACH ? "越出" : "接近";
        String messageKey = type == AlertType.FENCE_BREACH
                ? "alert.fence.breach" : "alert.fence.approach";
        String msg = String.format("牲畜 [%s] %s围栏 [%s]，位置: (%s, %s)",
                livestock.getLivestockCode(), typeLabel, fence.getName(),
                position.latitude(), position.longitude());
        Alert alert = new Alert(livestock.getFarmId(), livestock.getId(), fence.getId(),
                type, severity, msg);
        alert.setSource("DATAGEN".equals(source) ? "DATAGEN" : "RULE");
        alert.setMessageKey(messageKey);
        alert.setMessageArgs(toJson(List.of(
                livestock.getLivestockCode(),
                fence.getName(),
                position.latitude().toPlainString(),
                position.longitude().toPlainString()
        )));
        alertRepository.save(alert);
        signalRevisionService.bumpStatus(
                livestock.getFarmId(), SignalEventType.ALERT_CHANGED,
                "ALERT", alert.getId());
        eventPublisher.publishEvent(new AlertCreatedEvent(livestock.getFarmId(), alert.getId()));
        log.info("Created {} alert for livestock [{}] fence [{}]", type, livestock.getId(), fence.getId());
    }

    /**
     * When livestock transitions to FENCE_BREACH, auto-resolve any FENCE_APPROACH for same fence.
     * Vice versa is not needed since approach is a softer state.
     */
    private void autoResolveOppositeTypeAlerts(Long livestockId, List<Fence> fences) {
        // If livestock is now fully breaching, resolve any approach alerts for same fences
        List<Alert> approachAlerts = alertRepository.findByLivestockIdAndTypeAndStatus(
                livestockId, AlertType.FENCE_APPROACH, AlertStatus.ACTIVE);
        for (Alert alert : approachAlerts) {
            if (fences.stream().anyMatch(f -> f.getId().equals(alert.getFenceId()))) {
                alert.autoResolve();
                alertRepository.save(alert);
                signalRevisionService.bumpStatus(
                        alert.getFarmId(), SignalEventType.ALERT_CHANGED,
                        "ALERT", alert.getId());
                log.info("Auto-resolved FENCE_APPROACH [{}] - escalated to FENCE_BREACH", alert.getId());
            }
        }
    }

    private String toJson(List<String> args) {
        try {
            return objectMapper.writeValueAsString(args);
        } catch (Exception e) {
            return "[]";
        }
    }
}
