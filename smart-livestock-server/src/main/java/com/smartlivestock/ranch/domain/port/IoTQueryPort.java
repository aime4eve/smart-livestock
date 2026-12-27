package com.smartlivestock.ranch.domain.port;

import com.smartlivestock.ranch.domain.port.dto.DeviceBrief;
import com.smartlivestock.ranch.domain.port.dto.FarmDeviceStatsInfo;
import com.smartlivestock.ranch.domain.port.dto.GpsFixSample;
import com.smartlivestock.ranch.domain.port.dto.InstallationInfo;
import com.smartlivestock.ranch.domain.port.dto.MotionEvidence;
import com.smartlivestock.ranch.domain.port.dto.ReadinessDeviceInfo;
import com.smartlivestock.ranch.domain.port.dto.TrackDraftPoint;
import com.smartlivestock.ranch.domain.port.dto.TrackerCandidate;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface IoTQueryPort {
    Optional<InstallationInfo> findActiveInstallation(Long deviceId);

    /**
     * Device stats scoped to one farm (NIX-202): distinct devices behind the
     * farm's active installations, with the runtimeStatus-online subset.
     * Replaces the old tenant-wide lifecycle count that dropped the farmId.
     */
    FarmDeviceStatsInfo getDeviceStatsByFarm(Long farmId);

    boolean hasActiveInstallationByLivestock(Long livestockId);

    /**
     * ACTIVE devices / total devices for the tenant. {@code null} when the
     * tenant owns no devices — an empty fleet is "unknown", never "100%".
     */
    Double getDeviceOnlineRate(Long tenantId);

    /**
     * Batch query active devices for multiple livestock.
     * @param livestockIds livestock IDs to query (empty list returns empty map)
     * @return Map: livestockId -> List<DeviceBrief>;
     *         livestock without devices will not appear as a key
     */
    Map<Long, List<DeviceBrief>> findActiveDevicesByLivestockIds(List<Long> livestockIds);

    /**
     * Batch resolve device serial codes for device-originated alerts.
     * @param deviceIds device IDs to query (empty list returns empty map)
     * @return Map: deviceId -> deviceCode; unknown ids will not appear as a key
     */
    Map<Long, String> findDeviceCodesByIds(List<Long> deviceIds);

    /**
     * Batch device display/runtime info for the platform device-alert rows
     * (issue #126): name (deviceCode), EUI (frontend renders the last 6
     * chars), last-online and soft-delete stamps. Deleted devices still
     * resolve — LEFT-JOIN semantics so orphaned alerts keep their context.
     * Unknown ids simply don't appear in the result.
     */
    List<DeviceAlertInfo> findDeviceAlertInfosByIds(List<Long> deviceIds);

    /** Display/runtime snapshot of one device for admin alert rows (#126). */
    record DeviceAlertInfo(
            Long deviceId,
            String deviceCode,
            String devEui,
            Instant lastOnlineAt,
            Instant deletedAt
    ) {}

    /**
     * Raw gps_logs row count for one device in [from, to] — the cheap
     * pre-count behind the fence track-draft stride estimate.
     */
    long countTrackPoints(Long deviceId, Instant from, Instant to);

    /**
     * Stride sampling over gps_logs (ROW_NUMBER ascending, keep 1 of every
     * {@code stride}) for the fence track-draft preview.
     */
    List<TrackDraftPoint> sampleTrackPoints(Long deviceId, Instant from, Instant to, long stride);

    /**
     * TRACKER devices with an active installation on the farm's livestock,
     * each with its point count and latest fix inside the last {@code days}
     * days. Sorted by lastFixAt descending (nulls last).
     */
    List<TrackerCandidate> findTrackerCandidates(Long farmId, int days);

    /**
     * Bound device state for the fence-validation readiness check.
     * Includes only active installations; livestock without a device are
     * simply absent from the result.
     */
    List<ReadinessDeviceInfo> findReadinessDevicesByLivestockIds(List<Long> livestockIds);

    /**
     * GPS accuracy samples (metres) for the bound devices of the livestock
     * inside [from, to]. Null accuracies are excluded.
     */
    List<java.math.BigDecimal> findGpsAccuraciesByLivestockIds(
            List<Long> livestockIds, Instant from, Instant to);

    /**
     * Static-drift evidence at one report time: the frame's step count and
     * acceleration magnitude plus how many recent frames look at rest.
     * Empty when the telemetry frame is not available for that exact time.
     */
    Optional<MotionEvidence> findMotionEvidence(Long deviceId, Instant reportTime, int recentFrames);

    /**
     * Raw GPS points of one livestock inside [from, to] — used by the
     * structural-miss detector to decide whether the animal was already
     * inside another active fence when the alert window expired (spec §6.5).
     *
     * @param livestockId livestock whose bound devices are resolved
     * @param from inclusive start of the window
     * @param to inclusive end of the window
     * @return points ordered by device, unknown livestock returns empty list
     */
    List<TrackDraftPoint> findGpsPointsByLivestockId(Long livestockId, Instant from, Instant to);

    /**
     * Lifecycle status name of one device ("ACTIVE", "DISABLED", ...) —
     * the calibration session create gate (#141 Task 7) rejects devices
     * that are not ACTIVE. Empty when the device does not exist.
     */
    Optional<String> findDeviceLifecycleStatus(Long deviceId);

    /**
     * Owning tenant id of one device (lifecycle plan 2026-12-19 Task 4,
     * review ISS-08): the session-side tenant-affinity check compares this
     * against the path farm's tenant before a session row can be written
     * under that farm. Empty when the device does not exist or carries no
     * tenant — the caller must treat empty like a foreign device (404, no
     * existence leak).
     */
    Optional<Long> findDeviceTenantId(Long deviceId);

    /**
     * Lifecycle status + device type name of one device in a single lookup
     * (lifecycle plan 2026-12-19 Task 7, spec §3.2 A7): the unbound read
     * release on {@code GET /devices/{deviceId}/gps-quality} must confirm
     * the device is ACTIVE and of a locating-whitelist type before its
     * quality row may be served. Empty when the device does not exist.
     */
    Optional<DeviceLifecycleInfo> findDeviceLifecycleInfo(Long deviceId);

    /** One-device lifecycle snapshot: status name + device type name. */
    record DeviceLifecycleInfo(String status, String deviceType) {}

    /**
     * Raw gps_logs points of one device inside [from, to] — the calibration
     * session live statistics read the window directly instead of keeping a
     * per-frame session table (#141 Task 7, consumer untouched). Frames with
     * null coordinates are returned as-is; the caller filters them.
     */
    List<TrackDraftPoint> findTrackPoints(Long deviceId, Instant from, Instant to);

    /**
     * GNSS-only overload (lifecycle spec §2.4, plan Task 11): when
     * {@code gnssOnlyFrames} is true, frames without hdop are dropped at
     * this ACL boundary so a GNSS-tier device's session statistics cannot
     * mix old-link fixes (P50 33–73 m) into its GNSS-quality cluster (P50
     * 3 m). Presence gate only — no numeric HDOP cut. The caller derives
     * the flag from the session-window tier verdict
     * ({@code GnssLinkTierService}); LEGACY sessions and the switch-off
     * state pass false and get the unfiltered read, which keeps old-firmware
     * calibration byte-for-byte intact.
     */
    List<TrackDraftPoint> findTrackPoints(Long deviceId, Instant from, Instant to,
                                          boolean gnssOnlyFrames);

    /**
     * GPS fixes of one livestock inside [from, to] that land inside the
     * lat/lng rectangle — the location evidence for the issue #140 zone-exit
     * gate (a trusted fix inside the fence before an exit alert may open).
     * Read per installation segment overlapping the window: each segment only
     * reads [max(from, installedAt), min(to, removedAt or to)], so a re-bound
     * collar keeps the animal's history under its previous collar while a new
     * animal never inherits the old one's rows. MANUAL_IMPORT fixes are
     * excluded. Returns an empty list when any argument is null or {@code to}
     * is before {@code from}.
     */
    List<GpsFixSample> findGpsFixesInBoxForLivestock(Long livestockId, Instant from, Instant to,
            java.math.BigDecimal latMin, java.math.BigDecimal latMax,
            java.math.BigDecimal lngMin, java.math.BigDecimal lngMax);
}
