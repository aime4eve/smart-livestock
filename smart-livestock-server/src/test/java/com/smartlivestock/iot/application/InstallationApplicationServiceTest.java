package com.smartlivestock.iot.application;

import com.smartlivestock.iot.application.command.InstallDeviceCommand;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceStatus;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.iot.domain.port.CalibrationQueryPort;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.ranch.application.quality.CalibrationProperties;
import com.smartlivestock.ranch.application.service.DeviceAlertLifecycleService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.application.signal.SignalEventType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InstallationApplicationServiceTest {

    @Mock
    private InstallationRepository installationRepository;

    @Mock
    private DeviceRepository deviceRepository;

    @Mock
    private RanchQueryPort ranchQueryPort;

    @Mock
    private SignalRevisionService signalRevisionService;

    @Mock
    private DeviceAlertLifecycleService deviceAlertLifecycleService;

    @Mock
    private CalibrationQueryPort calibrationQueryPort;

    private InstallationApplicationService service;

    @BeforeEach
    void setUp() {
        // Legacy grey-rollout default: enforce off → the gate passes everything.
        service = serviceWith(new CalibrationProperties());
    }

    /**
     * Builds the service around a REAL gate so these tests pin the W1
     * mounting, not the gate internals (the gate matrix has its own unit
     * test class — CalibrationGateServiceTest).
     */
    private InstallationApplicationService serviceWith(CalibrationProperties properties) {
        CalibrationGateService gate = new CalibrationGateService(properties, calibrationQueryPort);
        return new InstallationApplicationService(deviceRepository, installationRepository,
                ranchQueryPort, signalRevisionService, deviceAlertLifecycleService,
                gate, calibrationQueryPort);
    }

    @Test
    void shouldRejectInstallOnNonActiveDevice() {
        Device device = new Device(1L, "DEV-001", DeviceType.TRACKER, null);
        device.setStatus(DeviceStatus.INVENTORY);
        when(deviceRepository.findById(1L)).thenReturn(Optional.of(device));

        var cmd = new InstallDeviceCommand(1L, 10L, 100L);
        assertThatThrownBy(() -> service.install(cmd))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.DEVICE_NOT_ACTIVE);
                });
    }

    @Test
    void shouldRejectInstallAlreadyInstalledDevice() {
        Device device = new Device(1L, "DEV-001", DeviceType.TRACKER, null);
        device.setStatus(DeviceStatus.ACTIVE);
        when(deviceRepository.findById(1L)).thenReturn(Optional.of(device));
        Installation existing = new Installation(1L, 10L, 100L);
        existing.setId(50L);
        when(installationRepository.findActiveByDeviceId(1L)).thenReturn(Optional.of(existing));

        var cmd = new InstallDeviceCommand(1L, 20L, 100L);
        assertThatThrownBy(() -> service.install(cmd))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                });
    }

    @Test
    void shouldRejectInstallDuplicateDeviceType() {
        Device device = new Device(1L, "DEV-002", DeviceType.TRACKER, null);
        device.setStatus(DeviceStatus.ACTIVE);
        when(deviceRepository.findById(1L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(1L)).thenReturn(Optional.empty());
        Installation existing = new Installation(2L, 10L, 100L);
        existing.setId(50L);
        when(installationRepository.findActiveByLivestockIdAndDeviceType(10L, DeviceType.TRACKER))
                .thenReturn(Optional.of(existing));
        var cmd = new InstallDeviceCommand(1L, 10L, 100L);
        assertThatThrownBy(() -> service.install(cmd))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                });
    }

    @Test
    void shouldAllowInstallDifferentDeviceTypes() {
        Device gps = new Device(1L, "DEV-001", DeviceType.TRACKER, null);
        gps.setStatus(DeviceStatus.ACTIVE);
        when(deviceRepository.findById(1L)).thenReturn(Optional.of(gps));
        when(installationRepository.findActiveByDeviceId(1L)).thenReturn(Optional.empty());
        when(installationRepository.findActiveByLivestockIdAndDeviceType(10L, DeviceType.TRACKER))
                .thenReturn(Optional.empty());
        when(installationRepository.save(any(Installation.class))).thenAnswer(inv -> {
            Installation i = inv.getArgument(0);
            i.setId(1L);
            return i;
        });
        when(ranchQueryPort.findLivestockById(10L)).thenReturn(Optional.of(
                new com.smartlivestock.iot.domain.port.dto.LivestockInfo(
                        10L, 1L, "LIV-010", "FEMALE", null, null)));

        var cmd = new InstallDeviceCommand(1L, 10L, 100L);
        var result = service.install(cmd);

        assertThat(result.deviceId()).isEqualTo(1L);
        assertThat(result.livestockId()).isEqualTo(10L);
        assertThat(result.active()).isTrue();
        org.mockito.Mockito.verify(signalRevisionService).bumpStatus(
                1L, SignalEventType.INSTALLATION_CHANGED, "INSTALLATION", 1L);
        verifyNoInteractions(deviceAlertLifecycleService);
    }

    // ── W1 binding gate mounting (lifecycle plan 2026-12-19 Task 5) ───────

    /** Shared stubs to reach the gate with a clean ACTIVE device. */
    private void stubInstallPath(DeviceType deviceType) {
        Device device = new Device(1L, "DEV-GATE", deviceType, null);
        device.setStatus(DeviceStatus.ACTIVE);
        when(deviceRepository.findById(1L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(1L)).thenReturn(Optional.empty());
        when(installationRepository.findActiveByLivestockIdAndDeviceType(10L, deviceType))
                .thenReturn(Optional.empty());
        // Lenient: the gate-blocked paths never reach the save.
        org.mockito.Mockito.lenient().when(installationRepository.save(any(Installation.class)))
                .thenAnswer(inv -> {
                    Installation i = inv.getArgument(0);
                    i.setId(1L);
                    return i;
                });
    }

    @Test
    void gateOffUncalibratedTrackerInstallsAndStillMarksTrustStart() {
        stubInstallPath(DeviceType.TRACKER);
        when(ranchQueryPort.findLivestockById(10L)).thenReturn(Optional.empty());

        var result = service.install(new InstallDeviceCommand(1L, 10L, 100L));

        assertThat(result.deviceId()).isEqualTo(1L);
        // Grey rollout carrier: off never consults the calibration read.
        verify(calibrationQueryPort, never()).hasValidCalibration(any());
        // Writer 1 (spec §2.1) fires on bind success regardless of the switch.
        verify(calibrationQueryPort).markTrustStart(eq(1L), any(Instant.class));
    }

    @Test
    void gateOnUncalibratedTrackerRejected409WithoutSaveOrTrustStart() {
        stubInstallPath(DeviceType.TRACKER);
        CalibrationProperties on = new CalibrationProperties();
        on.setEnforceBeforeInstall(true);
        when(calibrationQueryPort.hasValidCalibration(1L)).thenReturn(false);

        assertThatThrownBy(() -> serviceWith(on)
                .install(new InstallDeviceCommand(1L, 10L, 100L)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getCode())
                            .isEqualTo(ErrorCode.DEVICE_CALIBRATION_REQUIRED);
                    assertThat(apiEx.getMessage())
                            .isEqualTo("error.deviceCalibrationRequired");
                });

        verify(installationRepository, never()).save(any());
        verify(calibrationQueryPort, never()).markTrustStart(any(), any());
    }

    @Test
    void gateOnCalibratedTrackerInstallsAndMarksTrustStart() {
        CalibrationProperties on = new CalibrationProperties();
        on.setEnforceBeforeInstall(true);
        stubInstallPath(DeviceType.TRACKER);
        when(calibrationQueryPort.hasValidCalibration(1L)).thenReturn(true);
        when(ranchQueryPort.findLivestockById(10L)).thenReturn(Optional.empty());

        var result = serviceWith(on).install(new InstallDeviceCommand(1L, 10L, 100L));

        assertThat(result.deviceId()).isEqualTo(1L);
        verify(calibrationQueryPort).markTrustStart(eq(1L), any(Instant.class));
    }

    @Test
    void gateOnCapsuleOutsideWhitelistPassesWithoutCalibrationRead() {
        CalibrationProperties on = new CalibrationProperties();
        on.setEnforceBeforeInstall(true);
        stubInstallPath(DeviceType.CAPSULE);
        when(ranchQueryPort.findLivestockById(10L)).thenReturn(Optional.empty());

        var result = serviceWith(on).install(new InstallDeviceCommand(1L, 10L, 100L));

        assertThat(result.deviceId()).isEqualTo(1L);
        // Whitelist exemption (spec §1.3 rule 1): no calibration demanded.
        verify(calibrationQueryPort, never()).hasValidCalibration(any());
        verify(calibrationQueryPort).markTrustStart(eq(1L), any(Instant.class));
    }

    @Test
    void existingConflictChecksKeepPrecedenceOverTheGate() {
        // An already-installed device must still answer deviceAlreadyInstalled
        // (STATE_CONFLICT), not a calibration demand — the gate sits after the
        // legacy conflict checks, before the write.
        CalibrationProperties on = new CalibrationProperties();
        on.setEnforceBeforeInstall(true);
        Device device = new Device(1L, "DEV-GATE", DeviceType.TRACKER, null);
        device.setStatus(DeviceStatus.ACTIVE);
        when(deviceRepository.findById(1L)).thenReturn(Optional.of(device));
        Installation existing = new Installation(1L, 10L, 100L);
        existing.setId(50L);
        when(installationRepository.findActiveByDeviceId(1L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> serviceWith(on)
                .install(new InstallDeviceCommand(1L, 10L, 100L)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.STATE_CONFLICT));

        verify(calibrationQueryPort, never()).hasValidCalibration(any());
        verify(calibrationQueryPort, never()).markTrustStart(any(), any());
    }

    @Test
    void shouldResolveTrackerForLivestockGpsWhenCapsuleIsAlsoInstalled() {
        Installation tracker = new Installation(5L, 10L, 100L);
        tracker.setId(50L);
        when(installationRepository.findActiveByLivestockIdAndDeviceType(10L, DeviceType.TRACKER))
                .thenReturn(Optional.of(tracker));

        var result = service.getActiveInstallationByLivestock(10L);

        assertThat(result).isPresent();
        assertThat(result.get().deviceId()).isEqualTo(5L);
    }

    @Test
    void shouldResolveEarTagForLivestockGpsWhenTrackerIsNotInstalled() {
        Installation earTag = new Installation(6L, 10L, 100L);
        earTag.setId(51L);
        when(installationRepository.findActiveByLivestockIdAndDeviceType(10L, DeviceType.TRACKER))
                .thenReturn(Optional.empty());
        when(installationRepository.findActiveByLivestockIdAndDeviceType(10L, DeviceType.EAR_TAG))
                .thenReturn(Optional.of(earTag));

        var result = service.getActiveInstallationByLivestock(10L);

        assertThat(result).isPresent();
        assertThat(result.get().deviceId()).isEqualTo(6L);
    }

    @Test
    void findActiveByLivestockIdsFiltersRemovedInstallations() {
        // NIX-202: a re-bound device (old removed row + new active row) and a
        // fully unbound device must not appear in the active set.
        Installation activeRebound = new Installation(7L, 20L, 1L);
        Installation removedOldBind = new Installation(7L, 10L, 1L);
        removedOldBind.remove();
        Installation removedUnbound = new Installation(8L, 10L, 1L);
        removedUnbound.remove();
        when(installationRepository.findByLivestockIdIn(java.util.List.of(10L, 20L)))
                .thenReturn(java.util.List.of(activeRebound, removedOldBind, removedUnbound));

        var result = service.findActiveByLivestockIds(java.util.List.of(10L, 20L));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).deviceId()).isEqualTo(7L);
        assertThat(result.get(0).livestockId()).isEqualTo(20L);
        assertThat(result.get(0).removedAt()).isNull();
    }

    @Test
    void findActiveByLivestockIdsReturnsEmptyForEmptyInput() {
        assertThat(service.findActiveByLivestockIds(java.util.List.of())).isEmpty();
        assertThat(service.findActiveByLivestockIds(null)).isEmpty();
        org.mockito.Mockito.verifyNoInteractions(installationRepository);
    }

    // ── Unbind closes the device's alerts (GitLab issue #125) ─────────

    @Test
    void removeClosesTheDeviceAlertsAsUnbound() {
        Installation installation = new Installation(7L, 10L, 100L);
        installation.setId(50L);
        when(installationRepository.findActiveByDeviceId(7L)).thenReturn(Optional.of(installation));
        when(ranchQueryPort.findLivestockById(10L)).thenReturn(Optional.of(
                new com.smartlivestock.iot.domain.port.dto.LivestockInfo(
                        10L, 1L, "LIV-010", "FEMALE", null, null)));

        service.remove(7L, 100L);

        assertThat(installation.getRemovedAt()).isNotNull();
        verify(installationRepository).save(installation);
        verify(deviceAlertLifecycleService).resolveDeviceAlerts(
                7L, DeviceAlertLifecycleService.RESOLVED_DEVICE_UNBOUND);
    }

    @Test
    void removeByIdClosesTheDeviceAlertsAsUnbound() {
        Installation installation = new Installation(7L, 10L, 100L);
        installation.setId(50L);
        when(installationRepository.findById(50L)).thenReturn(Optional.of(installation));
        when(installationRepository.save(any(Installation.class))).thenAnswer(inv -> inv.getArgument(0));

        var result = service.removeById(50L);

        assertThat(result.active()).isFalse();
        assertThat(result.removedAt()).isNotNull();
        verify(deviceAlertLifecycleService).resolveDeviceAlerts(
                7L, DeviceAlertLifecycleService.RESOLVED_DEVICE_UNBOUND);
    }

    @Test
    void removeWithoutActiveInstallationTouchesNoAlerts() {
        when(installationRepository.findActiveByDeviceId(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remove(7L, 100L))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));

        verify(deviceAlertLifecycleService, never()).resolveDeviceAlerts(any(), any());
    }
}
