package com.smartlivestock.iot.interfaces;

import com.smartlivestock.iot.application.DeviceLicenseApplicationService;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceLicense;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GitLab #60 batch: device license detail and revocation carry no path farm,
 * so ownership is tenant-scoped — the addressed license must belong to the
 * current tenant (404 otherwise, existence not revealed). POST (activation)
 * binds the tenant from the context and is out of scope. Real guard wired
 * to mocked repositories; standalone MockMvc (same limitation as
 * {@code EstrusFeedbackControllerTest}) does not evaluate role guards.
 */
@ExtendWith(MockitoExtension.class)
class DeviceLicenseControllerTest {

    private static final long TENANT_ID = 42L;
    private static final long OTHER_TENANT_ID = 43L;
    private static final long LICENSE_ID = 9L;
    private static final String BASE = "/api/v1/device-licenses";
    private static final Long USER_ID = 9L;

    @Mock
    private DeviceLicenseApplicationService deviceLicenseApplicationService;

    @Mock
    private DeviceLicenseRepository deviceLicenseRepository;

    @Mock
    private DeviceRepository deviceRepository;

    @Mock
    private InstallationRepository installationRepository;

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
        mvc = MockMvcBuilders.standaloneSetup(
                        new DeviceLicenseController(deviceLicenseApplicationService, guard))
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

    private void givenLicenseInTenant(Long id, Long tenantId) {
        DeviceLicense license = new DeviceLicense();
        license.setId(id);
        license.setTenantId(tenantId);
        when(deviceLicenseRepository.findById(id)).thenReturn(Optional.of(license));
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

    @Nested
    class LicenseTenantOwnershipGuard {

        @Test
        void crossTenantLicenseDetailYieldsNotFound() throws Exception {
            loginAs();
            givenLicenseInTenant(LICENSE_ID, OTHER_TENANT_ID);

            mvc.perform(get(BASE + "/" + LICENSE_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(deviceLicenseApplicationService);
        }

        @Test
        void crossTenantLicenseRevokeYieldsNotFound() throws Exception {
            loginAs();
            givenLicenseInTenant(LICENSE_ID, OTHER_TENANT_ID);

            mvc.perform(put(BASE + "/" + LICENSE_ID + "/revoke"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(deviceLicenseApplicationService);
        }

        @Test
        void unknownLicenseDetailYieldsNotFound() throws Exception {
            loginAs();
            when(deviceLicenseRepository.findById(999L)).thenReturn(Optional.empty());

            mvc.perform(get(BASE + "/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(deviceLicenseApplicationService);
        }

        /** Same-tenant license passes the guard and reaches the service. */
        @Test
        void sameTenantLicenseRevokePasses() throws Exception {
            loginAs();
            givenLicenseInTenant(LICENSE_ID, TENANT_ID);
            when(deviceLicenseApplicationService.revoke(LICENSE_ID)).thenReturn(null);

            mvc.perform(put(BASE + "/" + LICENSE_ID + "/revoke"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(deviceLicenseApplicationService).revoke(LICENSE_ID);
        }

        /** Empty tenant context (platform admin direct login) skips the guard. */
        @Test
        void emptyTenantContextSkipsLicenseGuard() throws Exception {
            loginAs();
            TenantContext.clear(); // platform admin direct login
            DeviceLicense license = new DeviceLicense();
            license.setId(LICENSE_ID);
            license.setTenantId(OTHER_TENANT_ID);
            lenient().when(deviceLicenseRepository.findById(LICENSE_ID))
                    .thenReturn(Optional.of(license));
            when(deviceLicenseApplicationService.findById(LICENSE_ID)).thenReturn(null);

            mvc.perform(get(BASE + "/" + LICENSE_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(deviceLicenseApplicationService).findById(LICENSE_ID);
            verifyNoInteractions(deviceLicenseRepository);
        }
    }

    // ── POST /device-licenses (activation): device ∈ tenant (GitLab #60) ──

    @Nested
    class ActivationOwnershipGuard {

        private static final long ACT_DEVICE_ID = 51L;

        @Test
        void crossTenantActivationYieldsNotFound() throws Exception {
            loginAs();
            givenDeviceInTenant(ACT_DEVICE_ID, OTHER_TENANT_ID);

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"deviceId\":" + ACT_DEVICE_ID + "}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(deviceLicenseApplicationService);
        }

        @Test
        void unknownDeviceActivationYieldsNotFound() throws Exception {
            loginAs();
            when(deviceRepository.findById(999L)).thenReturn(Optional.empty());

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"deviceId\":999}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(deviceLicenseApplicationService);
        }

        /** Missing deviceId keeps the existing 400 validation behaviour. */
        @Test
        void missingDeviceIdIsRejectedAs400() throws Exception {
            loginAs();

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

            verifyNoInteractions(deviceLicenseApplicationService, deviceRepository);
        }

        /** Same-tenant device passes the guard and reaches the service. */
        @Test
        void sameTenantActivationPasses() throws Exception {
            loginAs();
            givenDeviceInTenant(ACT_DEVICE_ID, TENANT_ID);
            when(deviceLicenseApplicationService.activateLicense(
                    org.mockito.ArgumentMatchers.any(
                            com.smartlivestock.iot.application.command.ActivateLicenseCommand.class)))
                    .thenReturn(null);

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"deviceId\":" + ACT_DEVICE_ID + "}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(deviceLicenseApplicationService).activateLicense(
                    org.mockito.ArgumentMatchers.any(
                            com.smartlivestock.iot.application.command.ActivateLicenseCommand.class));
        }

        /** Empty tenant context (platform admin direct login) skips the guard. */
        @Test
        void emptyTenantContextSkipsActivationGuard() throws Exception {
            loginAs();
            TenantContext.clear(); // platform admin direct login
            Device device = new Device();
            device.setId(ACT_DEVICE_ID);
            device.setTenantId(OTHER_TENANT_ID);
            lenient().when(deviceRepository.findById(ACT_DEVICE_ID))
                    .thenReturn(Optional.of(device));
            when(deviceLicenseApplicationService.activateLicense(
                    org.mockito.ArgumentMatchers.any(
                            com.smartlivestock.iot.application.command.ActivateLicenseCommand.class)))
                    .thenReturn(null);

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"deviceId\":" + ACT_DEVICE_ID + "}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("OK"));

            verify(deviceLicenseApplicationService).activateLicense(
                    org.mockito.ArgumentMatchers.any(
                            com.smartlivestock.iot.application.command.ActivateLicenseCommand.class));
            verifyNoInteractions(deviceRepository);
        }
    }
}
