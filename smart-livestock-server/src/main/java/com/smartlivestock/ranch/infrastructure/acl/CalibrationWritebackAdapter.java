package com.smartlivestock.ranch.infrastructure.acl;

import com.smartlivestock.iot.domain.model.GpsLog;
import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.ranch.application.quality.DeviceGpsQualityRecomputeService;
import com.smartlivestock.ranch.application.quality.GnssLinkTierService;
import com.smartlivestock.ranch.application.quality.GpsQualityProperties;
import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.iot.domain.port.CalibrationWritebackPort;
import com.smartlivestock.shared.domain.MovementPhysics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Ranch-side implementation of the iot-defined
 * {@link CalibrationWritebackPort} (issue #141, Task 9): an admin STATIC
 * check with an RTK truth point is written back as one COMPLETED
 * {@code device_calibration_sessions} row ({@code source=ADMIN_SESSION}) so
 * the {@code StaticErrorResolver} priority-1 source picks it up.
 *
 * <p>E caliber (N4/P2, unified with the Task 7 self-service path): frames are
 * read straight from gps_logs over the check window — no step/suspect
 * filtering, the same raw query the session live statistics use — and only
 * frames within the configured {@code smartlivestock.gps-quality
 * .calibration-radius-m} (default 50 m, lifecycle plan Task 12 — the same
 * single value the point detector and the session collect radius read) of
 * the RTK point join the spread. Unlike the rancher session (whose
 * ruler is the frame median, because the phone anchor carries its own
 * error), the admin ruler IS the surveyed RTK point, so anchor = basis = RTK
 * coordinates and the P90 measures frame→RTK distances directly.</p>
 *
 * <p>Every non-calibration outcome (too few frames, no farm resolvable for
 * the NOT NULL farm_id, degenerate window) skips the write with an info log —
 * the admin check itself stays successful; writeback is a side effect, and a
 * failure here must never fail check creation.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CalibrationWritebackAdapter implements CalibrationWritebackPort {

    /** Nearest-rank percentile of the frame-to-RTK-point spread — same
     *  method and value as the Task 7 session spread
     *  ({@code CalibrationSessionService.SPREAD_PERCENTILE} /
     *  {@code HistoricalRestQualityProvider.percentile}). */
    static final double SPREAD_PERCENTILE = 0.90;

    private final GpsLogRepository gpsLogRepository;
    private final InstallationRepository installationRepository;
    private final LivestockRepository livestockRepository;
    private final DeviceCalibrationSessionRepository sessionRepository;
    private final DeviceGpsQualityRecomputeService recomputeService;
    private final GpsQualityProperties properties;
    /** Plan Task 11: GNSS-link device tiering behind the GNSS-only window
     *  filter (spec §2.4, review ISS-06) — admin check window observation. */
    private final GnssLinkTierService gnssLinkTierService;

    @Override
    @Transactional
    public void writeAdminStaticSession(Long deviceId,
                                        BigDecimal anchorLat,
                                        BigDecimal anchorLng,
                                        Instant startedAt,
                                        Instant endedAt) {
        if (deviceId == null || anchorLat == null || anchorLng == null
                || startedAt == null || endedAt == null || !endedAt.isAfter(startedAt)) {
            log.info("Admin static writeback skipped: degenerate arguments "
                    + "(deviceId={}, window={}..{})", deviceId, startedAt, endedAt);
            return;
        }
        Long farmId = resolveFarmId(deviceId);
        if (farmId == null) {
            // farm_id is NOT NULL on device_calibration_sessions; an
            // uninstalled / farm-less device cannot carry a session row.
            log.info("Admin static writeback skipped: no active installation/farm "
                    + "for device [{}]", deviceId);
            return;
        }

        // Same raw window query as the Task 7 live statistics (step-agnostic —
        // the E caliber must stay comparable across both session sources).
        // Lifecycle spec §2.4 (plan Task 11): GNSS-tier devices keep hdop-
        // bearing frames only — tiered over the check window itself, NO
        // effective_since bound (the session is its own trust evidence, spec
        // §2.6 note). A LEGACY device (old firmware) stays unfiltered, so the
        // admin writeback for old-firmware hardware is byte-for-byte intact.
        boolean gnssOnlyFrames = gnssLinkTierService.filterAppliesOverGpsLogs(
                deviceId, startedAt, endedAt);
        List<GpsLog> windowFrames =
                gpsLogRepository.findByDeviceIdAndRecordedAtBetween(deviceId, startedAt, endedAt);
        if (gnssOnlyFrames) {
            windowFrames = windowFrames.stream()
                    .filter(frame -> frame.getHdop() != null)
                    .toList();
        }
        double anchorLatD = anchorLat.doubleValue();
        double anchorLngD = anchorLng.doubleValue();
        List<Double> spreads = new ArrayList<>(windowFrames.size());
        for (GpsLog frame : windowFrames) {
            if (frame.getLatitude() == null || frame.getLongitude() == null) {
                continue;
            }
            double distance = MovementPhysics.haversineMeters(
                    frame.getLatitude().doubleValue(), frame.getLongitude().doubleValue(),
                    anchorLatD, anchorLngD);
            if (distance <= properties.getCalibrationRadiusM()) {
                spreads.add(distance);
            }
        }
        if (spreads.size() < properties.getStaticMinFrames()) {
            log.info("Admin static writeback skipped: {} frame(s) within {} m of the "
                    + "RTK point, {} required (device [{}], window {}..{})",
                    spreads.size(), (int) properties.getCalibrationRadiusM(),
                    properties.getStaticMinFrames(), deviceId, startedAt, endedAt);
            return;
        }

        double rawP90 = nearestRank(spreads, SPREAD_PERCENTILE);
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setDeviceId(deviceId);
        session.setFarmId(farmId);
        // Admin anchor-ruler identity: the surveyed RTK point is both the
        // legality anchor and the E basis.
        session.setAnchorLat(anchorLat);
        session.setAnchorLng(anchorLng);
        session.setBasisLat(anchorLat);
        session.setBasisLng(anchorLng);
        session.setStartedAt(startedAt);
        // Retrospective session: ended_at is the check window end, so the
        // resolver 30-day freshness reads the true measurement time.
        session.setEndedAt(endedAt);
        session.setFrameCount(spreads.size());
        // Clamp [5, 50] — same authority as every other static write.
        session.setEP90M(GpsQualityProperties.clampStatic(rawP90));
        session.setStatus("COMPLETED");
        session.setSource("ADMIN_SESSION");
        session.setCreatedAt(Instant.now());
        sessionRepository.save(session);

        // §5.6 single authority: make the priority-1 session value take
        // effect immediately instead of waiting for the nightly recompute.
        recomputeService.recompute(deviceId);
        log.info("Admin static check written back as COMPLETED calibration session "
                        + "(device [{}], frames={}, raw P90={} m, clamped e_p90={})",
                deviceId, spreads.size(), String.format("%.2f", rawP90), session.getEP90M());
    }

    /**
     * farm_id resolution for the session row: device → active installation →
     * livestock → farm. Null when any link is missing.
     */
    private Long resolveFarmId(Long deviceId) {
        return installationRepository.findActiveByDeviceId(deviceId)
                .flatMap(installation ->
                        livestockRepository.findById(installation.getLivestockId()))
                .map(Livestock::getFarmId)
                .orElse(null);
    }

    /**
     * Nearest-rank percentile (rank = ceil(p·n), 1-based) — the exact index
     * math of {@code HistoricalRestQualityProvider.percentile}, kept local so
     * the ACL does not reach into the application package for a helper.
     */
    private static double nearestRank(List<Double> values, double percentile) {
        List<Double> sorted = new ArrayList<>(values);
        java.util.Collections.sort(sorted);
        int rank = (int) Math.ceil(percentile * sorted.size());
        int index = Math.min(Math.max(rank - 1, 0), sorted.size() - 1);
        return sorted.get(index);
    }
}
