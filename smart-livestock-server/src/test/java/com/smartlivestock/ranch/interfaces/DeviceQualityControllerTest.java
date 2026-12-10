package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;

/** Issue #78 P3-T4: quality read API and farm ownership. */
@ExtendWith(MockitoExtension.class)
class DeviceQualityControllerTest {

    @Mock private DeviceGpsQualityRepository qualityRepository;
    @Mock private DeviceSignalPort deviceSignalPort;
    @Mock private IdentityQueryPort identityQueryPort;

    private DeviceQualityController controller;

    @BeforeEach
    void setUp() {
        controller = new DeviceQualityController(
                qualityRepository, deviceSignalPort, identityQueryPort);
        TenantContext.setCurrentTenant(1L);
        lenient().when(identityQueryPort.findFarmById(1L)).thenReturn(Optional.of(
                new FarmInfo(1L, 1L, "farm", null, null)));
        lenient().when(deviceSignalPort.findInstalledDeviceSignals()).thenReturn(List.of(
                new DeviceSignalPort.DeviceSignal(7L, 1L, 11L, "DEV-7", "online", Instant.now()),
                new DeviceSignalPort.DeviceSignal(8L, 1L, 12L, "DEV-8", "online", Instant.now()),
                new DeviceSignalPort.DeviceSignal(9L, 2L, 13L, "DEV-9", "online", Instant.now())));
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void deviceQualityReturnsThePersistedEstimate() {
        lenient().when(qualityRepository.findById(7L)).thenReturn(Optional.of(quality(7L)));

        var response = controller.deviceQuality(7L);

        assertThat(response.getBody().getData().deviceId()).isEqualTo(7L);
        assertThat(response.getBody().getData().eP95M()).isEqualByComparingTo("12.5");
        assertThat(response.getBody().getData().source()).isEqualTo("HISTORICAL_REST");
    }

    @Test
    void missingQualityRowIsNotFound() {
        lenient().when(qualityRepository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.deviceQuality(7L))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("code", ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    void farmQualityReturnsOnlyThatFarmsRows() {
        lenient().when(qualityRepository.findById(7L)).thenReturn(Optional.of(quality(7L)));
        lenient().when(qualityRepository.findById(8L)).thenReturn(Optional.of(quality(8L)));
        lenient().when(qualityRepository.findById(9L)).thenReturn(Optional.of(quality(9L)));

        var response = controller.farmQuality(1L);

        @SuppressWarnings("unchecked")
        List<?> items = (List<?>) response.getBody().getData().get("items");
        assertThat(items).hasSize(2);
        assertThat(response.getBody().getData().get("total")).isEqualTo(2);
    }

    @Test
    void anotherTenantCannotReadTheFarmQuality() {
        TenantContext.setCurrentTenant(99L);

        assertThatThrownBy(() -> controller.farmQuality(1L))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("code", ErrorCode.AUTH_FORBIDDEN);
    }

    @Test
    void uninstalledDeviceIsNotFound() {
        assertThatThrownBy(() -> controller.deviceQuality(999L))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("code", ErrorCode.RESOURCE_NOT_FOUND);
    }

    private static DeviceGpsQuality quality(long deviceId) {
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(deviceId);
        quality.setEP50M(BigDecimal.valueOf(8.0));
        quality.setEP95M(BigDecimal.valueOf(12.5));
        quality.setConfidence("MEDIUM");
        quality.setSource("HISTORICAL_REST");
        quality.setSampleCount(80);
        quality.setRestSampleCount(40);
        quality.setWindowStart(Instant.now().minusSeconds(86400));
        quality.setWindowEnd(Instant.now());
        quality.setUpdatedAt(Instant.now());
        return quality;
    }
}
