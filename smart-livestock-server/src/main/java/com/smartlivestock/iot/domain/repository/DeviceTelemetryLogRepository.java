package com.smartlivestock.iot.domain.repository;

import com.smartlivestock.iot.domain.model.DeviceTelemetryLog;
import com.smartlivestock.shared.domain.TelemetryPage;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface DeviceTelemetryLogRepository {
    DeviceTelemetryLog save(DeviceTelemetryLog log);

    /** Paged raw telemetry frames of a device for the Open API (NIX-323). */
    TelemetryPage<DeviceTelemetryLog> findPageByDevice(Long deviceId, Instant from, Instant to, int page, int pageSize);

    /**
     * Rest-classified frames with a valid GPS fix in {@code [from, to)} and
     * motion at or below {@code maxMotion} — the historical GPS-quality
     * estimator input (issue #78 D5-1).
     */
    List<DeviceTelemetryLog> findRestFrames(Long deviceId, Instant from, Instant to,
                                            java.math.BigDecimal maxMotion);

    /**
     * GNSS-only flavor of {@link #findRestFrames} (lifecycle spec §2.4, plan
     * Task 11): additionally requires hdop presence — consumed only for
     * GNSS-tier devices while {@code gnss-only-filter} is on; LEGACY devices
     * and the switch-off state keep the unfiltered query.
     */
    List<DeviceTelemetryLog> findRestFramesGnssOnly(Long deviceId, Instant from, Instant to,
                                                    java.math.BigDecimal maxMotion);

    /**
     * Frames with hdop present inside {@code [from, to)} — the positive
     * GNSS-link evidence count behind the device-tier verdict (lifecycle
     * spec §2.4, plan Task 11). Presence only, no numeric HDOP gate.
     */
    long countHdopFrames(Long deviceId, Instant from, Instant to);

    /** Find the most recent telemetry log for a device (used for stepNumber delta calculation). */
    Optional<DeviceTelemetryLog> findLatestByDeviceId(Long deviceId);

    /**
     * Most recent frames at or before a report time, newest first (static
     * drift evidence: step count + acceleration magnitude).
     */
    List<DeviceTelemetryLog> findRecentByDeviceId(Long deviceId, Instant atOrBefore, int limit);

    /** Find the latest cumulative counter value reported before a report time. */
    Optional<DeviceTelemetryLog> findLatestStepNumberByDeviceIdAndReportTimeBefore(
            Long deviceId, Instant reportTime);

    /** Find the latest cumulative gastric motility counter before a report time. */
    Optional<DeviceTelemetryLog> findLatestGastricMotilityByDeviceIdAndReportTimeBefore(
            Long deviceId, Instant reportTime);

    /** Find the closest valid GPS fix before a report time. */
    Optional<DeviceTelemetryLog> findLatestGpsByDeviceIdAndReportTimeBefore(
            Long deviceId, Instant reportTime);

    /** Whether a telemetry frame has already been persisted for this device/time. */
    boolean existsByDeviceIdAndReportTime(Long deviceId, Instant reportTime);

    /** Report times of a device's telemetry rows within [min, max] (import duplicate pre-check, NIX-79). */
    List<Instant> findReportTimesByDeviceIdAndReportTimeBetween(Long deviceId, Instant min, Instant max);

    // --- Gateway distance features (NIX-219) ---

    /**
     * Gateway usage aggregation for gateway discovery: gateways the given
     * devices talked to since {@code since} (which gateways appear), while the
     * frame count and average RSSI are restricted to {@code statsSince} so the
     * displayed "last 30 days" stats match their label.
     */
    List<com.smartlivestock.iot.domain.model.GatewayUsageSummary> aggregateGatewayUsage(
            List<Long> deviceIds, Instant since, Instant statsSince);

    /** Distinct non-blank gateway ids seen since the given time (admin reconciliation, F10). */
    List<String> findDistinctGatewayIds(Instant since);

    /**
     * Per-gateway frame-level distance statistics for one device over the window:
     * Haversine between the frame GPS fix and the receiving gateway's registered
     * position. Only valid coordinates and registered gateways are counted.
     */
    List<com.smartlivestock.iot.domain.model.GatewayDistanceStats> aggregateGatewayDistances(
            Long deviceId, Instant since);

    /** Latest valid GPS fix per gateway for one device (any gateway, registered or not). */
    List<com.smartlivestock.iot.domain.model.GatewayLatestFix> findLatestFixesByGateway(Long deviceId, Instant since);

    /**
     * Averages over the most recent frames of one device through one gateway
     * (NIX-219 F3 link quality). Empty when no qualifying frame exists.
     */
    Optional<com.smartlivestock.iot.domain.model.LinkQualityStats> recentLinkQuality(
            Long deviceId, String gatewayId, Instant since, int limitFrames);

    /**
     * Calibration samples for the dynamic RSSI→distance map of one gateway
     * (NIX-219 plan B): GPS-valid frames with non-null RSSI whose gateway is
     * registered; distance in metres to the registered gateway position.
     */
    List<com.smartlivestock.iot.domain.model.RssiDistanceSample> rssiDistanceSamples(
            String gatewayId, Instant since);

    /** Latest frame with RSSI per gateway for one device, GPS validity not required. */
    List<com.smartlivestock.iot.domain.model.GatewayLatestRssi> findLatestRssiByGateway(
            Long deviceId, Instant since);

    /**
     * Frame-level distances (metres) to the receiving registered gateway for one
     * device within [from, to) — F6 roaming-radius aggregation input.
     */
    List<Double> roamDistanceSamples(Long deviceId, Instant from, Instant to);

    // --- F8 coverage diagnostics ---

    /** 100m-grid aggregation of valid frames (count / avg RSSI / centroid) per cell. */
    List<com.smartlivestock.iot.domain.model.CoverageCellRow> coverageCellRows(
            List<Long> deviceIds, Instant since, int minCellFrames);

    /** Global tier totals + all-frame centroid over the window. */
    com.smartlivestock.iot.domain.model.CoverageTierTotals coverageTierTotals(
            List<Long> deviceIds, Instant since);

    /** Centroid of weak frames (RSSI < -95) — direction test for relocation advice. */
    com.smartlivestock.iot.domain.model.WeakCentroidRow weakCentroid(
            List<Long> deviceIds, Instant since);
}
