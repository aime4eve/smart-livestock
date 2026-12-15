package com.smartlivestock.ranch.infrastructure.acl;

import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.ranch.application.service.DeviceAlertLifecycleService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * GitLab issue #125: deleting an animal unbinds its devices, and each device
 * leaves the monitored set — its device-scoped alerts must close with it.
 */
@ExtendWith(MockitoExtension.class)
class IoTCommandPortImplTest {

    @Mock
    private InstallationRepository installationRepository;

    @Mock
    private DeviceAlertLifecycleService deviceAlertLifecycleService;

    @InjectMocks
    private IoTCommandPortImpl port;

    @Test
    void unbindingTheAnimalsDevicesClosesTheirAlerts() {
        Installation tracker = installation(5L, 10L, 50L);
        Installation earTag = installation(6L, 10L, 51L);
        when(installationRepository.findAllActiveByLivestockId(10L))
                .thenReturn(List.of(tracker, earTag));

        port.removeAllActiveInstallations(10L);

        assertThat(tracker.getRemovedAt()).isNotNull();
        assertThat(earTag.getRemovedAt()).isNotNull();
        // Each binding ends before its device's alerts are closed.
        InOrder inOrder = inOrder(installationRepository, deviceAlertLifecycleService);
        inOrder.verify(installationRepository).save(tracker);
        inOrder.verify(deviceAlertLifecycleService).resolveDeviceAlerts(
                5L, DeviceAlertLifecycleService.RESOLVED_DEVICE_UNBOUND);
        inOrder.verify(installationRepository).save(earTag);
        inOrder.verify(deviceAlertLifecycleService).resolveDeviceAlerts(
                6L, DeviceAlertLifecycleService.RESOLVED_DEVICE_UNBOUND);
    }

    @Test
    void animalWithoutDevicesTouchesNoAlerts() {
        when(installationRepository.findAllActiveByLivestockId(10L)).thenReturn(List.of());

        port.removeAllActiveInstallations(10L);

        verify(installationRepository, never()).save(any());
        verifyNoInteractions(deviceAlertLifecycleService);
    }

    private static Installation installation(Long deviceId, Long livestockId, Long id) {
        Installation installation = new Installation(deviceId, livestockId, 100L);
        installation.setId(id);
        return installation;
    }
}
