package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.application.dto.DeviceAlertAdminRowDto;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.shared.common.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Issue #126: cross-tenant device-alert read model — status mapping, farm
 * scope resolution (tenant/farm/unfiltered) and the LEFT-JOIN-shaped device
 * enrichment (soft-deleted devices keep their alert rows' context).
 */
@ExtendWith(MockitoExtension.class)
class DeviceAlertAdminQueryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-17T08:00:00Z");

    @Mock private AlertRepository alertRepository;
    @Mock private IoTQueryPort ioTQueryPort;
    @Mock private IdentityQueryPort identityQueryPort;

    private DeviceAlertAdminQueryService service() {
        return new DeviceAlertAdminQueryService(alertRepository, ioTQueryPort, identityQueryPort);
    }

    private Alert deviceAlert(long id, long deviceId, AlertStatus status) {
        Alert alert = new Alert(1L, 7L, null, deviceId, AlertType.DEVICE_OFFLINE,
                Severity.WARNING, "offline");
        alert.setId(id);
        alert.setStatus(status);
        alert.setCreatedAt(NOW.minus(Duration.ofDays(9)));
        if (status != AlertStatus.ACTIVE) {
            alert.setResolvedType(DeviceAlertLifecycleService.RESOLVED_OFFLINE_AGING);
            alert.setResolvedAt(NOW.minus(Duration.ofDays(2)));
        }
        return alert;
    }

    @SuppressWarnings("unchecked")
    private Collection<AlertStatus> capturedStatuses() {
        ArgumentCaptor<Collection<AlertStatus>> captor =
                ArgumentCaptor.forClass(Collection.class);
        verify(alertRepository).findPlatformDeviceAlertPage(
                captor.capture(), any(), any(), any(), org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt());
        return captor.getValue();
    }

    @Test
    void statusActiveMapsToActiveOnly() {
        when(identityQueryPort.findAllFarmIds()).thenReturn(List.of(1L));
        when(alertRepository.findPlatformDeviceAlertPage(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new AlertRepository.AlertPage<>(List.of(), 0));

        service().list("active", null, null, null, 1, 20);

        assertThat(capturedStatuses()).containsExactly(AlertStatus.ACTIVE);
    }

    @Test
    void statusArchivedAndNeedsOnSiteMapToTheirStates() {
        when(identityQueryPort.findAllFarmIds()).thenReturn(List.of(1L));
        when(alertRepository.findPlatformDeviceAlertPage(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new AlertRepository.AlertPage<>(List.of(), 0));

        service().list("needs_on_site", null, null, null, 1, 20);
        service().list("ARCHIVED", null, null, null, 1, 20);

        ArgumentCaptor<Collection<AlertStatus>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(alertRepository, times(2)).findPlatformDeviceAlertPage(
                captor.capture(), any(), any(), any(), anyInt(), anyInt());
        assertThat(captor.getAllValues().get(0)).containsExactly(AlertStatus.NEEDS_ON_SITE);
        assertThat(captor.getAllValues().get(1)).containsExactly(AlertStatus.ARCHIVED);
    }

    @Test
    void statusAllOrNullSpansEveryState() {
        when(identityQueryPort.findAllFarmIds()).thenReturn(List.of(1L));
        when(alertRepository.findPlatformDeviceAlertPage(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new AlertRepository.AlertPage<>(List.of(), 0));

        service().list("all", null, null, null, 1, 20);
        service().list(null, null, null, null, 1, 20);

        ArgumentCaptor<Collection<AlertStatus>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(alertRepository, times(2)).findPlatformDeviceAlertPage(
                captor.capture(), any(), any(), any(), anyInt(), anyInt());
        assertThat(captor.getAllValues().get(0)).contains(AlertStatus.values());
        assertThat(captor.getAllValues().get(1)).contains(AlertStatus.values());
    }

    @Test
    void invalidStatusIsRejected() {
        assertThatThrownBy(() -> service().list("bogus", null, null, null, 1, 20))
                .isInstanceOf(ApiException.class);
        verify(alertRepository, never()).findPlatformDeviceAlertPage(
                any(), any(), any(), any(), anyInt(), anyInt());
    }

    @Test
    void alwaysScopedToDeviceAlertTypes() {
        when(identityQueryPort.findAllFarmIds()).thenReturn(List.of(1L));
        when(alertRepository.findPlatformDeviceAlertPage(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new AlertRepository.AlertPage<>(List.of(), 0));

        service().list("all", null, null, null, 1, 20);

        ArgumentCaptor<Collection<String>> types = ArgumentCaptor.forClass(Collection.class);
        verify(alertRepository).findPlatformDeviceAlertPage(any(), types.capture(),
                any(), any(), anyInt(), anyInt());
        assertThat(types.getValue()).containsExactlyInAnyOrderElementsOf(
                DeviceAlertLifecycleService.DEVICE_ALERT_TYPES.stream()
                        .map(Enum::name).toList());
    }

    @Test
    void tenantFilterResolvesToFarmIds() {
        when(identityQueryPort.findFarmIdsByTenantId(9L)).thenReturn(List.of(101L, 102L));
        when(alertRepository.findPlatformDeviceAlertPage(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new AlertRepository.AlertPage<>(List.of(), 0));

        service().list("all", null, 9L, null, 1, 20);

        ArgumentCaptor<Collection<Long>> farmIds = ArgumentCaptor.forClass(Collection.class);
        verify(alertRepository).findPlatformDeviceAlertPage(any(), any(), farmIds.capture(),
                any(), anyInt(), anyInt());
        assertThat(farmIds.getValue()).containsExactlyInAnyOrder(101L, 102L);
    }

    @Test
    void farmFilterWinsOverTenantAndUnfilteredScansEveryFarm() {
        when(identityQueryPort.findAllFarmIds()).thenReturn(List.of(1L, 2L, 3L));
        when(alertRepository.findPlatformDeviceAlertPage(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new AlertRepository.AlertPage<>(List.of(), 0));

        service().list("all", null, 9L, 5L, 1, 20);

        ArgumentCaptor<Collection<Long>> farmIds = ArgumentCaptor.forClass(Collection.class);
        verify(alertRepository).findPlatformDeviceAlertPage(any(), any(), farmIds.capture(),
                any(), anyInt(), anyInt());
        assertThat(farmIds.getValue()).containsExactly(5L);

        service().list("all", null, null, null, 1, 20);
        verify(identityQueryPort).findAllFarmIds();
    }

    @Test
    void tenantWithoutFarmsAnswersEmptyPageWithoutQuerying() {
        when(identityQueryPort.findFarmIdsByTenantId(9L)).thenReturn(List.of());

        AlertRepository.AlertPage<DeviceAlertAdminRowDto> page =
                service().list("all", null, 9L, null, 1, 20);

        assertThat(page.items()).isEmpty();
        assertThat(page.total()).isZero();
        verify(alertRepository, never()).findPlatformDeviceAlertPage(
                any(), any(), any(), any(), anyInt(), anyInt());
    }

    @Test
    void rowsCarryDeviceContextFromThePort() {
        when(identityQueryPort.findAllFarmIds()).thenReturn(List.of(1L));
        Alert offline = deviceAlert(11L, 21L, AlertStatus.ACTIVE);
        Alert archived = deviceAlert(12L, 22L, AlertStatus.ARCHIVED);
        when(alertRepository.findPlatformDeviceAlertPage(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new AlertRepository.AlertPage<>(List.of(offline, archived), 2));
        when(ioTQueryPort.findDeviceAlertInfosByIds(List.of(21L, 22L))).thenReturn(List.of(
                new IoTQueryPort.DeviceAlertInfo(21L, "CAP-21", "00956906000fb9c4",
                        NOW.minus(Duration.ofDays(8)), null),
                new IoTQueryPort.DeviceAlertInfo(22L, "CAP-22", "00956906000abcde",
                        NOW.minus(Duration.ofDays(40)), NOW.minus(Duration.ofDays(35)))));

        AlertRepository.AlertPage<DeviceAlertAdminRowDto> page =
                service().list("all", null, null, null, 1, 20);

        assertThat(page.total()).isEqualTo(2);
        DeviceAlertAdminRowDto row1 = page.items().get(0);
        assertThat(row1.alertId()).isEqualTo(11L);
        assertThat(row1.deviceId()).isEqualTo(21L);
        assertThat(row1.deviceName()).isEqualTo("CAP-21");
        assertThat(row1.devEui()).isEqualTo("00956906000fb9c4");
        assertThat(row1.lastOnlineAt()).isEqualTo(NOW.minus(Duration.ofDays(8)));
        assertThat(row1.deletedAt()).isNull();
        assertThat(row1.status()).isEqualTo("ACTIVE");
        assertThat(row1.type()).isEqualTo("DEVICE_OFFLINE");
        assertThat(row1.farmId()).isEqualTo(1L);
        assertThat(row1.livestockId()).isEqualTo(7L);

        DeviceAlertAdminRowDto row2 = page.items().get(1);
        assertThat(row2.status()).isEqualTo("ARCHIVED");
        assertThat(row2.resolvedType())
                .isEqualTo(DeviceAlertLifecycleService.RESOLVED_OFFLINE_AGING);
        assertThat(row2.resolvedAt()).isEqualTo(NOW.minus(Duration.ofDays(2)));
        assertThat(row2.deletedAt()).isEqualTo(NOW.minus(Duration.ofDays(35)));
    }

    @Test
    void devicePinFiltersToTheDeviceHistory() {
        when(identityQueryPort.findAllFarmIds()).thenReturn(List.of(1L));
        when(alertRepository.findPlatformDeviceAlertPage(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new AlertRepository.AlertPage<>(List.of(), 0));

        service().list("all", 21L, null, null, 1, 20);

        verify(alertRepository).findPlatformDeviceAlertPage(
                any(), any(), any(), eq(21L), anyInt(), anyInt());
    }

    @Test
    void deletedDeviceStillEnrichesItsRows() {
        when(identityQueryPort.findAllFarmIds()).thenReturn(List.of(1L));
        Alert unbound = deviceAlert(13L, 23L, AlertStatus.AUTO_RESOLVED);
        unbound.setResolvedType(DeviceAlertLifecycleService.RESOLVED_DEVICE_UNBOUND);
        when(alertRepository.findPlatformDeviceAlertPage(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new AlertRepository.AlertPage<>(List.of(unbound), 1));
        when(ioTQueryPort.findDeviceAlertInfosByIds(List.of(23L))).thenReturn(List.of(
                new IoTQueryPort.DeviceAlertInfo(23L, "CAP-23", "00956906000f11f1",
                        NOW.minus(Duration.ofDays(3)), NOW.minus(Duration.ofDays(1)))));

        AlertRepository.AlertPage<DeviceAlertAdminRowDto> page =
                service().list("all", null, null, null, 1, 20);

        DeviceAlertAdminRowDto row = page.items().get(0);
        assertThat(row.deviceName()).isEqualTo("CAP-23");
        assertThat(row.devEui()).isEqualTo("00956906000f11f1");
        assertThat(row.deletedAt()).isEqualTo(NOW.minus(Duration.ofDays(1)));
        assertThat(row.status()).isEqualTo("AUTO_RESOLVED");
        assertThat(row.resolvedType())
                .isEqualTo(DeviceAlertLifecycleService.RESOLVED_DEVICE_UNBOUND);
    }

    @Test
    void unknownDeviceLeavesNullableFieldsNull() {
        when(identityQueryPort.findAllFarmIds()).thenReturn(List.of(1L));
        Alert orphan = deviceAlert(14L, 99L, AlertStatus.ACTIVE);
        when(alertRepository.findPlatformDeviceAlertPage(any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new AlertRepository.AlertPage<>(List.of(orphan), 1));
        when(ioTQueryPort.findDeviceAlertInfosByIds(List.of(99L))).thenReturn(List.of());

        AlertRepository.AlertPage<DeviceAlertAdminRowDto> page =
                service().list("all", null, null, null, 1, 20);

        DeviceAlertAdminRowDto row = page.items().get(0);
        assertThat(row.deviceName()).isNull();
        assertThat(row.devEui()).isNull();
        assertThat(row.lastOnlineAt()).isNull();
    }
}
