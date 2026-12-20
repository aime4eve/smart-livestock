package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.application.dto.QualityLayersDto;
import com.smartlivestock.ranch.application.dto.ThresholdOverrideStatus;
import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Read side of the three-layer quality endpoint (issue #141, spec §4,
 * Task 10). Assembles the persisted {@code device_gps_quality} layers, the
 * last COMPLETED calibration session and the threshold-override state
 * (reused from {@link ThresholdOverrideService} — one authority, no
 * re-implementation of the injection predicate).
 *
 * <p>Lazy staleness guard: a row that is missing or whose
 * {@code updated_at} is older than {@value #STALE_AFTER_DAYS} days is
 * refreshed through {@link DeviceGpsQualityRecomputeService#recompute}
 * before it is displayed — the same idempotent upsert the nightly cron
 * runs, so read-triggered and cron-triggered recomputes never conflict;
 * the recomputes themselves never touch the override column.</p>
 *
 * <p>This service serves the Task 10 display endpoint only. The existing
 * {@code DeviceQualityController} endpoints
 * ({@code /devices/{id}/gps-quality}, {@code /farms/{id}/gps-quality}) are
 * intentionally left untouched.</p>
 */
@Service
@RequiredArgsConstructor
public class QualityLayersService {

    /** A quality row older than this is refreshed lazily before display. */
    static final Duration STALE_AFTER = Duration.ofDays(7);
    static final long STALE_AFTER_DAYS = 7;

    private final DeviceGpsQualityRepository qualityRepository;
    private final DeviceCalibrationSessionRepository sessionRepository;
    private final DeviceGpsQualityRecomputeService recomputeService;
    private final ThresholdOverrideService thresholdOverrideService;
    private final DeviceSignalPort deviceSignalPort;

    /**
     * Farm-scoped read. The device must sit on this farm through an
     * un-removed installation (unknown id, uninstalled device and foreign
     * farm all answer 404 identically); the farm-level tenant guard lives
     * in the controller, mirroring the Task 7 controller style.
     */
    @Transactional
    public QualityLayersDto get(Long farmId, Long deviceId) {
        requireDeviceOnFarm(farmId, deviceId);
        DeviceGpsQuality row = qualityRepository.findById(deviceId).orElse(null);
        if (isStale(row)) {
            // Idempotent upsert — same authority as the nightly cron; the
            // override column survives untouched.
            row = recomputeService.recompute(deviceId);
        }
        ThresholdOverrideStatus override = thresholdOverrideService.status(farmId, deviceId);
        // Same same-source top-session query as the resolver: invalidated
        // sessions are excluded at the repository, so the layers view shows
        // the newest still-valid calibration.
        DeviceCalibrationSession lastSession = sessionRepository
                .findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                        deviceId, CalibrationSessionService.STATUS_COMPLETED)
                .orElse(null);
        return QualityLayersDto.of(row, override, lastSession);
    }

    /** Missing row, null stamp or older than {@link #STALE_AFTER} → refresh. */
    private static boolean isStale(DeviceGpsQuality row) {
        return row == null || row.getUpdatedAt() == null
                || row.getUpdatedAt().isBefore(Instant.now().minus(STALE_AFTER));
    }

    /** Device must be installed on this farm (via active installation). */
    private void requireDeviceOnFarm(Long farmId, Long deviceId) {
        boolean onFarm = deviceSignalPort.findInstalledDeviceSignals().stream()
                .anyMatch(signal -> deviceId != null
                        && deviceId.equals(signal.deviceId())
                        && Objects.equals(farmId, signal.farmId()));
        if (!onFarm) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                    "error.qualityDeviceNotOnFarm");
        }
    }
}
