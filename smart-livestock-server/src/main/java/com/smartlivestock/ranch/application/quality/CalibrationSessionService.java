package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.application.dto.CalibrationSessionDto;
import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.ranch.domain.port.dto.TrackDraftPoint;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.domain.MovementPhysics;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Lifecycle of one anchor-guided static calibration session (issue #141,
 * spec §3/§5, Task 7).
 *
 * <p>Frame handling is deliberately <em>lazy</em> (user ruling, consumer
 * untouched): session frames are never written incrementally — every read
 * recomputes the statistics straight from {@code gps_logs} over
 * {@code [started_at, now]}. The three background rulings ride on the same
 * lazy pass with no scheduler:</p>
 * <ul>
 *   <li>TTL — an IN_PROGRESS session older than
 *       {@code session-timeout-hours} becomes ABANDONED / SESSION_TIMEOUT
 *       on its next read/finish/abandon (B5);</li>
 *   <li>keep-in gauge — when the frame-cluster median drifts beyond
 *       {@value #LEFT_RADIUS_M} m of the anchor, the session is auto-terminated
 *       ABANDONED / LEFT_ANCHOR_RADIUS (the device has been carried away);</li>
 *   <li>finish — &ge; {@code staticMinFrames} collected frames writes the
 *       frame-median basis and the clamped [5, 50] spread P90, then
 *       synchronously recomputes the device quality row so the
 *       {@link StaticErrorResolver} priority-1 source takes effect
 *       immediately (§5.6 single authority).</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class CalibrationSessionService {

    /** Cluster median beyond this distance from the anchor → auto ABANDONED.
     *  Reachable only while the configured collect radius exceeds this gauge
     *  (lifecycle plan Task 12: the collect radius itself moved to the
     *  configurable {@code calibration-radius-m}, default 50 — with the
     *  default the radius cut already keeps every collected frame inside the
     *  gauge, and the abort fires only when an operator raises the radius,
     *  e.g. back to the 100 m rollback value). */
    static final double LEFT_RADIUS_M = 50.0;
    /** Nearest-rank percentile of the frame-to-basis spread. */
    static final double SPREAD_PERCENTILE = 0.90;

    static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    static final String STATUS_COMPLETED = "COMPLETED";
    static final String STATUS_ABANDONED = "ABANDONED";
    static final String STATUS_INSUFFICIENT = "INSUFFICIENT";

    static final String ABORT_LEFT_ANCHOR_RADIUS = "LEFT_ANCHOR_RADIUS";
    static final String ABORT_FRAMES_INSUFFICIENT = "FRAMES_INSUFFICIENT";
    static final String ABORT_MANUAL = "MANUAL";
    static final String ABORT_SESSION_TIMEOUT = "SESSION_TIMEOUT";

    private final DeviceCalibrationSessionRepository sessionRepository;
    private final IoTQueryPort iotQueryPort;
    private final GpsQualityProperties properties;
    private final DeviceGpsQualityRecomputeService recomputeService;
    private final IdentityQueryPort identityQueryPort;
    /** Plan Task 11: GNSS-link device tiering behind the GNSS-only window
     *  filter (spec §2.4, review ISS-06) — session window observation. */
    private final GnssLinkTierService gnssLinkTierService;

    // ── API surface ───────────────────────────────────────────────────────

    /**
     * Opens a session for one device. The device must be ACTIVE and belong
     * to the path farm's tenant; an installation is <em>not</em> required
     * any more — calibrating before binding is the intended flow since the
     * lifecycle plan 2026-12-19 Task 4 (spec §1.2 OQ1 option A), and the
     * session row carries the path farmId until a binding exists. A device
     * carries at most one IN_PROGRESS session at a time. This service path
     * is rancher-self-service only ({@code RANCHER_SESSION}); the admin
     * writeback ({@code ADMIN_SESSION},
     * {@code CalibrationWritebackAdapter}) never routes through here and
     * keeps its own installation-based skip logic.
     */
    @Transactional
    public CalibrationSessionDto create(Long farmId, Long deviceId,
                                        BigDecimal anchorLat, BigDecimal anchorLng,
                                        Long createdBy) {
        requireCalibratableDevice(deviceId, farmId);
        sessionRepository.findTopByDeviceIdAndStatusOrderByStartedAtDesc(
                        deviceId, STATUS_IN_PROGRESS)
                .ifPresent(existing -> {
                    throw new ApiException(ErrorCode.STATE_CONFLICT,
                            "error.calibrationSessionConflict");
                });

        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setDeviceId(deviceId);
        session.setFarmId(farmId);
        session.setAnchorLat(anchorLat);
        session.setAnchorLng(anchorLng);
        session.setStartedAt(Instant.now());
        session.setStatus(STATUS_IN_PROGRESS);
        session.setFrameCount(0);
        session.setSource("RANCHER_SESSION");
        session.setCreatedBy(createdBy);
        session.setCreatedAt(session.getStartedAt());
        DeviceCalibrationSession saved = sessionRepository.save(session);
        // The window [started_at, now] is empty at creation — no frame query.
        return CalibrationSessionDto.of(saved, CalibrationSessionDto.Stats.EMPTY);
    }

    /** Session detail with live statistics; runs the lazy rulings first. */
    @Transactional
    public CalibrationSessionDto getDetail(Long farmId, Long sessionId) {
        DeviceCalibrationSession session = requireSession(farmId, sessionId);
        Instant now = Instant.now();
        if (STATUS_IN_PROGRESS.equals(session.getStatus())) {
            if (isTimedOut(session, now)) {
                session = terminate(session, now, STATUS_ABANDONED, ABORT_SESSION_TIMEOUT, null);
            } else {
                CalibrationSessionDto.Stats stats = liveStats(session, now);
                if (isOffAnchor(stats)) {
                    session = terminate(session, now, STATUS_ABANDONED,
                            ABORT_LEFT_ANCHOR_RADIUS, stats.frameCount());
                } else {
                    return CalibrationSessionDto.of(session, stats);
                }
            }
        }
        return CalibrationSessionDto.of(session, persistedStats(session));
    }

    /**
     * Finishes a session. Only an IN_PROGRESS session that survived the lazy
     * rulings (not timed out, cluster median still within the anchor radius)
     * can finish — anything else is a 409. With enough frames the basis and
     * the clamped spread P90 are written, the session completes and the
     * device quality row is recomputed synchronously; with too few frames
     * the session ends INSUFFICIENT and nothing touches e_static.
     */
    @Transactional
    public CalibrationSessionDto finish(Long farmId, Long sessionId) {
        DeviceCalibrationSession session = requireSession(farmId, sessionId);
        Instant now = Instant.now();
        CalibrationSessionDto.Stats stats = null;
        if (STATUS_IN_PROGRESS.equals(session.getStatus())) {
            if (isTimedOut(session, now)) {
                session = terminate(session, now, STATUS_ABANDONED, ABORT_SESSION_TIMEOUT, null);
            } else {
                stats = liveStats(session, now);
                if (isOffAnchor(stats)) {
                    session = terminate(session, now, STATUS_ABANDONED,
                            ABORT_LEFT_ANCHOR_RADIUS, stats.frameCount());
                    stats = null;
                }
            }
        }
        if (!STATUS_IN_PROGRESS.equals(session.getStatus()) || stats == null) {
            throw new ApiException(ErrorCode.STATE_CONFLICT,
                    "error.calibrationSessionNotFinishable");
        }

        if (stats.frameCount() >= properties.getStaticMinFrames()) {
            session.setBasisLat(stats.basisLat());
            session.setBasisLng(stats.basisLng());
            session.setFrameCount(stats.frameCount());
            // Clamp [5, 50] — same authority as every other static write.
            session.setEP90M(GpsQualityProperties.clampStatic(
                    BigDecimal.valueOf(stats.scatterP90M())));
            session.setStatus(STATUS_COMPLETED);
            session.setEndedAt(now);
            session = sessionRepository.save(session);
            // §5.6 single authority: make the priority-1 session value take
            // effect immediately instead of waiting for the nightly recompute.
            recomputeService.recompute(session.getDeviceId());
        } else {
            session = terminate(session, now, STATUS_INSUFFICIENT,
                    ABORT_FRAMES_INSUFFICIENT, stats.frameCount());
        }
        return CalibrationSessionDto.of(session, persistedStats(session));
    }

    /**
     * Manual abandon. The lazy rulings run first: a session that has already
     * timed out or left the anchor radius keeps that abort reason instead of
     * being overwritten with MANUAL. Abandoning a terminal session is a
     * no-op that returns its persisted state.
     */
    @Transactional
    public CalibrationSessionDto abandon(Long farmId, Long sessionId) {
        DeviceCalibrationSession session = requireSession(farmId, sessionId);
        Instant now = Instant.now();
        if (STATUS_IN_PROGRESS.equals(session.getStatus())) {
            if (isTimedOut(session, now)) {
                session = terminate(session, now, STATUS_ABANDONED, ABORT_SESSION_TIMEOUT, null);
            } else {
                CalibrationSessionDto.Stats stats = liveStats(session, now);
                String abortReason = isOffAnchor(stats)
                        ? ABORT_LEFT_ANCHOR_RADIUS : ABORT_MANUAL;
                session = terminate(session, now, STATUS_ABANDONED,
                        abortReason, stats.frameCount());
            }
        }
        return CalibrationSessionDto.of(session, persistedStats(session));
    }

    // ── lazy rulings ──────────────────────────────────────────────────────

    /** TTL: IN_PROGRESS for longer than {@code session-timeout-hours}. */
    private boolean isTimedOut(DeviceCalibrationSession session, Instant now) {
        Duration timeout = Duration.ofHours(properties.getSessionTimeoutHours());
        return Duration.between(session.getStartedAt(), now).compareTo(timeout) > 0;
    }

    /** Keep-in gauge: cluster median beyond {@value #LEFT_RADIUS_M} m of the anchor. */
    private static boolean isOffAnchor(CalibrationSessionDto.Stats stats) {
        return stats.anchorDistanceM() != null && stats.anchorDistanceM() > LEFT_RADIUS_M;
    }

    private DeviceCalibrationSession terminate(DeviceCalibrationSession session,
                                               Instant endedAt,
                                               String status,
                                               String abortReason,
                                               Integer frameCount) {
        session.setStatus(status);
        session.setAbortReason(abortReason);
        session.setEndedAt(endedAt);
        if (frameCount != null) {
            session.setFrameCount(frameCount);
        }
        return sessionRepository.save(session);
    }

    // ── statistics ────────────────────────────────────────────────────────

    /**
     * Live statistics over [started_at, now]: gps_logs frames within the
     * configured {@code calibration-radius-m} of the anchor (lifecycle plan
     * Task 12, spec §2.5 — the same single configured value the passive
     * near-point estimator and the admin writeback cut with), their
     * component-wise median (the basis) and the nearest-rank P90 of the
     * frame-to-basis distances. Null-coordinate frames never join the
     * cluster.
     *
     * <p>Lifecycle spec §2.4 (plan Task 11): the GNSS-only filter applies
     * ONLY to GNSS-tier devices — tiered over the session window itself
     * ([started_at, now], review ISS-06) with NO effective_since bound (the
     * session is its own trust evidence, spec §2.6 note). A LEGACY device
     * (old firmware: zero hdop frames in the window) passes
     * {@code gnssOnlyFrames=false} and calibrates byte-for-byte as before —
     * the session chain never depends on hdop being present.</p>
     */
    private CalibrationSessionDto.Stats liveStats(DeviceCalibrationSession session, Instant now) {
        boolean gnssOnlyFrames = gnssLinkTierService.filterAppliesOverGpsLogs(
                session.getDeviceId(), session.getStartedAt(), now);
        List<TrackDraftPoint> frames = iotQueryPort.findTrackPoints(
                session.getDeviceId(), session.getStartedAt(), now, gnssOnlyFrames);
        double anchorLat = session.getAnchorLat().doubleValue();
        double anchorLng = session.getAnchorLng().doubleValue();
        List<TrackDraftPoint> collected = new ArrayList<>(frames.size());
        for (TrackDraftPoint frame : frames) {
            if (frame.lat() == null || frame.lng() == null) {
                continue;
            }
            double distance = MovementPhysics.haversineMeters(
                    frame.lat().doubleValue(), frame.lng().doubleValue(), anchorLat, anchorLng);
            if (distance <= properties.getCalibrationRadiusM()) {
                collected.add(frame);
            }
        }
        if (collected.isEmpty()) {
            return CalibrationSessionDto.Stats.EMPTY;
        }
        List<Double> lats = new ArrayList<>(collected.size());
        List<Double> lngs = new ArrayList<>(collected.size());
        for (TrackDraftPoint frame : collected) {
            lats.add(frame.lat().doubleValue());
            lngs.add(frame.lng().doubleValue());
        }
        double basisLat = median(lats);
        double basisLng = median(lngs);
        List<Double> distances = new ArrayList<>(collected.size());
        for (TrackDraftPoint frame : collected) {
            distances.add(MovementPhysics.haversineMeters(
                    frame.lat().doubleValue(), frame.lng().doubleValue(), basisLat, basisLng));
        }
        double scatterP90 = HistoricalRestQualityProvider.percentile(distances, SPREAD_PERCENTILE);
        double anchorDistance = MovementPhysics.haversineMeters(basisLat, basisLng, anchorLat, anchorLng);
        return new CalibrationSessionDto.Stats(
                collected.size(),
                BigDecimal.valueOf(basisLat),
                BigDecimal.valueOf(basisLng),
                scatterP90,
                anchorDistance);
    }

    /**
     * Terminal sessions replay their persisted row: frame count and basis
     * come from the columns, the spread is the stored (clamped) e_p90 and
     * the anchor distance is derived from the basis — no second gps_logs
     * query for a state that no longer changes.
     */
    private static CalibrationSessionDto.Stats persistedStats(DeviceCalibrationSession session) {
        if (session.getBasisLat() == null || session.getBasisLng() == null) {
            return new CalibrationSessionDto.Stats(
                    session.getFrameCount() == null ? 0 : session.getFrameCount(),
                    null, null, null, null);
        }
        Double anchorDistance = MovementPhysics.haversineMeters(
                session.getBasisLat().doubleValue(), session.getBasisLng().doubleValue(),
                session.getAnchorLat().doubleValue(), session.getAnchorLng().doubleValue());
        Double scatterP90 = session.getEP90M() != null ? session.getEP90M().doubleValue() : null;
        return new CalibrationSessionDto.Stats(
                session.getFrameCount() == null ? 0 : session.getFrameCount(),
                session.getBasisLat(),
                session.getBasisLng(),
                scatterP90,
                anchorDistance);
    }

    /** Component-wise median (average of the two middles on even sizes). */
    private static double median(List<Double> values) {
        List<Double> sorted = new ArrayList<>(values);
        java.util.Collections.sort(sorted);
        int size = sorted.size();
        if (size % 2 == 1) {
            return sorted.get(size / 2);
        }
        return (sorted.get(size / 2 - 1) + sorted.get(size / 2)) / 2.0;
    }

    // ── guards ────────────────────────────────────────────────────────────

    /** Farm-scoped read: unknown id and foreign farm answer identically. */
    private DeviceCalibrationSession requireSession(Long farmId, Long sessionId) {
        DeviceCalibrationSession session = sessionId == null ? null
                : sessionRepository.findById(sessionId).orElse(null);
        if (session == null || !farmId.equals(session.getFarmId())) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                    "error.calibrationSessionNotFound");
        }
        return session;
    }

    /**
     * Session create gate (lifecycle plan 2026-12-19 Task 4, spec §1.2).
     * Order matters and is deliberately conservative:
     * <ol>
     *   <li>unknown device → the same DEVICE_NOT_ACTIVE answer as before
     *       (no change to the legacy rejection path);</li>
     *   <li>tenant affinity (review ISS-08, OQ12 minimal caliber): a device
     *       that provably belongs to another tenant — or carries no tenant —
     *       answers 404 {@code error.deviceNotFound} like
     *       {@code AppResourceOwnershipGuard.requireDeviceInTenant} (no
     *       existence/state leak). Checked BEFORE the ACTIVE gate so a
     *       foreign device never reveals whether it is active;</li>
     *   <li>own non-ACTIVE device → DEVICE_NOT_ACTIVE (unchanged);</li>
     *   <li>no installation requirement: bind-before-calibrate is the
     *       released flow (OQ1 option A — session {@code farm_id} carries
     *       the path value; the binding gate never compares the session
     *       farm against the binding farm). The old "active installation
     *       required" rule survives only on the admin writeback path,
     *       which does not route through this service.</li>
     * </ol>
     */
    private void requireCalibratableDevice(Long deviceId, Long farmId) {
        String status = iotQueryPort.findDeviceLifecycleStatus(deviceId).orElse(null);
        if (status == null) {
            throw new ApiException(ErrorCode.DEVICE_NOT_ACTIVE,
                    "error.calibrationDeviceInvalid");
        }
        Long deviceTenantId = iotQueryPort.findDeviceTenantId(deviceId).orElse(null);
        Long farmTenantId = identityQueryPort.findFarmById(farmId)
                .map(FarmInfo::tenantId)
                .orElse(null);
        if (deviceTenantId == null || !deviceTenantId.equals(farmTenantId)) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                    "error.deviceNotFound", new Object[]{deviceId});
        }
        if (!"ACTIVE".equals(status)) {
            throw new ApiException(ErrorCode.DEVICE_NOT_ACTIVE,
                    "error.calibrationDeviceInvalid");
        }
    }
}
