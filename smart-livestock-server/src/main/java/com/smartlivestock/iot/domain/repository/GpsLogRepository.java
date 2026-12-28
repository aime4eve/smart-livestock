package com.smartlivestock.iot.domain.repository;

import com.smartlivestock.iot.domain.model.GpsLog;
import com.smartlivestock.iot.domain.model.TelemetrySource;
import com.smartlivestock.iot.domain.port.dto.GpsPointWithTelemetry;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface GpsLogRepository {
    GpsLog save(GpsLog gpsLog);
    List<GpsLog> findByDeviceId(Long deviceId);
    /** Paged read for full-farm data export (NIX-325); keeps memory bounded. */
    com.smartlivestock.shared.domain.TelemetryPage<GpsLog> findPageByDeviceId(Long deviceId, int page, int pageSize);
    List<GpsLog> findByDeviceIdAndRecordedAtBetween(Long deviceId, Instant from, Instant to);
    long countByDeviceIdAndRecordedAtBetween(Long deviceId, Instant from, Instant to);

    /**
     * T2 cross-source duplicate probe: true when this device already has a
     * THINGSBOARD/AGENTIC_PLATFORM frame inside the ±window with the exact
     * same coordinates from the OTHER source. MANUAL_IMPORT/DATAGEN frames
     * never take part; the first-arrived source owns the frame.
     */
    boolean existsCrossSourceNearDuplicate(Long deviceId, Instant from, Instant to,
            TelemetrySource source, BigDecimal latitude, BigDecimal longitude);

    List<GpsLog> sampleByDeviceIdAndTimeRange(Long deviceId, Instant from, Instant to, long stride);

    /**
     * Newest {@code limit} fixes of a device, newest first (index backward
     * scan). Bounded read for window-less trajectory requests (GitLab issue
     * #122): never loads the device's whole history.
     */
    List<GpsLog> findRecentByDeviceId(Long deviceId, int limit);

    /** GPS points joined with telemetry (step/motion/activity) for a device time window. */
    List<GpsPointWithTelemetry> findByDeviceIdAndTimeRangeWithTelemetry(Long deviceId, Instant from, Instant to);

    /** Latest recorded_at of a device at/after a moment (index backward scan, no aggregate). */
    Optional<Instant> findLastRecordedAtAtOrAfter(Long deviceId, Instant from);

    /**
     * Non-null accuracy samples for several devices inside a time window.
     * Used by the fence-validation readiness check (GPS CEP median).
     */
    List<java.math.BigDecimal> findAccuraciesByDeviceIds(
            List<Long> deviceIds, Instant from, Instant to);

    /**
     * GNSS-only flavor of {@link #findAccuraciesByDeviceIds} (lifecycle spec
     * §2.4, plan Task 11): hdop presence gate — the P6 static source keeps
     * old-link claimed accuracies out of a GNSS-tier device's sample. The
     * accuracy projection carries no hdop, hence the dedicated query.
     */
    List<java.math.BigDecimal> findAccuraciesByDeviceIdsGnssOnly(
            List<Long> deviceIds, Instant from, Instant to);

    /**
     * gps_logs frames with hdop present inside the BETWEEN window — the
     * positive GNSS-link evidence count behind the device-tier verdict
     * (lifecycle spec §2.4, plan Task 11). Presence only, no numeric gate.
     */
    long countHdopFrames(Long deviceId, Instant from, Instant to);

    /**
     * Prefiltered read for the issue #140 location evidence: fixes of one
     * device inside the [from, to] closed window that land inside the
     * lat/lng box. MANUAL_IMPORT frames never move an animal's trusted
     * position, so they are excluded at the query level.
     */
    List<GpsLog> findByDeviceIdAndRecordedAtBetweenInBox(Long deviceId, Instant from, Instant to,
            BigDecimal latMin, BigDecimal latMax, BigDecimal lngMin, BigDecimal lngMax);
}
