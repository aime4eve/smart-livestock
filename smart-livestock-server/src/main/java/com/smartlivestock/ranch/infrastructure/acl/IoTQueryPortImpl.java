package com.smartlivestock.ranch.infrastructure.acl;

import com.smartlivestock.iot.application.DeviceApplicationService;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceTelemetryLog;
import com.smartlivestock.iot.domain.model.GpsLog;
import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.model.DeviceStatus;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.DeviceTelemetryLogRepository;
import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.ranch.application.quality.StaticDriftGate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.DeviceBrief;
import com.smartlivestock.ranch.domain.port.dto.FarmDeviceStatsInfo;
import com.smartlivestock.ranch.domain.port.dto.GpsFixSample;
import com.smartlivestock.ranch.domain.port.dto.InstallationInfo;
import com.smartlivestock.ranch.domain.port.dto.MotionEvidence;
import com.smartlivestock.ranch.domain.port.dto.ReadinessDeviceInfo;
import com.smartlivestock.ranch.domain.port.dto.TrackDraftPoint;
import com.smartlivestock.ranch.domain.port.dto.TrackerCandidate;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Component("ranchIoTQueryPort")
public class IoTQueryPortImpl implements IoTQueryPort {

    private final DeviceRepository deviceRepository;
    private final InstallationRepository installationRepository;
    private final DeviceApplicationService deviceApplicationService;
    private final GpsLogRepository gpsLogRepository;
    private final LivestockRepository livestockRepository;
    private final DeviceTelemetryLogRepository telemetryLogRepository;

    public IoTQueryPortImpl(DeviceRepository deviceRepository,
                             InstallationRepository installationRepository,
                             DeviceApplicationService deviceApplicationService,
                             GpsLogRepository gpsLogRepository,
                             LivestockRepository livestockRepository,
                             DeviceTelemetryLogRepository telemetryLogRepository) {
        this.deviceRepository = deviceRepository;
        this.installationRepository = installationRepository;
        this.deviceApplicationService = deviceApplicationService;
        this.gpsLogRepository = gpsLogRepository;
        this.livestockRepository = livestockRepository;
        this.telemetryLogRepository = telemetryLogRepository;
    }

    @Override
    public Optional<InstallationInfo> findActiveInstallation(Long deviceId) {
        return installationRepository.findActiveByDeviceId(deviceId)
                .map(i -> new InstallationInfo(i.getId(), i.getDeviceId(), i.getLivestockId()));
    }

    @Override
    public FarmDeviceStatsInfo getDeviceStatsByFarm(Long farmId) {
        // NIX-202: the farmId argument now actually scopes the query —
        // farm → livestock → active installations → distinct devices, and the
        // online subset follows the runtimeStatus caliber (never lifecycle).
        List<Livestock> farmLivestock = farmId == null
                ? List.of() : livestockRepository.findByFarmId(farmId);
        if (farmLivestock.isEmpty()) {
            return new FarmDeviceStatsInfo(0, 0);
        }
        List<Long> livestockIds = farmLivestock.stream().map(Livestock::getId).toList();
        List<Long> deviceIds = installationRepository.findByLivestockIdIn(livestockIds).stream()
                .filter(i -> i.getRemovedAt() == null)
                .map(Installation::getDeviceId)
                .distinct()
                .toList();
        if (deviceIds.isEmpty()) {
            return new FarmDeviceStatsInfo(0, 0);
        }
        long online = deviceRepository.countByIdInAndRuntimeStatus(
                deviceIds, Device.RUNTIME_STATUS_ONLINE);
        return new FarmDeviceStatsInfo(deviceIds.size(), online);
    }

    // Count-based: avoids loading the entire tenant device list into memory.
    @Override
    public Double getDeviceOnlineRate(Long tenantId) {
        long active = deviceRepository.countByTenantIdAndStatus(tenantId, DeviceStatus.ACTIVE.name());
        long total = deviceRepository.countByTenantIdPaged(tenantId);
        // 空租户 = 未知而非 100%（旧实现空牧场假显 100%，2026-10-19 语义修正）
        if (total == 0) return null;
        return (double) active / total;
    }

    @Override
    public boolean hasActiveInstallationByLivestock(Long livestockId) {
        return installationRepository.findByLivestockId(livestockId).stream()
                .anyMatch(i -> i.getRemovedAt() == null);
    }

