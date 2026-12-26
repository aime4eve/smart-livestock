package com.smartlivestock.iot.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceStatus;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.model.LinkQualityStats;
import com.smartlivestock.ranch.application.service.AlertSuppressionService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Dismiss = silence for LINK_QUALITY (plan Task 3, spec §2.2): an EDGE
 * evaluation whose scope the ranch dismissed must not rebuild the row — the
 * suppression clears on STABLE recovery (Task 4). No suppression: the EDGE
 * row is created exactly as before.
 */
@ExtendWith(MockitoExtension.class)
class DeviceLinkQualityServiceTest {

    private static final long FARM_ID = 1L;
    private static final long DEVICE_ID = 7L;
    private static final String GATEWAY = "gw-1";

    @Mock private com.smartlivestock.iot.domain.repository.DeviceTelemetryLogRepository
            deviceTelemetryLogRepository;
    @Mock private AlertRepository alertRepository;
    @Mock private SignalRevisionService signalRevisionService;
    @Mock private AlertSuppressionService suppressionService;

    private DeviceLinkQualityService service;

    @BeforeEach
    void setUp() {
        service = new DeviceLinkQualityService(deviceTelemetryLogRepository,
                event -> { }, alertRepository, new ObjectMapper(),
                signalRevisionService, suppressionService);
        // @Value fields stay 0.0 outside the Spring container: pin real tiers.
        org.springframework.test.util.ReflectionTestUtils.setField(
                service, "weakThreshold", -90.0);
        org.springframework.test.util.ReflectionTestUtils.setField(
                service, "edgeThreshold", -100.0);
    }

    @Test
    void edgeWithoutSuppressionCreatesTheAlert() {
        stubEdgeStats();
        when(alertRepository.findByDeviceIdAndTypeAndStatus(
                DEVICE_ID, AlertType.LINK_QUALITY, AlertStatus.ACTIVE))
                .thenReturn(List.of());
        when(suppressionService.shouldSuppressDeviceAlert(
                FARM_ID, DEVICE_ID, AlertType.LINK_QUALITY)).thenReturn(false);

        service.evaluate(device(), FARM_ID, GATEWAY);

        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(AlertType.LINK_QUALITY);
        assertThat(captor.getValue().getStatus()).isEqualTo(AlertStatus.ACTIVE);
    }

    @Test
    void silencedEdgeEvaluationDoesNotRebuildTheAlert() {
        stubEdgeStats();
        when(alertRepository.findByDeviceIdAndTypeAndStatus(
                DEVICE_ID, AlertType.LINK_QUALITY, AlertStatus.ACTIVE))
                .thenReturn(List.of());
        when(suppressionService.shouldSuppressDeviceAlert(
                FARM_ID, DEVICE_ID, AlertType.LINK_QUALITY)).thenReturn(true);

        service.evaluate(device(), FARM_ID, GATEWAY);

        verify(alertRepository, never()).save(any());
    }

    @Test
    void stableRecoveryClearsTheSuppressionEvenWithoutAnActiveRow() {
        // STABLE tier, no ACTIVE row (the ranch dismissed the episode):
        // the suppression must clear or the next EDGE would stay silent.
        when(deviceTelemetryLogRepository.recentLinkQuality(
                eq(DEVICE_ID), eq(GATEWAY), any(Instant.class), anyInt()))
                .thenReturn(Optional.of(new LinkQualityStats(-70.0, null, 30)));
        when(alertRepository.findByDeviceIdAndTypeAndStatus(
                DEVICE_ID, AlertType.LINK_QUALITY, AlertStatus.ACTIVE))
                .thenReturn(List.of());

        service.evaluate(device(), FARM_ID, GATEWAY);

        verify(suppressionService).clearDeviceScopes(DEVICE_ID, AlertType.LINK_QUALITY,
                AlertSuppressionService.REASON_LINK_STABLE);
        verify(alertRepository, never()).save(any());
    }

    // ── fixtures ─────────────────────────────────────────────────────────

    private Device device() {
        Device device = new Device();
        device.setId(DEVICE_ID);
        device.setDeviceType(DeviceType.TRACKER);
        device.setStatus(DeviceStatus.ACTIVE);
        device.setDeviceCode("TRK-7");
        return device;
    }

    /** 30 frames averaging -105 dBm through gw-1 → EDGE below the -100 gate. */
    private void stubEdgeStats() {
        when(deviceTelemetryLogRepository.recentLinkQuality(
                eq(DEVICE_ID), eq(GATEWAY), any(Instant.class), anyInt()))
                .thenReturn(Optional.of(new LinkQualityStats(-105.0, null, 30)));
    }
}
