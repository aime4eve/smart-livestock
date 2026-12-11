package com.smartlivestock.iot.application;

import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeviceRuntimeStatusReconcilerTest {

    private static final int BATCH = 500;

    @Mock private DeviceRepository deviceRepository;

    private DeviceRuntimeStatusReconciler reconciler() {
        return new DeviceRuntimeStatusReconciler(deviceRepository, 2, BATCH, 300_000L);
    }

    private Device device(long id, String runtimeStatus, Instant lastOnlineAt, Instant lastSyncedAt) {
        Device device = new Device();
        device.setId(id);
        device.setRuntimeStatus(runtimeStatus);
        device.setLastOnlineAt(lastOnlineAt);
        device.setLastTelemetrySyncedAt(lastSyncedAt);
        return device;
    }

    @Test
    void staleOnlineDeviceBecomesOffline() {
        Device stale = device(1L, Device.RUNTIME_STATUS_ONLINE,
                Instant.now().minusSeconds(3 * 3600), null);
        when(deviceRepository.findActivePaged(0, BATCH)).thenReturn(List.of(stale));

        DeviceRuntimeStatusReconciler.Result result = reconciler().reconcile();

        assertThat(stale.getRuntimeStatus()).isEqualTo(Device.RUNTIME_STATUS_OFFLINE);
        assertThat(result.changed()).isEqualTo(1);
        assertThat(result.wentOffline()).isEqualTo(1);
        verify(deviceRepository).updateRuntimeStatus(1L, Device.RUNTIME_STATUS_OFFLINE);
    }

    @Test
    void freshOfflineDeviceBecomesOnline() {
        Device fresh = device(2L, Device.RUNTIME_STATUS_OFFLINE, null,
                Instant.now().minusSeconds(60));
        when(deviceRepository.findActivePaged(0, BATCH)).thenReturn(List.of(fresh));

        DeviceRuntimeStatusReconciler.Result result = reconciler().reconcile();

        assertThat(fresh.getRuntimeStatus()).isEqualTo(Device.RUNTIME_STATUS_ONLINE);
        assertThat(result.wentOnline()).isEqualTo(1);
        verify(deviceRepository).updateRuntimeStatus(2L, Device.RUNTIME_STATUS_ONLINE);
    }

    @Test
    void unchangedStatusIsNotWritten() {
        Device freshOnline = device(3L, Device.RUNTIME_STATUS_ONLINE, Instant.now(), null);
        Device staleOffline = device(4L, Device.RUNTIME_STATUS_OFFLINE,
                Instant.now().minusSeconds(3 * 3600), null);
        when(deviceRepository.findActivePaged(0, BATCH))
                .thenReturn(List.of(freshOnline, staleOffline));

        DeviceRuntimeStatusReconciler.Result result = reconciler().reconcile();

        assertThat(result.changed()).isZero();
        assertThat(result.scanned()).isEqualTo(2);
        verify(deviceRepository, never()).updateRuntimeStatus(any(), any());
    }

    @Test
    void deviceWithoutAnySignalIsOffline() {
        Device neverReported = device(5L, null, null, null);
        when(deviceRepository.findActivePaged(0, BATCH)).thenReturn(List.of(neverReported));

        reconciler().reconcile();

        assertThat(neverReported.getRuntimeStatus()).isEqualTo(Device.RUNTIME_STATUS_OFFLINE);
    }

    @Test
    void newestOfTheTwoSignalsWins() {
        Device device = device(6L, Device.RUNTIME_STATUS_OFFLINE,
                Instant.now().minusSeconds(3 * 3600), Instant.now().minusSeconds(30));
        when(deviceRepository.findActivePaged(0, BATCH)).thenReturn(List.of(device));

        reconciler().reconcile();

        assertThat(device.getRuntimeStatus()).isEqualTo(Device.RUNTIME_STATUS_ONLINE);
    }

    @Test
    void pagesUntilShortPage() {
        Device first = device(7L, Device.RUNTIME_STATUS_ONLINE, Instant.now(), null);
        Device second = device(8L, Device.RUNTIME_STATUS_ONLINE, Instant.now(), null);
        DeviceRuntimeStatusReconciler twoPerPage =
                new DeviceRuntimeStatusReconciler(deviceRepository, 2, 2, 300_000L);
        when(deviceRepository.findActivePaged(0, 2)).thenReturn(List.of(first, second));
        when(deviceRepository.findActivePaged(2, 2)).thenReturn(List.of());

        DeviceRuntimeStatusReconciler.Result result = twoPerPage.reconcile();

        assertThat(result.scanned()).isEqualTo(2);
        assertThat(result.changed()).isZero();
        verify(deviceRepository).findActivePaged(2, 2);
    }
}
