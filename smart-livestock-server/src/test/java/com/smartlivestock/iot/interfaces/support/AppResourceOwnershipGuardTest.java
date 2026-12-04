package com.smartlivestock.iot.interfaces.support;

import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceLicense;
import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.iot.domain.port.dto.LivestockInfo;
import com.smartlivestock.iot.domain.repository.DeviceLicenseRepository;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * GitLab #60 batch 1: tenant-scoped IoT ownership guards. Devices and device
 * licenses must belong to the current tenant; installations resolve their
 * owning farm through the installed livestock. Unknown / cross-tenant /
 * cross-farm ids answer 404 (RESOURCE_NOT_FOUND); an empty tenant context
 * (platform admin direct login) skips validation entirely. Wiring lands in
 * Task 3 — the guards and their contracts are established here.
 */
@ExtendWith(MockitoExtension.class)
class AppResourceOwnershipGuardTest {

    private static final long TENANT_A = 42L;
    private static final long TENANT_B = 43L;
    private static final long FARM_A = 10L;
    private static final long FARM_B = 20L;

    @Mock private DeviceRepository deviceRepository;
    @Mock private InstallationRepository installationRepository;
    @Mock private DeviceLicenseRepository deviceLicenseRepository;
    @Mock private RanchQueryPort ranchQueryPort;

    private AppResourceOwnershipGuard guard;

