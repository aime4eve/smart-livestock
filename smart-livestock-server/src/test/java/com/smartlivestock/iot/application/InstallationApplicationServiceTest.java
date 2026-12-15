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
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.ranch.application.service.DeviceAlertLifecycleService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.application.signal.SignalEventType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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

    @InjectMocks
    private InstallationApplicationService service;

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
