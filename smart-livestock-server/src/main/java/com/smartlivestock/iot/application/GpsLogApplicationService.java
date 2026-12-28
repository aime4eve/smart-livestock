package com.smartlivestock.iot.application;

import com.smartlivestock.iot.application.dto.GpsLogDto;
import com.smartlivestock.iot.application.dto.TrajectoryPointDto;
import com.smartlivestock.iot.domain.event.GpsLogUpdatedEvent;
import com.smartlivestock.iot.domain.model.GpsLog;
import com.smartlivestock.iot.domain.model.TelemetrySource;
import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
@RequiredArgsConstructor
public class GpsLogApplicationService {

    /** T2: only the two dual-track writers feed gps_logs twice per frame. */
    private static final Set<TelemetrySource> CROSS_SOURCE_DEDUP_SOURCES =
            EnumSet.of(TelemetrySource.THINGSBOARD, TelemetrySource.AGENTIC_PLATFORM);

    private final GpsLogRepository gpsLogRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TrajectoryTrustService trajectoryTrustService;

    /** T2: ±2 s default; configurable per deployment. */
    @Value("${smartlivestock.iot.gps-cross-source-dedup-window-seconds:2}")
    private long crossSourceDedupWindowSeconds = 2;

    /** Operational counter: frames dropped as cross-source duplicates. */
    private final AtomicLong crossSourceDuplicatesDropped = new AtomicLong();

    @Transactional
    public GpsLogDto logGps(Long deviceId, BigDecimal latitude, BigDecimal longitude,
                            BigDecimal accuracy, BigDecimal hdop, Integer satelliteCount,
                            Instant recordedAt, TelemetrySource source) {
        TelemetrySource effectiveSource = source != null ? source : TelemetrySource.AGENTIC_PLATFORM;
        // T2: the same physical frame arrives on both THINGSBOARD and
        // AGENTIC_PLATFORM. First arrival wins; the other source is dropped
        // BEFORE persistence (and before GpsLogUpdatedEvent), so downstream
        // consumers see one frame. MANUAL_IMPORT/DATAGEN stay outside.
        if (latitude != null && longitude != null && recordedAt != null
                && CROSS_SOURCE_DEDUP_SOURCES.contains(effectiveSource)
                && gpsLogRepository.existsCrossSourceNearDuplicate(
                        deviceId,
                        recordedAt.minusSeconds(crossSourceDedupWindowSeconds),
                        recordedAt.plusSeconds(crossSourceDedupWindowSeconds),
                        effectiveSource, latitude, longitude)) {
            crossSourceDuplicatesDropped.incrementAndGet();
            log.debug("Dropped cross-source duplicate GPS frame: device [{}] recordedAt {} "
                            + "source {} lat {} lng {}",
                    deviceId, recordedAt, effectiveSource, latitude, longitude);
            return null;
        }
        GpsLog gpsLog = new GpsLog(deviceId, latitude, longitude, accuracy,
                hdop, satelliteCount, recordedAt, source);
        GpsLog saved = gpsLogRepository.save(gpsLog);

        // Publish domain event for cross-context consumers (e.g., fence breach detection)
        eventPublisher.publishEvent(new GpsLogUpdatedEvent(
                deviceId, latitude, longitude, accuracy, recordedAt,
                source != null ? source.name() : null, hdop, satelliteCount));

        return GpsLogDto.from(saved);
    }

    public long getCrossSourceDuplicatesDropped() {
        return crossSourceDuplicatesDropped.get();
    }

    @Transactional(readOnly = true)
    public List<GpsLogDto> getByDevice(Long deviceId) {
        return gpsLogRepository.findByDeviceId(deviceId).stream()
                .map(GpsLogDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<GpsLogDto> getByDeviceAndTimeRange(Long deviceId, Instant from, Instant to) {
        return gpsLogRepository.findByDeviceIdAndRecordedAtBetween(deviceId, from, to).stream()
                .map(GpsLogDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<GpsLogDto> sampleByDeviceAndTimeRange(Long deviceId, Instant from, Instant to, int sampleSize) {
        long total = gpsLogRepository.countByDeviceIdAndRecordedAtBetween(deviceId, from, to);
        if (total <= sampleSize) {
            return gpsLogRepository.findByDeviceIdAndRecordedAtBetween(deviceId, from, to).stream()
                    .map(GpsLogDto::from)
                    .toList();
        }
        long stride = total / sampleSize;
        return gpsLogRepository.sampleByDeviceIdAndTimeRange(deviceId, from, to, stride).stream()
                .map(GpsLogDto::from)
                .toList();
    }

    /**
     * Trajectory read path with query-time trusted marking (GitLab issue #29):
     * the same raw rows as the plain getters, each point enriched with the
     * per-point verdict from {@link TrajectoryTrustService}. Raw rows are
     * never modified or filtered — the marking is additive only.
     *
     * @param maxSpeedMps  the animal's movement ruler (learned threshold, else
     *                     species ceiling)
     * @param from         window start, null = no time filter
     * @param to           window end, null = no time filter
     * @param sampleSize   stride-sampling cap, null/<=0 = full window
     */
    @Transactional(readOnly = true)
    public List<TrajectoryPointDto> getTrustedTrajectory(Long deviceId, Instant from, Instant to,
                                                         Integer sampleSize, double maxSpeedMps) {
        List<GpsLogDto> raw;
        if (from != null && to != null && sampleSize != null && sampleSize > 0) {
            raw = sampleByDeviceAndTimeRange(deviceId, from, to, sampleSize);
        } else if (from != null && to != null) {
            raw = getByDeviceAndTimeRange(deviceId, from, to);
        } else {
            raw = getByDevice(deviceId);
        }
        return trajectoryTrustService.mark(raw, maxSpeedMps);
    }

    /**
     * Newest {@code limit} fixes of a device with the trusted-trajectory
     * verdict, oldest first (GitLab issue #122): the bounded answer to a
     * window-less trajectory request, which used to hand back the oldest page
     * of the device's whole history.
     */
    @Transactional(readOnly = true)
    public List<TrajectoryPointDto> getRecentTrustedTrajectory(Long deviceId, int limit, double maxSpeedMps) {
        return trajectoryTrustService.mark(
                gpsLogRepository.findRecentByDeviceId(deviceId, limit).stream()
                        .map(GpsLogDto::from)
                        .toList(),
                maxSpeedMps);
    }
}