    @Override
    public Map<Long, List<DeviceBrief>> findActiveDevicesByLivestockIds(List<Long> livestockIds) {
        if (livestockIds == null || livestockIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // Batch query active installations for all livestock
        List<Installation> installations = installationRepository.findByLivestockIdIn(livestockIds);
        // Filter to active only
        List<Installation> active = installations.stream()
                .filter(i -> i.getRemovedAt() == null)
                .toList();
        if (active.isEmpty()) {
            return Collections.emptyMap();
        }
        // Batch query devices
        List<Long> deviceIds = active.stream().map(Installation::getDeviceId).distinct().toList();
        Map<Long, Device> deviceMap = deviceIds.stream()
                .map(deviceRepository::findById)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toMap(Device::getId, d -> d));
        // Group by livestockId
        return active.stream()
                .filter(i -> deviceMap.containsKey(i.getDeviceId()))
                .collect(Collectors.groupingBy(
                        Installation::getLivestockId,
                        Collectors.mapping(
                                i -> toDeviceBrief(deviceMap.get(i.getDeviceId())),
                                Collectors.toList()
                        )
                ));
    }

    @Override
    public Map<Long, String> findDeviceCodesByIds(List<Long> deviceIds) {
        if (deviceIds == null || deviceIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return deviceRepository.findAllByIdIn(deviceIds).stream()
                .filter(d -> d.getDeviceCode() != null)
                .collect(Collectors.toMap(Device::getId, Device::getDeviceCode, (a, b) -> a));
    }

    @Override
    public List<DeviceAlertInfo> findDeviceAlertInfosByIds(List<Long> deviceIds) {
        if (deviceIds == null || deviceIds.isEmpty()) {
            return Collections.emptyList();
        }
        // Soft-deleted devices stay in the result (LEFT-JOIN semantics): their
        // DEVICE_UNBOUND / DEVICE_DELETED alert rows keep showing device context.
        return deviceRepository.findAllByIdIn(deviceIds).stream()
                .map(d -> new DeviceAlertInfo(d.getId(), d.getDeviceCode(), d.getDevEui(),
                        d.getLastOnlineAt(), d.getDeletedAt()))
                .toList();
    }

    @Override
    public long countTrackPoints(Long deviceId, Instant from, Instant to) {
        return gpsLogRepository.countByDeviceIdAndRecordedAtBetween(deviceId, from, to);
    }

    @Override
    public List<TrackDraftPoint> sampleTrackPoints(Long deviceId, Instant from, Instant to, long stride) {
        return gpsLogRepository.sampleByDeviceIdAndTimeRange(deviceId, from, to, stride).stream()
                .map(IoTQueryPortImpl::toTrackDraftPoint)
                .toList();
    }

    @Override
    public List<TrackerCandidate> findTrackerCandidates(Long farmId, int days) {
        List<Livestock> farmLivestock = livestockRepository.findByFarmId(farmId);
        if (farmLivestock.isEmpty()) {
            return List.of();
        }
        Map<Long, Livestock> livestockById = farmLivestock.stream()
                .collect(Collectors.toMap(Livestock::getId, l -> l));
        List<Installation> active = installationRepository
                .findByLivestockIdIn(new ArrayList<>(livestockById.keySet())).stream()
                .filter(i -> i.getRemovedAt() == null)
                .toList();
        if (active.isEmpty()) {
            return List.of();
        }
        List<Long> deviceIds = active.stream().map(Installation::getDeviceId).distinct().toList();
        Map<Long, Device> trackers = deviceRepository.findAllByIdIn(deviceIds).stream()
                .filter(d -> d.getDeviceType() == DeviceType.TRACKER)
                .collect(Collectors.toMap(Device::getId, d -> d));

        Instant now = Instant.now();
        Instant windowFrom = now.minus(days, ChronoUnit.DAYS);
        List<TrackerCandidate> candidates = new ArrayList<>();
        for (Installation installation : active) {
            Device device = trackers.get(installation.getDeviceId());
            if (device == null) {
                continue;
            }
            Livestock livestock = livestockById.get(installation.getLivestockId());
            long pointCount = gpsLogRepository.countByDeviceIdAndRecordedAtBetween(
                    device.getId(), windowFrom, now);
            Instant lastFixAt = gpsLogRepository
                    .findLastRecordedAtAtOrAfter(device.getId(), windowFrom)
                    .orElse(null);
            candidates.add(new TrackerCandidate(
                    device.getId(),
                    device.getDeviceCode(),
                    livestock != null ? livestock.getLivestockCode() : null,
                    lastFixAt,
                    pointCount));
        }
        candidates.sort(Comparator.comparing(
                TrackerCandidate::lastFixAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return candidates;
    }

    @Override
    public List<ReadinessDeviceInfo> findReadinessDevicesByLivestockIds(
            List<Long> livestockIds) {
        if (livestockIds == null || livestockIds.isEmpty()) {
            return List.of();
        }
        List<Installation> active = installationRepository.findByLivestockIdIn(livestockIds).stream()
                .filter(i -> i.getRemovedAt() == null)
                .toList();
        if (active.isEmpty()) {
            return List.of();
        }
        List<Long> deviceIds = active.stream().map(Installation::getDeviceId).distinct().toList();
        Map<Long, Device> devices = deviceRepository.findAllByIdIn(deviceIds).stream()
                .collect(Collectors.toMap(Device::getId, d -> d));
        List<ReadinessDeviceInfo> result = new ArrayList<>();
        for (Installation installation : active) {
            Device device = devices.get(installation.getDeviceId());
            if (device == null) {
                continue;
            }
            result.add(new ReadinessDeviceInfo(
                    installation.getLivestockId(),
                    device.getId(),
                    device.getDeviceCode(),
                    device.getStatus() != null ? device.getStatus().name() : null,
                    device.getRuntimeStatus(),
                    device.getLastOnlineAt()));
        }
        return result;
    }

    @Override
    public List<java.math.BigDecimal> findGpsAccuraciesByLivestockIds(
            List<Long> livestockIds, Instant from, Instant to) {
        if (livestockIds == null || livestockIds.isEmpty()) {
            return List.of();
        }
        List<Long> deviceIds = installationRepository.findByLivestockIdIn(livestockIds).stream()
                .filter(i -> i.getRemovedAt() == null)
                .map(Installation::getDeviceId)
                .distinct()
                .toList();
        if (deviceIds.isEmpty()) {
            return List.of();
        }
        return gpsLogRepository.findAccuraciesByDeviceIds(deviceIds, from, to);
    }

    @Override
    public Optional<MotionEvidence> findMotionEvidence(Long deviceId, Instant reportTime, int recentFrames) {
        if (deviceId == null || reportTime == null || recentFrames <= 0) {
            return Optional.empty();
        }
        List<DeviceTelemetryLog> frames =
                telemetryLogRepository.findRecentByDeviceId(deviceId, reportTime, recentFrames);
        if (frames.isEmpty()
                || Math.abs(java.time.Duration.between(
                        frames.get(0).getReportTime(), reportTime).toMillis()) > 1) {
            // The event must describe the frame that just landed. A 1 ms
            // allowance covers DB/MQ precision only; a 1-2 second neighbour
            // must never be mistaken for the current frame.
            return Optional.empty();
        }
        DeviceTelemetryLog current = frames.get(0);
        int restFrames = 0;
        for (DeviceTelemetryLog frame : frames) {
            if (isRestFrame(frame)) {
                restFrames++;
            }
        }
        return Optional.of(new MotionEvidence(
                current.getStepNumber(),
                current.getAccelMagnitudeG(),
                restFrames,
                frames.size()));
    }

    private static boolean isRestFrame(DeviceTelemetryLog frame) {
        return frame.getStepNumber() != null
                && frame.getStepNumber() == 0
                && StaticDriftGate.isRestAcceleration(frame.getAccelMagnitudeG());
    }

    @Override
    public List<TrackDraftPoint> findGpsPointsByLivestockId(Long livestockId, Instant from, Instant to) {
        if (livestockId == null || from == null || to == null) {
            return List.of();
        }
        List<Long> deviceIds = installationRepository.findByLivestockId(livestockId).stream()
                .filter(i -> i.getRemovedAt() == null)
                .map(Installation::getDeviceId)
                .distinct()
                .toList();
        if (deviceIds.isEmpty()) {
            return List.of();
        }
        List<TrackDraftPoint> points = new ArrayList<>();
        for (Long deviceId : deviceIds) {
            gpsLogRepository.findByDeviceIdAndRecordedAtBetween(deviceId, from, to)
                    .forEach(log -> points.add(toTrackDraftPoint(log)));
        }
        return points;
    }

    @Override
    public Optional<String> findDeviceLifecycleStatus(Long deviceId) {
        if (deviceId == null) {
            return Optional.empty();
        }
        return deviceRepository.findById(deviceId)
                .map(device -> device.getStatus() != null ? device.getStatus().name() : null);
    }

    @Override
    public Optional<Long> findDeviceTenantId(Long deviceId) {
        if (deviceId == null) {
            return Optional.empty();
        }
        // Optional.map folds a null tenantId into an empty Optional — a
        // tenant-less row is unprovable ownership, same as missing.
        return deviceRepository.findById(deviceId).map(Device::getTenantId);
    }

    @Override
    public Optional<DeviceLifecycleInfo> findDeviceLifecycleInfo(Long deviceId) {
        if (deviceId == null) {
            return Optional.empty();
        }
        return deviceRepository.findById(deviceId).map(device -> new DeviceLifecycleInfo(
                device.getStatus() != null ? device.getStatus().name() : null,
                device.getDeviceType() != null ? device.getDeviceType().name() : null));
    }

    @Override
    public List<TrackDraftPoint> findTrackPoints(Long deviceId, Instant from, Instant to) {
        // Legacy shape: no GNSS gate — byte-for-byte the pre-Task-11 read.
        return findTrackPoints(deviceId, from, to, false);
    }

    @Override
    public List<TrackDraftPoint> findTrackPoints(Long deviceId, Instant from, Instant to,
                                                 boolean gnssOnlyFrames) {
        if (deviceId == null || from == null || to == null) {
            return List.of();
        }
        // Lifecycle spec §2.4 (plan Task 11): hdop presence gate applied at
        // this ACL boundary — GNSS-tier devices keep new-link frames only,
        // LEGACY devices (gnssOnlyFrames=false) stay unfiltered. The frame
        // windows are small (session-scoped), so the in-memory presence cut
        // keeps the underlying gps_logs query itself untouched.
        return gpsLogRepository.findByDeviceIdAndRecordedAtBetween(deviceId, from, to).stream()
                .filter(log -> !gnssOnlyFrames || log.getHdop() != null)
                .map(IoTQueryPortImpl::toTrackDraftPoint)
                .toList();
    }

    @Override
    public List<GpsFixSample> findGpsFixesInBoxForLivestock(Long livestockId, Instant from, Instant to,
            java.math.BigDecimal latMin, java.math.BigDecimal latMax,
            java.math.BigDecimal lngMin, java.math.BigDecimal lngMax) {
        if (livestockId == null || from == null || to == null
                || latMin == null || latMax == null || lngMin == null || lngMax == null
                || to.isBefore(from)) {
            return List.of();
        }
        List<GpsFixSample> fixes = new ArrayList<>();
        for (Installation installation : installationRepository.findByLivestockId(livestockId)) {
            // Only the overlap of the window with the wearing period counts:
            // a re-bound collar keeps the animal's history under its previous
            // collar, a new animal never inherits the old one's rows.
            Instant segmentFrom = installation.getInstalledAt() != null
                    && installation.getInstalledAt().isAfter(from) ? installation.getInstalledAt() : from;
            Instant segmentTo = installation.getRemovedAt() != null
                    && installation.getRemovedAt().isBefore(to) ? installation.getRemovedAt() : to;
            if (segmentTo.isBefore(segmentFrom)) {
                continue;
            }
            gpsLogRepository.findByDeviceIdAndRecordedAtBetweenInBox(
                            installation.getDeviceId(), segmentFrom, segmentTo,
                            latMin, latMax, lngMin, lngMax)
                    .forEach(log -> fixes.add(toGpsFixSample(log)));
        }
        return fixes;
    }

    private static TrackDraftPoint toTrackDraftPoint(GpsLog log) {
        return new TrackDraftPoint(
                log.getLatitude(),
                log.getLongitude(),
                log.getAccuracy() != null ? log.getAccuracy().doubleValue() : null,
                log.getRecordedAt());
    }

    private static GpsFixSample toGpsFixSample(GpsLog log) {
        return new GpsFixSample(
                log.getLatitude(),
                log.getLongitude(),
                log.getAccuracy() != null ? log.getAccuracy().doubleValue() : null,
                log.getHdop(),
                log.getSatelliteCount(),
                log.getRecordedAt());
    }

    private DeviceBrief toDeviceBrief(Device device) {
        return new DeviceBrief(
                device.getId(),
                device.getDeviceCode(),
                device.getDevEui(),
                device.getDeviceType() != null ? device.getDeviceType().name() : null
        );
    }
}
