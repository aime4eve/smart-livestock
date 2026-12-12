package com.smartlivestock.iot.interfaces;

import com.smartlivestock.iot.application.InstallationApplicationService;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.iot.domain.port.dto.LivestockInfo;
import com.smartlivestock.iot.domain.repository.DeviceLicenseRepository;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.iot.interfaces.support.AppResourceOwnershipGuard;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.interfaces.support.AppOwnershipGuard;
import com.smartlivestock.shared.common.GlobalExceptionHandler;
import com.smartlivestock.shared.common.MessageResolver;
import com.smartlivestock.shared.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Locale;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GitLab #60 batch: installation endpoints. POST /installations must reject
 * a foreign-tenant device AND a foreign-farm livestock before the service
 * runs (either one alone fails with 404); GET /{installationId} and
 * /uninstall must prove the binding belongs to the path farm (resolved
 * through the installed livestock). The GET list endpoint is out of scope
 * this batch (read-path batch 2). Real guards wired to mocked repositories;
 * standalone MockMvc does not evaluate {@code @PreAuthorize} (same
 * limitation as {@code EstrusFeedbackControllerTest}).
 */
@ExtendWith(MockitoExtension.class)
class InstallationControllerTest {

    private static final long FARM_ID = 10L;
    private static final long OTHER_FARM_ID = 20L;
    private static final long TENANT_ID = 42L;
    private static final long OTHER_TENANT_ID = 43L;
    private static final long DEVICE_ID = 51L;
    private static final long LIVESTOCK_ID = 7L;
    private static final long INSTALLATION_ID = 5L;
    private static final String BASE = "/api/v1/farms/" + FARM_ID + "/installations";
    private static final Long USER_ID = 9L;

    @Mock
    private InstallationApplicationService installationApplicationService;

    @Mock
    private RanchQueryPort ranchQueryPort;

    @Mock
    private DeviceRepository deviceRepository;

    @Mock
    private InstallationRepository installationRepository;

    @Mock
    private DeviceLicenseRepository deviceLicenseRepository;

    @Mock
    private LivestockRepository livestockRepository;

    @Mock
    private FenceRepository fenceRepository;

