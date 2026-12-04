package com.smartlivestock.iot.interfaces;

import com.smartlivestock.iot.application.TelemetryIngestionService;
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

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GitLab #60 batch: POST /farms/{farmId}/telemetry must prove the body
 * deviceId belongs to the current tenant before any reading is written —
 * ingestion into a foreign device pollutes its time series and can trigger
 * its alerts. Validation order preserved: missing deviceId / readings still
 * answer 400 before the ownership check. This app endpoint is exclusive to
 * the JWT chain (open API has its own OpenTelemetryController; the permitAll
 * whitelist does not cover this path), so the tenant is always present
 * except for platform admin direct logins, which skip the guard by design.
 * Real guard wired to mocked repositories; standalone MockMvc (same
 * limitation as {@code EstrusFeedbackControllerTest}) does not evaluate
 * role guards.
 */
@ExtendWith(MockitoExtension.class)
class TelemetryControllerTest {

    private static final long FARM_ID = 10L;
    private static final long TENANT_ID = 42L;
    private static final long OTHER_TENANT_ID = 43L;
    private static final long DEVICE_ID = 51L;
    private static final String BASE = "/api/v1/farms/" + FARM_ID + "/telemetry";
    private static final Long USER_ID = 9L;

    private static final String ONE_READING_BODY =
            "{\"deviceId\":" + DEVICE_ID + ","
                    + "\"readings\":[{\"temperature\":38.6,\"motilityFrequency\":3.2,"
                    + "\"recordedAt\":\"2026-06-04T10:00:00Z\"}]}";

    @Mock
    private TelemetryIngestionService telemetryIngestionService;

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
        mvc = MockMvcBuilders.standaloneSetup(new TelemetryController(telemetryIngestionService, guard))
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

    @Nested
    class TelemetryTenantOwnershipGuard {

        @Test
        void crossTenantDeviceYieldsNotFound() throws Exception {
            loginAs();
            givenDeviceInTenant(DEVICE_ID, OTHER_TENANT_ID);

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(ONE_READING_BODY))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(telemetryIngestionService);
        }

        @Test
        void unknownDeviceYieldsNotFound() throws Exception {
            loginAs();
            when(deviceRepository.findById(999L)).thenReturn(Optional.empty());

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"deviceId\":999,\"readings\":[{\"temperature\":38.6}]}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

            verifyNoInteractions(telemetryIngestionService);
        }

        /** Same-tenant device passes the guard and the readings are ingested. */
        @Test
        void sameTenantDevicePasses() throws Exception {
            loginAs();
            givenDeviceInTenant(DEVICE_ID, TENANT_ID);

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(ONE_READING_BODY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.processed").value(1));

            // void ingest invoked once per reading — verified by no-throw +
            // processed count above (Mockito verify on void also possible).
            org.mockito.Mockito.verify(telemetryIngestionService).ingest(
                    org.mockito.ArgumentMatchers.eq(DEVICE_ID),
                    org.mockito.ArgumentMatchers.any(),
                    org.mockito.ArgumentMatchers.any());
        }

        /** Empty tenant context (platform admin direct login) skips the guard. */
        @Test
        void emptyTenantContextSkipsDeviceGuard() throws Exception {
            loginAs();
            TenantContext.clear(); // platform admin direct login
            Device device = new Device();
            device.setId(DEVICE_ID);
            device.setTenantId(OTHER_TENANT_ID);
            org.mockito.Mockito.lenient().when(deviceRepository.findById(DEVICE_ID))
                    .thenReturn(Optional.of(device));

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(ONE_READING_BODY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.processed").value(1));

            verifyNoInteractions(deviceRepository);
        }

        /** Existing validation order: missing deviceId still answers 400 first. */
        @Test
        void missingDeviceIdStillAnswers400() throws Exception {
            loginAs();

            mvc.perform(post(BASE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"readings\":[{\"temperature\":38.6}]}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

            verifyNoInteractions(telemetryIngestionService, deviceRepository);
        }
    }
}