    @BeforeEach
    void setUp() {
        guard = new AppResourceOwnershipGuard(
                deviceRepository, installationRepository, deviceLicenseRepository, ranchQueryPort);
        TenantContext.setCurrentTenant(TENANT_A);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private static void assertNotFound(Runnable call) {
        assertThatThrownBy(call::run)
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> org.assertj.core.api.Assertions.assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
    }

    /** Captures the ApiException thrown by the call (test helper). */
    private static ApiException capture(Runnable call) {
        try {
            call.run();
        } catch (ApiException e) {
            return e;
        }
        throw new AssertionError("expected ApiException");
    }

    /**
     * Unknown-id and cross-tenant/cross-farm rejections must be byte-for-byte
     * identical (code AND message) — differing messages would let a caller
     * enumerate which ids exist elsewhere (existence leak).
     */
    private static void assertIndistinguishable(Runnable unknownCall, Runnable foreignCall) {
        ApiException unknown = capture(unknownCall);
        ApiException foreign = capture(foreignCall);
        assertThat(foreign.getCode()).as("errorCode").isEqualTo(unknown.getCode());
        // The echoed id naturally differs between the two calls; the MESSAGE
        // TEMPLATE before it must not — a suffix like "不存在于该牧场" would
        // let a caller enumerate which ids exist in someone else's scope.
        String unknownTemplate = unknown.getMessage()
                .substring(0, unknown.getMessage().lastIndexOf(": "));
        String foreignTemplate = foreign.getMessage()
                .substring(0, foreign.getMessage().lastIndexOf(": "));
        assertThat(foreignTemplate).as("message template").isEqualTo(unknownTemplate);
    }

    private static Device deviceOfTenant(Long id, Long tenantId) {
        Device d = new Device();
        d.setId(id);
        d.setTenantId(tenantId);
        return d;
    }

    private static Installation installationOf(Long id, Long deviceId, Long livestockId) {
        Installation i = new Installation(deviceId, livestockId, null);
        i.setId(id);
        return i;
    }

    private static DeviceLicense licenseOfTenant(Long id, Long tenantId) {
        DeviceLicense l = new DeviceLicense();
        l.setId(id);
        l.setTenantId(tenantId);
        return l;
    }

    private static LivestockInfo livestockOfFarm(Long id, Long farmId) {
        return new LivestockInfo(id, farmId, "LB-001", "F", null, null);
    }

    @Nested
    class DeviceInTenant {

        @Test
        void sameTenant_passes() {
            when(deviceRepository.findById(1L)).thenReturn(Optional.of(deviceOfTenant(1L, TENANT_A)));
            assertThatCode(() -> guard.requireDeviceInTenant(1L)).doesNotThrowAnyException();
        }

        @Test
        void crossTenant_is404() {
            when(deviceRepository.findById(1L)).thenReturn(Optional.of(deviceOfTenant(1L, TENANT_B)));
            assertNotFound(() -> guard.requireDeviceInTenant(1L));
        }

        @Test
        void crossTenant_and_unknown_areIndistinguishable() {
            when(deviceRepository.findById(1L)).thenReturn(Optional.of(deviceOfTenant(1L, TENANT_B)));
            when(deviceRepository.findById(99L)).thenReturn(Optional.empty());
            assertIndistinguishable(
                    () -> guard.requireDeviceInTenant(99L),
                    () -> guard.requireDeviceInTenant(1L));
        }

        @Test
        void deviceWithoutTenant_is404() {
            when(deviceRepository.findById(1L)).thenReturn(Optional.of(deviceOfTenant(1L, null)));
            assertNotFound(() -> guard.requireDeviceInTenant(1L));
        }

        @Test
        void unknownId_is404() {
            when(deviceRepository.findById(99L)).thenReturn(Optional.empty());
            assertNotFound(() -> guard.requireDeviceInTenant(99L));
        }

        @Test
        void emptyTenantContext_skipsValidation() {
            TenantContext.clear(); // platform admin direct login
            lenient().when(deviceRepository.findById(1L))
                    .thenReturn(Optional.of(deviceOfTenant(1L, TENANT_B)));
            assertThatCode(() -> guard.requireDeviceInTenant(1L)).doesNotThrowAnyException();
            verifyNoInteractions(deviceRepository);
        }
    }

    @Nested
    class InstallationInFarm {

        @Test
        void livestockInSameFarm_passes() {
            when(installationRepository.findById(5L))
                    .thenReturn(Optional.of(installationOf(5L, 1L, 7L)));
            when(ranchQueryPort.findLivestockById(7L))
                    .thenReturn(Optional.of(livestockOfFarm(7L, FARM_A)));
            assertThatCode(() -> guard.requireInstallationInFarm(5L, FARM_A)).doesNotThrowAnyException();
        }

        @Test
        void livestockInOtherFarm_is404() {
            when(installationRepository.findById(5L))
                    .thenReturn(Optional.of(installationOf(5L, 1L, 7L)));
            when(ranchQueryPort.findLivestockById(7L))
                    .thenReturn(Optional.of(livestockOfFarm(7L, FARM_B)));
            assertNotFound(() -> guard.requireInstallationInFarm(5L, FARM_A));
        }

        @Test
        void foreignFarm_and_unknown_areIndistinguishable() {
            when(installationRepository.findById(5L))
                    .thenReturn(Optional.of(installationOf(5L, 1L, 7L)));
            when(installationRepository.findById(99L)).thenReturn(Optional.empty());
            assertIndistinguishable(
                    () -> guard.requireInstallationInFarm(99L, FARM_A),
                    () -> guard.requireInstallationInFarm(5L, FARM_A));
        }

        @Test
        void danglingLivestock_and_unknown_areIndistinguishable() {
            when(installationRepository.findById(5L))
                    .thenReturn(Optional.of(installationOf(5L, 1L, 7L)));
            when(ranchQueryPort.findLivestockById(7L)).thenReturn(Optional.empty());
            when(installationRepository.findById(99L)).thenReturn(Optional.empty());
            assertIndistinguishable(
                    () -> guard.requireInstallationInFarm(99L, FARM_A),
                    () -> guard.requireInstallationInFarm(5L, FARM_A));
        }

        @Test
        void danglingLivestockReference_is404() {
            when(installationRepository.findById(5L))
                    .thenReturn(Optional.of(installationOf(5L, 1L, 7L)));
            when(ranchQueryPort.findLivestockById(7L)).thenReturn(Optional.empty());
            assertNotFound(() -> guard.requireInstallationInFarm(5L, FARM_A));
        }

        @Test
        void unknownId_is404() {
            when(installationRepository.findById(99L)).thenReturn(Optional.empty());
            assertNotFound(() -> guard.requireInstallationInFarm(99L, FARM_A));
        }

        @Test
        void emptyTenantContext_skipsValidation() {
            TenantContext.clear(); // platform admin direct login
            lenient().when(installationRepository.findById(5L))
                    .thenReturn(Optional.of(installationOf(5L, 1L, 7L)));
            lenient().when(ranchQueryPort.findLivestockById(7L))
                    .thenReturn(Optional.of(livestockOfFarm(7L, FARM_B)));
            assertThatCode(() -> guard.requireInstallationInFarm(5L, FARM_A)).doesNotThrowAnyException();
            verifyNoInteractions(installationRepository, ranchQueryPort);
        }
    }

    @Nested
    class LicenseInTenant {

        @Test
        void sameTenant_passes() {
            when(deviceLicenseRepository.findById(9L))
                    .thenReturn(Optional.of(licenseOfTenant(9L, TENANT_A)));
            assertThatCode(() -> guard.requireLicenseInTenant(9L)).doesNotThrowAnyException();
        }

        @Test
        void crossTenant_is404() {
            when(deviceLicenseRepository.findById(9L))
                    .thenReturn(Optional.of(licenseOfTenant(9L, TENANT_B)));
            assertNotFound(() -> guard.requireLicenseInTenant(9L));
        }

        @Test
        void crossTenant_and_unknown_areIndistinguishable() {
            when(deviceLicenseRepository.findById(9L))
                    .thenReturn(Optional.of(licenseOfTenant(9L, TENANT_B)));
            when(deviceLicenseRepository.findById(99L)).thenReturn(Optional.empty());
            assertIndistinguishable(
                    () -> guard.requireLicenseInTenant(99L),
                    () -> guard.requireLicenseInTenant(9L));
        }

        @Test
        void licenseWithoutTenant_is404() {
            when(deviceLicenseRepository.findById(9L))
                    .thenReturn(Optional.of(licenseOfTenant(9L, null)));
            assertNotFound(() -> guard.requireLicenseInTenant(9L));
        }

        @Test
        void unknownId_is404() {
            when(deviceLicenseRepository.findById(99L)).thenReturn(Optional.empty());
            assertNotFound(() -> guard.requireLicenseInTenant(99L));
        }

        @Test
        void emptyTenantContext_skipsValidation() {
            TenantContext.clear(); // platform admin direct login
            lenient().when(deviceLicenseRepository.findById(9L))
                    .thenReturn(Optional.of(licenseOfTenant(9L, TENANT_B)));
            assertThatCode(() -> guard.requireLicenseInTenant(9L)).doesNotThrowAnyException();
            verifyNoInteractions(deviceLicenseRepository);
        }
    }
}
