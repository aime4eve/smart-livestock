package com.smartlivestock.iot.interfaces.admin;

import com.smartlivestock.identity.domain.model.AuditLog;
import com.smartlivestock.identity.domain.repository.AuditLogRepository;
import com.smartlivestock.iot.application.InstallationApplicationService;
import com.smartlivestock.iot.application.command.InstallDeviceCommand;
import com.smartlivestock.iot.application.dto.InstallationDto;
import com.smartlivestock.iot.interfaces.support.AppResourceOwnershipGuard;
import com.smartlivestock.ranch.interfaces.support.AppOwnershipGuard;
import com.smartlivestock.shared.common.GlobalExceptionHandler;
import com.smartlivestock.shared.common.MessageResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * OQ8 force-bind channel (lifecycle plan 2026-12-19 Task 6, review ISS-01
 * + P2-4 + S7): PLATFORM_ADMIN-only (B2B_ADMIN 403 via the in-body guard —
 * standalone MockMvc does not evaluate @PreAuthorize), mandatory operator
 * AND reason audit fields (missing either = 400), the install call must
 * carry {@code skipCalibrationGate=true} (and nothing else changes), and
 * every successful force writes the audit log.
 */
@ExtendWith(MockitoExtension.class)
class InstallationAdminControllerTest {

    private static final String FORCE_URL = "/api/v1/admin/farms/1/installations/force";

    @Mock
    private InstallationApplicationService installationApplicationService;
    @Mock
    private AppResourceOwnershipGuard appResourceOwnershipGuard;
    @Mock
    private AppOwnershipGuard appOwnershipGuard;
    @Mock
    private AuditLogRepository auditLogRepository;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH); // stable message assertions

        var source = new org.springframework.context.support.ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);

        mvc = MockMvcBuilders.standaloneSetup(new InstallationAdminController(
                        installationApplicationService, appResourceOwnershipGuard,
                        appOwnershipGuard, auditLogRepository))
                .setControllerAdvice(new GlobalExceptionHandler(new MessageResolver(source)))
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        LocaleContextHolder.setLocale(null);
    }

    private void loginAs(String... roles) {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(2L, "n/a", roles));
    }

    private static InstallationDto installationDto() {
        return new InstallationDto(55L, 9L, 3L, 2L, null, null, true);
    }

    @Test
    void b2bAdminGets403() throws Exception {
        loginAs("ROLE_B2B_ADMIN");
        mvc.perform(post(FORCE_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceId\":9,\"livestockId\":3,"
                                + "\"operator\":\"ops\",\"reason\":\"r\"}"))
                .andExpect(status().isForbidden());
        verify(installationApplicationService, never()).install(any(InstallDeviceCommand.class), anyBoolean());
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    void platformAdminForceInstallsWithGateSkipAndAudits() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        when(installationApplicationService.install(
                eq(new InstallDeviceCommand(9L, 3L, 2L)), eq(true)))
                .thenReturn(installationDto());

        mvc.perform(post(FORCE_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceId\":9,\"livestockId\":3,"
                                + "\"operator\":\"ops@platform\",\"reason\":\"swap hardware\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(55));

        // The ONLY difference from W1: skipCalibrationGate=true.
        verify(installationApplicationService).install(
                eq(new InstallDeviceCommand(9L, 3L, 2L)), eq(true));

        ArgumentCaptor<AuditLog> audit = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(audit.capture());
        AuditLog saved = audit.getValue();
        assertThat(saved.getEventType()).isEqualTo("INSTALLATION_FORCED");
        assertThat(saved.getOperatorRole()).isEqualTo("PLATFORM_ADMIN");
        assertThat(saved.getUserId()).isEqualTo(2L);
        Map<String, Object> details = saved.getDetails();
        assertThat(details.get("operator")).isEqualTo("ops@platform");
        assertThat(details.get("reason")).isEqualTo("swap hardware");
        assertThat(details.get("deviceId")).isEqualTo(9L);
        assertThat(details.get("livestockId")).isEqualTo(3L);
        assertThat(details.get("farmId")).isEqualTo(1L);
    }

    @Test
    void ownershipGuardsStillRun() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        when(installationApplicationService.install(
                eq(new InstallDeviceCommand(9L, 3L, 2L)), eq(true))).thenReturn(installationDto());

        mvc.perform(post(FORCE_URL).contentType(MediaType.APPLICATION_JSON)
                .content("{\"deviceId\":9,\"livestockId\":3,"
                        + "\"operator\":\"ops\",\"reason\":\"r\"}"))
                .andExpect(status().isCreated());

        verify(appResourceOwnershipGuard).requireDeviceInTenant(9L);
        verify(appOwnershipGuard).requireLivestockInFarm(3L, 1L);
    }

    @Test
    void missingOperatorIs400() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        mvc.perform(post(FORCE_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceId\":9,\"livestockId\":3,\"reason\":\"r\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Audit operator is required"));
        verify(installationApplicationService, never()).install(any(InstallDeviceCommand.class), anyBoolean());
    }

    @Test
    void missingReasonIs400() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        mvc.perform(post(FORCE_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceId\":9,\"livestockId\":3,\"operator\":\"ops\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Audit reason is required"));
        verify(installationApplicationService, never()).install(any(InstallDeviceCommand.class), anyBoolean());
    }

    @Test
    void missingLivestockIdIs400() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        mvc.perform(post(FORCE_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceId\":9,\"operator\":\"ops\",\"reason\":\"r\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("livestockId 不能为空"));
    }

    @Test
    void missingDeviceIdIs400() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        mvc.perform(post(FORCE_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"livestockId\":3,\"operator\":\"ops\",\"reason\":\"r\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("deviceId 不能为空"));
    }

    @Test
    void nullOperatorBodyReachesServiceOnlyWithAllFields() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        // Guard: both audit fields present but blank strings also 400 (S7).
        mvc.perform(post(FORCE_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceId\":9,\"livestockId\":3,"
                                + "\"operator\":\" \",\"reason\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Audit operator is required"));
        verify(installationApplicationService, never()).install(
                any(InstallDeviceCommand.class), anyBoolean());
    }
}
