package com.smartlivestock.iot.application;

import com.smartlivestock.iot.application.command.InstallDeviceCommand;
import com.smartlivestock.iot.application.dto.InstallationDto;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceStatus;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.ranch.application.service.DeviceAlertLifecycleService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.application.signal.SignalEventType;
import com.smartlivestock.iot.domain.port.CalibrationQueryPort;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.iot.domain.port.dto.LivestockInfo;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class InstallationApplicationService {

    private final DeviceRepository deviceRepository;
    private final InstallationRepository installationRepository;
    private final RanchQueryPort ranchQueryPort;
    private final SignalRevisionService signalRevisionService;
    private final DeviceAlertLifecycleService deviceAlertLifecycleService;
    private final CalibrationGateService calibrationGateService;
    private final CalibrationQueryPort calibrationQueryPort;

    @Transactional
    public InstallationDto install(InstallDeviceCommand command) {
        return install(command, false);
    }

    /**
     * Install with an explicit calibration-gate bypass switch (lifecycle plan
     * 2026-12-19 Task 6, OQ8 force channel, spec §1.7): the admin force-bind
     * endpoint calls this with {@code skipCalibrationGate=true} and the ONLY
     * difference from {@link #install(InstallDeviceCommand)} is that the
     * gate call is skipped — device existence, ACTIVE state, no active
     * installation and the same-type conflict checks all still run (spec
     * §1.7 "仅豁免标定项，其余校验保留"; review round on T2 pinned this
     * reading). Forcing a bind does NOT fabricate a valid calibration: the
     * device's calibrationStatus stays MISSING/EXPIRED afterwards, and the
     * trust start (writer 1, spec §2.1) still lands because "bind success"
     * semantics are calibration-independent.
     */
    @Transactional
    public InstallationDto install(InstallDeviceCommand command, boolean skipCalibrationGate) {
        Device device = deviceRepository.findById(command.deviceId())
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "error.deviceNotFound", new Object[]{command.deviceId()}));
        if (device.getStatus() != DeviceStatus.ACTIVE) {
            throw new ApiException(ErrorCode.DEVICE_NOT_ACTIVE,
                    "error.deviceNotActiveForInstall", new Object[]{command.deviceId()});
        }
        if (installationRepository.findActiveByDeviceId(command.deviceId()).isPresent()) {
            throw new ApiException(ErrorCode.STATE_CONFLICT,
                    "error.deviceAlreadyInstalled", new Object[]{command.deviceId()});
        }
        if (installationRepository.findActiveByLivestockIdAndDeviceType(
                command.livestockId(), device.getDeviceType()).isPresent()) {
            throw new ApiException(ErrorCode.STATE_CONFLICT,
                    "error.livestockDeviceTypeConflict", new Object[]{device.getDeviceType()});
        }
        // Binding gate (lifecycle plan 2026-12-19 Task 5, spec §1.3 W1): after
        // the ACTIVE check, before the installation write. Mounted after the
        // two existing conflict checks so their error precedence is preserved
        // (an already-installed device answers deviceAlreadyInstalled, not a
        // calibration demand). With enforce-before-install=off this call is a
        // no-op pass — byte-identical legacy behaviour. The OQ8 force channel
        // skips exactly this call and nothing else (see overload javadoc).
        if (!skipCalibrationGate) {
            calibrationGateService.ensureInstallAllowed(command.deviceId(), device.getDeviceType());
        }
        Installation installation = new Installation(command.deviceId(), command.livestockId(), command.operatorId());
        Installation saved = installationRepository.save(installation);
        // Trust start writer 1 (spec §2.1, review ISS-03): same transaction as
        // the install — a rolled-back install never leaves a trust start. The
        // clamp and the NULL-only rebind idempotence live in the adapter; this
        // fires on every successful bind regardless of the enforce switch
        // (storage-only until the effective_since pruning lands in Task 8).
        calibrationQueryPort.markTrustStart(command.deviceId(), Instant.now());
        bumpLivestockStatus(command.livestockId(), saved.getId());
        return InstallationDto.from(saved);
    }

    @Transactional(readOnly = true)
    public Optional<InstallationDto> getActiveInstallation(Long deviceId) {
        return installationRepository.findActiveByDeviceId(deviceId)
                .map(InstallationDto::from);
    }

    /**
     * Remove (uninstall) the currently active installation for the given device.
     * The device leaves the farm's monitored set, so its device-scoped alerts
     * are resolved as DEVICE_UNBOUND (GitLab issue #125).
     *
     * @param deviceId   the device whose active installation should be removed
     * @param operatorId the user performing the removal
     */
    @Transactional
    public void remove(Long deviceId, Long operatorId) {
        Installation installation = installationRepository.findActiveByDeviceId(deviceId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "设备无活跃安装记录: " + deviceId));
        installation.remove();
        installationRepository.save(installation);
        bumpLivestockStatus(installation.getLivestockId(), installation.getId());
        deviceAlertLifecycleService.resolveDeviceAlerts(
                deviceId, DeviceAlertLifecycleService.RESOLVED_DEVICE_UNBOUND);
    }

    @Transactional(readOnly = true)
    public Optional<InstallationDto> findById(Long id) {
        return installationRepository.findById(id).map(InstallationDto::from);
    }

    @Transactional(readOnly = true)
    public List<InstallationDto> findByLivestockIds(List<Long> livestockIds) {
        return installationRepository.findByLivestockIdIn(livestockIds).stream()
                .map(InstallationDto::from)
                .toList();
    }

    /**
     * Active (removed_at IS NULL) installations across the given livestock.
     * NIX-202: farm-scoped device stats must only see live bindings — an
     * unbound (removed) installation never counts a device, so a re-bound
     * device keeps counting exactly once.
     */
    @Transactional(readOnly = true)
    public List<InstallationDto> findActiveByLivestockIds(List<Long> livestockIds) {
        if (livestockIds == null || livestockIds.isEmpty()) {
            return List.of();
        }
        return installationRepository.findByLivestockIdIn(livestockIds).stream()
                .filter(installation -> installation.getRemovedAt() == null)
                .map(InstallationDto::from)
                .toList();
    }

    @Transactional
    public InstallationDto removeById(Long installationId) {
        Installation installation = installationRepository.findById(installationId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "安装记录不存在: " + installationId));
        installation.remove();
        Installation saved = installationRepository.save(installation);
        bumpLivestockStatus(installation.getLivestockId(), saved.getId());
        deviceAlertLifecycleService.resolveDeviceAlerts(
                installation.getDeviceId(), DeviceAlertLifecycleService.RESOLVED_DEVICE_UNBOUND);
        return InstallationDto.from(saved);
    }

    @Transactional(readOnly = true)
    public List<InstallationDto> findAllActive() {
        return installationRepository.findAllActive().stream()
                .map(InstallationDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<InstallationDto> getActiveInstallationByLivestock(Long livestockId) {
        // Prefer the dedicated tracker when both tracker and ear tag are installed.
        Optional<Installation> installation = installationRepository
                .findActiveByLivestockIdAndDeviceType(livestockId, DeviceType.TRACKER);
        if (installation.isPresent()) {
            return installation.map(InstallationDto::from);
        }
        return installationRepository.findActiveByLivestockIdAndDeviceType(
                        livestockId, DeviceType.EAR_TAG)
                .map(InstallationDto::from);
    }

    private void bumpLivestockStatus(Long livestockId, Long installationId) {
        ranchQueryPort.findLivestockById(livestockId)
                .map(LivestockInfo::farmId)
                .ifPresent(farmId -> signalRevisionService.bumpStatus(
                        farmId, SignalEventType.INSTALLATION_CHANGED,
                        "INSTALLATION", installationId));
    }
}