    @Mock
    private AlertRepository alertRepository;
    @Mock
    private SiteRepository siteRepository;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH); // stable message assertions
        AppResourceOwnershipGuard iotGuard = new AppResourceOwnershipGuard(
                deviceRepository, installationRepository, deviceLicenseRepository, ranchQueryPort);
        AppOwnershipGuard ranchGuard = new AppOwnershipGuard(livestockRepository, fenceRepository, alertRepository, siteRepository);
        GlobalExceptionHandler advice = new GlobalExceptionHandler(
                new MessageResolver(testMessageSource()));
        mvc = MockMvcBuilders.standaloneSetup(new InstallationController(
                        installationApplicationService, ranchQueryPort, iotGuard, ranchGuard))
                .setControllerAdvice(advice)
                .build();
        TenantContext.setCurrentTenant(TENANT_ID);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
        LocaleContextHolder.setLocale(null);
    }

    private void loginAs() {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(USER_ID, "n/a", "ROLE_OWNER"));
    }

    private void givenDevice(Long id, Long tenantId) {
        Device device = new Device();
        device.setId(id);
        device.setTenantId(tenantId);
        when(deviceRepository.findById(id)).thenReturn(Optional.of(device));
    }

    /** Livestock stub for the ranch-side guard (AppOwnershipGuard looks the row up itself). */
    private void givenLivestockRow(Long id, Long farmId) {
        com.smartlivestock.ranch.domain.model.Livestock livestock =
                new com.smartlivestock.ranch.domain.model.Livestock();
        livestock.setId(id);
        livestock.setFarmId(farmId);
        when(livestockRepository.findById(id)).thenReturn(Optional.of(livestock));
    }

    /** Livestock stub for the iot-side guard (resolves the row via RanchQueryPort). */
    private void givenLivestockViaPort(Long id, Long farmId) {
        when(ranchQueryPort.findLivestockById(id))
                .thenReturn(Optional.of(new LivestockInfo(id, farmId, "LB-001", "F", null, null)));
    }

    private void givenInstallation(Long id, Long livestockId) {
        Installation installation = new Installation(DEVICE_ID, livestockId, null);
        installation.setId(id);
        when(installationRepository.findById(id)).thenReturn(Optional.of(installation));
    }

    private static ReloadableResourceBundleMessageSource testMessageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);
        return source;
    }

    // ── POST /installations: device ∈ tenant AND livestock ∈ farm ──

    @Nested
    class InstallOwnershipGuard {

        @Test
        void foreignTenantDeviceYieldsNotFound() throws Exception {
            loginAs();
            givenDevice(DEVICE_ID, OTHER_TENANT_ID);
            // No livestock stub — the device check fails first, the livestock
            // lookup is never reached.

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"deviceId\":" + DEVICE_ID
                                    + ",\"livestockId\":" + LIVESTOCK_ID + "}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(installationApplicationService);
        }

        @Test
        void ownTenantDeviceWithForeignFarmLivestockYieldsNotFound() throws Exception {
            loginAs();
            givenDevice(DEVICE_ID, TENANT_ID);
            givenLivestockRow(LIVESTOCK_ID, OTHER_FARM_ID);

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"deviceId\":" + DEVICE_ID
                                    + ",\"livestockId\":" + LIVESTOCK_ID + "}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(installationApplicationService);
        }

        @Test
        void unknownDeviceYieldsNotFound() throws Exception {
            loginAs();
            when(deviceRepository.findById(999L)).thenReturn(Optional.empty());

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"deviceId\":999,\"livestockId\":" + LIVESTOCK_ID + "}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(installationApplicationService);
        }

        /** Missing ids answer 400 before the guards (bad request, not a 500). */
        @Test
        void missingDeviceIdIsRejectedAs400() throws Exception {
            loginAs();

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"livestockId\":" + LIVESTOCK_ID + "}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

            verifyNoInteractions(installationApplicationService, deviceRepository, ranchQueryPort);
        }

        @Test
        void missingLivestockIdIsRejectedAs400() throws Exception {
            loginAs();

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"deviceId\":" + DEVICE_ID + "}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

            verifyNoInteractions(installationApplicationService, deviceRepository, ranchQueryPort);
        }

        /** Own-tenant device + same-farm livestock reaches the service. */
        @Test
        void ownTenantDeviceWithSameFarmLivestockPasses() throws Exception {
            loginAs();
            givenDevice(DEVICE_ID, TENANT_ID);
            givenLivestockRow(LIVESTOCK_ID, FARM_ID);
            when(installationApplicationService.install(any())).thenReturn(null);

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"deviceId\":" + DEVICE_ID
                                    + ",\"livestockId\":" + LIVESTOCK_ID + "}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(installationApplicationService).install(any());
        }

        /** Empty tenant context (platform admin direct login) skips both guards. */
        @Test
        void emptyTenantContextSkipsInstallGuards() throws Exception {
            loginAs();
            TenantContext.clear(); // platform admin direct login
            Device device = new Device();
            device.setId(DEVICE_ID);
            device.setTenantId(OTHER_TENANT_ID);
            lenient().when(deviceRepository.findById(DEVICE_ID)).thenReturn(Optional.of(device));
            lenient().when(ranchQueryPort.findLivestockById(LIVESTOCK_ID))
                    .thenReturn(Optional.of(new LivestockInfo(LIVESTOCK_ID, OTHER_FARM_ID, "LB", "F", null, null)));
            when(installationApplicationService.install(any())).thenReturn(null);

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"deviceId\":" + DEVICE_ID
                                    + ",\"livestockId\":" + LIVESTOCK_ID + "}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(installationApplicationService).install(any());
            verifyNoInteractions(deviceRepository, ranchQueryPort);
        }
    }

    // ── GET /{id} and /uninstall: binding ∈ path farm ─────────────

    @Nested
    class InstallationFarmOwnershipGuard {

        @Test
        void crossFarmInstallationDetailYieldsNotFound() throws Exception {
            loginAs();
            givenInstallation(INSTALLATION_ID, LIVESTOCK_ID);
            givenLivestockViaPort(LIVESTOCK_ID, OTHER_FARM_ID);

            mvc.perform(get(BASE + "/" + INSTALLATION_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(installationApplicationService);
        }

        @Test
        void unknownInstallationDetailYieldsNotFound() throws Exception {
            loginAs();
            when(installationRepository.findById(999L)).thenReturn(Optional.empty());

            mvc.perform(get(BASE + "/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(installationApplicationService);
        }

        @Test
        void crossFarmUninstallYieldsNotFound() throws Exception {
            loginAs();
            givenInstallation(INSTALLATION_ID, LIVESTOCK_ID);
            givenLivestockViaPort(LIVESTOCK_ID, OTHER_FARM_ID);

            mvc.perform(put(BASE + "/" + INSTALLATION_ID + "/uninstall"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(installationApplicationService);
        }

        /** Same-farm binding passes the guard and reaches the service. */
        @Test
        void sameFarmInstallationDetailPasses() throws Exception {
            loginAs();
            givenInstallation(INSTALLATION_ID, LIVESTOCK_ID);
            givenLivestockViaPort(LIVESTOCK_ID, FARM_ID);
            when(installationApplicationService.findById(INSTALLATION_ID))
                    .thenReturn(Optional.empty()); // service-level 404 passthrough branch

            mvc.perform(get(BASE + "/" + INSTALLATION_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verify(installationApplicationService).findById(INSTALLATION_ID);
        }

        /** Empty tenant context (platform admin direct login) skips the guard. */
        @Test
        void emptyTenantContextSkipsInstallationGuard() throws Exception {
            loginAs();
            TenantContext.clear(); // platform admin direct login
            Installation installation = new Installation(DEVICE_ID, LIVESTOCK_ID, null);
            installation.setId(INSTALLATION_ID);
            lenient().when(installationRepository.findById(INSTALLATION_ID))
                    .thenReturn(Optional.of(installation));
            lenient().when(ranchQueryPort.findLivestockById(LIVESTOCK_ID))
                    .thenReturn(Optional.of(new LivestockInfo(LIVESTOCK_ID, OTHER_FARM_ID, "LB", "F", null, null)));
            when(installationApplicationService.findById(INSTALLATION_ID))
                    .thenReturn(Optional.empty()); // service-level 404 passthrough branch

            mvc.perform(get(BASE + "/" + INSTALLATION_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verify(installationApplicationService).findById(INSTALLATION_ID);
            verifyNoInteractions(installationRepository, ranchQueryPort);
        }
    }
}
