package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.application.signal.SignalEventType;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static java.util.List.of;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * GitLab issue #125 + plan Task 4: when a device leaves the farm's monitored
 * set, its device-scoped rows must close with an explicit reason — ACTIVE and
 * NEEDS_ON_SITE alike (an unbound device's to-do row would otherwise hang in
 * the current-alerts numbers forever) — and every DEVICE_ALERT_TYPE's
 * suppression clears with it. Nothing else may be touched (fence rows, other
 * devices, already resolved rows).
 */
@ExtendWith(MockitoExtension.class)
class DeviceAlertLifecycleServiceTest {

    private static final long DEVICE_ID = 307L;
    private static final long FARM_ID = 1L;

    /** The exact open-state set the removal must close (Task 4). */
    private static final List<AlertStatus> OPEN_STATES =
            of(AlertStatus.ACTIVE, AlertStatus.NEEDS_ON_SITE);

    @Mock
    private AlertRepository alertRepository;

    @Mock
    private SignalRevisionService signalRevisionService;

    @Mock
    private AlertSuppressionService suppressionService;

    @InjectMocks
    private DeviceAlertLifecycleService service;

    @Test
    void resolvesOpenDeviceAlertsOfEveryDeviceScopedTypeWithTheReason() {
        Map<AlertType, Alert> open = new EnumMap<>(AlertType.class);
        for (AlertType type : DeviceAlertLifecycleService.DEVICE_ALERT_TYPES) {
            Alert alert = deviceAlert(type);
            open.put(type, alert);
            when(alertRepository.findByDeviceIdAndTypeAndStatusIn(
                    DEVICE_ID, type, OPEN_STATES)).thenReturn(of(alert));
            when(alertRepository.save(alert)).thenReturn(alert);
        }

        int resolved = service.resolveDeviceAlerts(
                DEVICE_ID, DeviceAlertLifecycleService.RESOLVED_DEVICE_UNBOUND);

        assertThat(resolved).isEqualTo(5);
        for (Alert alert : open.values()) {
            assertThat(alert.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
            assertThat(alert.getResolvedType()).isEqualTo("DEVICE_UNBOUND");
            assertThat(alert.getResolvedAt()).isNotNull();
        }
        // One alert-revision bump per resolved row (ids come from persistence,
        // so they are all null here and the calls are indistinguishable).
        verify(signalRevisionService, times(5)).bumpStatus(
                FARM_ID, SignalEventType.ALERT_CHANGED, "ALERT", null);
    }

    @Test
    void resolvesSeveralRowsOfTheSameType() {
        Alert first = deviceAlert(AlertType.DEVICE_OFFLINE);
        Alert second = deviceAlert(AlertType.DEVICE_OFFLINE);
        when(alertRepository.findByDeviceIdAndTypeAndStatusIn(
                DEVICE_ID, AlertType.DEVICE_OFFLINE, OPEN_STATES))
                .thenReturn(of(first, second));
        when(alertRepository.save(first)).thenReturn(first);
        when(alertRepository.save(second)).thenReturn(second);

        int resolved = service.resolveDeviceAlerts(
                DEVICE_ID, DeviceAlertLifecycleService.RESOLVED_DEVICE_DELETED);

        assertThat(resolved).isEqualTo(2);
        assertThat(first.getResolvedType()).isEqualTo("DEVICE_DELETED");
        assertThat(second.getResolvedType()).isEqualTo("DEVICE_DELETED");
        // One revision bump per row, not one per type.
        verify(signalRevisionService, times(2)).bumpStatus(
                FARM_ID, SignalEventType.ALERT_CHANGED, "ALERT", null);
    }

    @Test
    void closesNeedsOnSiteRowsAlongsideActiveOnes() {
        // Task 4: the aging to-do row closes with the active ticket —
        // autoResolve accepts both open states.
        Alert active = deviceAlert(AlertType.DEVICE_OFFLINE);
        Alert todo = Alert.needsOnSite(FARM_ID, 48L, null, DEVICE_ID,
                AlertType.DEVICE_OFFLINE, Severity.WARNING, "offline to-do",
                DeviceAlertLifecycleService.RESOLVED_OFFLINE_AGING, Instant.now());
        when(alertRepository.findByDeviceIdAndTypeAndStatusIn(
                DEVICE_ID, AlertType.DEVICE_OFFLINE, OPEN_STATES))
                .thenReturn(of(active, todo));
        when(alertRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        int resolved = service.resolveDeviceAlerts(
                DEVICE_ID, DeviceAlertLifecycleService.RESOLVED_DEVICE_UNBOUND);

        assertThat(resolved).isEqualTo(2);
        assertThat(active.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
        assertThat(todo.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
    }

    @Test
    void clearsTheSuppressionOfEveryDeviceScopedType() {
        // Task 4: the removal releases every type's suppression — otherwise a
        // re-bound device would inherit its predecessor's silences.
        service.resolveDeviceAlerts(
                DEVICE_ID, DeviceAlertLifecycleService.RESOLVED_DEVICE_DELETED);

        for (AlertType type : DeviceAlertLifecycleService.DEVICE_ALERT_TYPES) {
            verify(suppressionService).clearDeviceScopes(DEVICE_ID, type,
                    AlertSuppressionService.REASON_DEVICE_REMOVED);
        }
    }

    @Test
    void queriesOnlyTheDeviceScopedTypesOfThatDevice() {
        service.resolveDeviceAlerts(DEVICE_ID, DeviceAlertLifecycleService.RESOLVED_DEVICE_DELETED);

        for (AlertType type : DeviceAlertLifecycleService.DEVICE_ALERT_TYPES) {
            verify(alertRepository).findByDeviceIdAndTypeAndStatusIn(DEVICE_ID, type, OPEN_STATES);
        }
        // Fence rows describe the animal's position and stay as they are.
        verify(alertRepository, never()).findByDeviceIdAndTypeAndStatusIn(
                eq(DEVICE_ID), eq(AlertType.FENCE_APPROACH), any());
        verify(alertRepository, never()).findByDeviceIdAndTypeAndStatusIn(
                eq(DEVICE_ID), eq(AlertType.FENCE_BREACH), any());
        // No other device is looked at.
        verify(alertRepository, never()).findByDeviceIdAndTypeAndStatusIn(
                argThat((Long deviceId) -> !Long.valueOf(DEVICE_ID).equals(deviceId)), any(), any());
    }

    @Test
    void reportsZeroResolvedRowsButStillClearsEverySuppression() {
        int resolved = service.resolveDeviceAlerts(
                DEVICE_ID, DeviceAlertLifecycleService.RESOLVED_DEVICE_UNBOUND);

        assertThat(resolved).isZero();
        verify(alertRepository, never()).save(any());
        verifyNoInteractions(signalRevisionService);
        for (AlertType type : DeviceAlertLifecycleService.DEVICE_ALERT_TYPES) {
            verify(suppressionService).clearDeviceScopes(DEVICE_ID, type,
                    AlertSuppressionService.REASON_DEVICE_REMOVED);
        }
    }

    private static Alert deviceAlert(AlertType type) {
        return new Alert(FARM_ID, 48L, null, DEVICE_ID, type, Severity.WARNING, "device alert");
    }
}
