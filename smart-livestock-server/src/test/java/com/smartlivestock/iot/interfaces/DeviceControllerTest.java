package com.smartlivestock.iot.interfaces;

import com.smartlivestock.iot.application.DeviceApplicationService;
import com.smartlivestock.iot.application.DeviceHealthScoreService;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.iot.domain.repository.DeviceLicenseRepository;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.iot.interfaces.support.AppResourceOwnershipGuard;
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

import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GitLab #60 batch: app device endpoints are tenant-scoped (devices carry no
 * farm id) — every detail/mutation endpoint must prove the addressed device
 * belongs to the current tenant before the service runs; cross-tenant and
 * unknown ids answer 404 without revealing existence. Registration (POST
 * /devices) is out of scope here: it binds the tenant from the context and
 * already carries a global EUI ownership guard in the service.
 *
 * <p>Assembly note: standalone MockMvc (same limitation as
 * {@code EstrusFeedbackControllerTest}) does not evaluate {@code @PreAuthorize}
 * role guards; the real {@link AppResourceOwnershipGuard} is wired to mocked
 * repositories so assertions exercise the production check.</p>
 */
@ExtendWith(MockitoExtension.class)
class DeviceControllerTest {

    private static final long FARM_ID = 10L;
    private static final long TENANT_ID = 42L;
    private static final long OTHER_TENANT_ID = 43L;
    private static final long DEVICE_ID = 51L;
    private static final String BASE = "/api/v1/farms/" + FARM_ID + "/devices";
    private static final Long USER_ID = 9L;

    @Mock
    private DeviceApplicationService deviceApplicationService;

    @Mock
    private DeviceHealthScoreService deviceHealthScoreService;

    @Mock
    private DeviceRepository deviceRepository;

    @Mock
    private InstallationRepository installationRepository;

    @Mock
    private DeviceLicenseRepository deviceLicenseRepository;

    @Mock
    private RanchQueryPort ranchQueryPort;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH); // stable message assertions
        AppResourceOwnershipGuard guard = new AppResourceOwnershipGuard(
                deviceRepository, installationRepository, deviceLicenseRepository, ranchQueryPort);
        GlobalExceptionHandler advice = new GlobalExceptionHandler(
                new MessageResolver(testMessageSource()));
        mvc = MockMvcBuilders.standaloneSetup(new DeviceController(
                        deviceApplicationService, deviceHealthScoreService, guard))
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

    private void givenDeviceInTenant(Long id, Long tenantId) {
        Device device = new Device();
        device.setId(id);
        device.setTenantId(tenantId);
        when(deviceRepository.findById(id)).thenReturn(Optional.of(device));
    }

    private static ReloadableResourceBundleMessageSource testMessageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);
        return source;
    }

    // ── Tenant ownership guard (GitLab #60) ───────────────────────

    @Nested
    class DeviceTenantOwnershipGuard {

        @Test
        void crossTenantDeviceDetailYieldsNotFound() throws Exception {
            loginAs();
            givenDeviceInTenant(DEVICE_ID, OTHER_TENANT_ID);

            mvc.perform(get(BASE + "/" + DEVICE_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(deviceApplicationService, deviceHealthScoreService);
        }

        @Test
        void unknownDeviceDetailYieldsNotFound() throws Exception {
            loginAs();
            when(deviceRepository.findById(999L)).thenReturn(Optional.empty());

            mvc.perform(get(BASE + "/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(deviceApplicationService, deviceHealthScoreService);
        }

        @Test
        void crossTenantDeviceUpdateYieldsNotFound() throws Exception {
            loginAs();
            givenDeviceInTenant(DEVICE_ID, OTHER_TENANT_ID);

            mvc.perform(put(BASE + "/" + DEVICE_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"deviceCode\":\"D-001\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(deviceApplicationService);
        }

        @Test
        void crossTenantDeviceActivateYieldsNotFound() throws Exception {
            loginAs();
            givenDeviceInTenant(DEVICE_ID, OTHER_TENANT_ID);

            mvc.perform(put(BASE + "/" + DEVICE_ID + "/activate"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(deviceApplicationService);
        }

        @Test
        void crossTenantDeviceHealthYieldsNotFound() throws Exception {
            loginAs();
            givenDeviceInTenant(DEVICE_ID, OTHER_TENANT_ID);

            mvc.perform(get(BASE + "/" + DEVICE_ID + "/health"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(deviceApplicationService, deviceHealthScoreService);
        }

        @Test
        void crossTenantRegisterPlatformYieldsNotFound() throws Exception {
            loginAs();
            givenDeviceInTenant(DEVICE_ID, OTHER_TENANT_ID);

            mvc.perform(post(BASE + "/" + DEVICE_ID + "/register-platform"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(deviceApplicationService);
        }

        @Test
        void crossTenantDecommissionYieldsNotFound() throws Exception {
            loginAs();
            givenDeviceInTenant(DEVICE_ID, OTHER_TENANT_ID);

            mvc.perform(put(BASE + "/" + DEVICE_ID + "/decommission"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(deviceApplicationService);
        }

        @Test
        void crossTenantDeviceDeleteYieldsNotFound() throws Exception {
            loginAs();
            givenDeviceInTenant(DEVICE_ID, OTHER_TENANT_ID);

            mvc.perform(delete(BASE + "/" + DEVICE_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(deviceApplicationService);
        }

        /** Same-tenant id passes the guard and reaches the service. */
        @Test
        void sameTenantDeviceDetailPasses() throws Exception {
            loginAs();
            givenDeviceInTenant(DEVICE_ID, TENANT_ID);
            when(deviceApplicationService.getDevice(DEVICE_ID)).thenReturn(null);

            mvc.perform(get(BASE + "/" + DEVICE_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(deviceApplicationService).getDevice(DEVICE_ID);
        }

        /** Empty tenant context (platform admin direct login) skips the guard. */
        @Test
        void emptyTenantContextSkipsDeviceGuard() throws Exception {
            loginAs();
            TenantContext.clear(); // platform admin direct login
            Device device = new Device();
            device.setId(DEVICE_ID);
            device.setTenantId(OTHER_TENANT_ID);
            lenient().when(deviceRepository.findById(DEVICE_ID))
                    .thenReturn(Optional.of(device));
            when(deviceApplicationService.getDevice(DEVICE_ID)).thenReturn(null);

            mvc.perform(get(BASE + "/" + DEVICE_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(deviceApplicationService).getDevice(DEVICE_ID);
            verifyNoInteractions(deviceRepository);
        }
    }

    // ── Issue #67 / M3: unknown deviceType must 400, not fall back ──

    @Nested
    class DeviceTypeValidation {

        @Test
        void unknownDeviceTypeYieldsValidationError() throws Exception {
            loginAs();

            mvc.perform(post(BASE)
                            .contentType("application/json")
                            .content("{\"deviceCode\":\"DEV-X\",\"serialNo\":\"SN-X\","
                                    + "\"deviceType\":\"totally_bogus\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

            verifyNoInteractions(deviceApplicationService);
        }

        @Test
        void snakeCaseDeviceTypeStillAccepted() throws Exception {
            loginAs();
            when(deviceApplicationService.registerDevice(org.mockito.ArgumentMatchers.any()))
                    .thenReturn(null);

            mvc.perform(post(BASE)
                            .contentType("application/json")
                            .content("{\"deviceCode\":\"DEV-X\",\"serialNo\":\"SN-X\","
                                    + "\"deviceType\":\"device_tracker\"}"))
                    .andExpect(status().isCreated());

            verify(deviceApplicationService).registerDevice(org.mockito.ArgumentMatchers.any());
        }
    }
}
