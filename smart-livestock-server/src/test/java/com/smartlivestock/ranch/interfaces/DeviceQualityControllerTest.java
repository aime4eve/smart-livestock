package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.interfaces.support.AppResourceOwnershipGuard;
import com.smartlivestock.iot.domain.repository.DeviceLicenseRepository;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.ranch.application.quality.CalibrationProperties;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Issue #78 P3-T4: quality read API and farm ownership. */
@ExtendWith(MockitoExtension.class)
class DeviceQualityControllerTest {

    private static final long TENANT_ID = 1L;

    @Mock private DeviceGpsQualityRepository qualityRepository;
    @Mock private DeviceSignalPort deviceSignalPort;
    @Mock private IdentityQueryPort identityQueryPort;
    @Mock private DeviceRepository deviceRepository;
    @Mock private InstallationRepository installationRepository;
    @Mock private DeviceLicenseRepository deviceLicenseRepository;
    @Mock private RanchQueryPort ranchQueryPort;
    @Mock private IoTQueryPort iotQueryPort;

    private DeviceQualityController controller;

    @BeforeEach
    void setUp() {
        // REAL guard wired to mocked repositories — the unbound-release
        // assertions must pin the production tenant semantics (404 for
        // foreign/unknown, platform-admin bypass), not a stub's behaviour.
        AppResourceOwnershipGuard guard = new AppResourceOwnershipGuard(
                deviceRepository, installationRepository, deviceLicenseRepository,
                ranchQueryPort);
        controller = new DeviceQualityController(
                qualityRepository, deviceSignalPort, identityQueryPort, guard,
                iotQueryPort, new CalibrationProperties());
        TenantContext.setCurrentTenant(TENANT_ID);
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

    // ── A7 unbound read release (lifecycle plan 2026-12-19 Task 7) ────────

    @Nested
    class UnboundReadRelease {

        @BeforeEach
        void givenUnboundDeviceVisibleToRepository() {
            // Device 77 is NOT in the installed signals — every read of it
            // takes the release branch (tenant guard + ACTIVE/locating gate).
            lenient().when(deviceRepository.findById(77L))
                    .thenReturn(Optional.of(device(77L, TENANT_ID, "TRACKER")));
        }

        @Test
        void unboundCalibratedDeviceReturnsItsQualityRow() {
            lenient().when(iotQueryPort.findDeviceLifecycleInfo(77L))
                    .thenReturn(Optional.of(new IoTQueryPort.DeviceLifecycleInfo("ACTIVE", "TRACKER")));
            lenient().when(qualityRepository.findById(77L)).thenReturn(Optional.of(quality(77L)));

            var response = controller.deviceQuality(77L);

            assertThat(response.getBody().getData().deviceId()).isEqualTo(77L);
            assertThat(response.getBody().getData().eP95M()).isEqualByComparingTo("12.5");
        }

        @Test
        void unboundDeviceWithoutQualityRowKeepsNoDataNotFound() {
            lenient().when(iotQueryPort.findDeviceLifecycleInfo(77L))
                    .thenReturn(Optional.of(new IoTQueryPort.DeviceLifecycleInfo("ACTIVE", "TRACKER")));
            lenient().when(qualityRepository.findById(77L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> controller.deviceQuality(77L))
                    .isInstanceOf(ApiException.class)
                    .hasFieldOrPropertyWithValue("code", ErrorCode.RESOURCE_NOT_FOUND);
        }

        @Test
        void crossTenantUnboundDeviceAnswersLikeUnknownByTenantGuard() {
            // Review S6/P1-1: the install filter WAS the only tenant check;
            // after the release the guard must intercept — and its semantics
            // answer 404 "unknown", never revealing foreign existence.
            lenient().when(deviceRepository.findById(88L))
                    .thenReturn(Optional.of(device(88L, 2L, "TRACKER")));

            assertThatThrownBy(() -> controller.deviceQuality(88L))
                    .isInstanceOf(ApiException.class)
                    .hasFieldOrPropertyWithValue("code", ErrorCode.RESOURCE_NOT_FOUND);
            // The 404 was produced by the guard, not by a quality lookup.
            verify(qualityRepository, never()).findById(88L);
        }

        @Test
        void unknownDeviceAnswersTheSameAsCrossTenant() {
            lenient().when(deviceRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> controller.deviceQuality(999L))
                    .isInstanceOf(ApiException.class)
                    .hasFieldOrPropertyWithValue("code", ErrorCode.RESOURCE_NOT_FOUND);
            verify(qualityRepository, never()).findById(999L);
        }

        @Test
        void platformAdminReadsUnboundForeignDevice() {
            // Platform admin carries an empty tenant context — the guard
            // skips by design and the foreign unbound device is readable.
            TenantContext.clear();
            lenient().when(iotQueryPort.findDeviceLifecycleInfo(77L))
                    .thenReturn(Optional.of(new IoTQueryPort.DeviceLifecycleInfo("ACTIVE", "TRACKER")));
            lenient().when(qualityRepository.findById(77L)).thenReturn(Optional.of(quality(77L)));

            var response = controller.deviceQuality(77L);

            assertThat(response.getBody().getData().deviceId()).isEqualTo(77L);
        }

        @Test
        void unboundNonActiveDeviceStaysNotFound() {
            lenient().when(iotQueryPort.findDeviceLifecycleInfo(77L))
                    .thenReturn(Optional.of(new IoTQueryPort.DeviceLifecycleInfo("INVENTORY", "TRACKER")));

            assertThatThrownBy(() -> controller.deviceQuality(77L))
                    .isInstanceOf(ApiException.class)
                    .hasFieldOrPropertyWithValue("code", ErrorCode.RESOURCE_NOT_FOUND);
            verify(qualityRepository, never()).findById(77L);
        }

        @Test
        void unboundNonLocatingTypeStaysNotFound() {
            lenient().when(iotQueryPort.findDeviceLifecycleInfo(77L))
                    .thenReturn(Optional.of(new IoTQueryPort.DeviceLifecycleInfo("ACTIVE", "CAPSULE")));

            assertThatThrownBy(() -> controller.deviceQuality(77L))
                    .isInstanceOf(ApiException.class)
                    .hasFieldOrPropertyWithValue("code", ErrorCode.RESOURCE_NOT_FOUND);
            verify(qualityRepository, never()).findById(77L);
        }
    }

    private static Device device(long id, Long tenantId, String typeName) {
        Device device = new Device();
        device.setId(id);
        device.setTenantId(tenantId);
        device.setDeviceType(com.smartlivestock.iot.domain.model.DeviceType.valueOf(typeName));
        return device;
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
