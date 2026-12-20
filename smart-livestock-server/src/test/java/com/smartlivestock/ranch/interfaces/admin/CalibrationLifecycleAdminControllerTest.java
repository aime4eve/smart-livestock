package com.smartlivestock.ranch.interfaces.admin;

import com.smartlivestock.ranch.application.quality.CalibrationLifecycleAdminService;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.common.GlobalExceptionHandler;
import com.smartlivestock.shared.common.MessageResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.Locale;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lifecycle plan 2026-12-19 Task 6, review P2-4: the A5/A6 admin endpoints
 * are PLATFORM_ADMIN-only — the in-body guard re-check makes the 403
 * (including B2B_ADMIN) assertable under standalone MockMvc, where
 * {@code @PreAuthorize} is not evaluated; the class-level annotation is the
 * production-stack enforcement the coverage test scans for. The controller
 * contract is pinned here; the SERVICE-side validation rules (reason
 * whitelist, operator mandatory, S4 future rejection, P2-3 clamping) have
 * their authoritative matrix in {@code CalibrationLifecycleAdminServiceTest}
 * — this class reaches them through stubbed service exceptions so the
 * controller → advice → bilingual-message mapping stays honest.
 */
@ExtendWith(MockitoExtension.class)
class CalibrationLifecycleAdminControllerTest {

    private static final String INVALIDATION_URL =
            "/api/v1/admin/devices/7/calibration/invalidation";
    private static final String TRUST_START_URL =
            "/api/v1/admin/devices/7/calibration/trust-start";

    @Mock
    private CalibrationLifecycleAdminService adminService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH); // stable message assertions

        var source = new org.springframework.context.support.ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);

        mvc = MockMvcBuilders.standaloneSetup(new CalibrationLifecycleAdminController(adminService))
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

    // ── role guard (P2-4: NOT B2B_ADMIN) ─────────────────────────────────

    @Test
    void b2bAdminGets403OnInvalidation() throws Exception {
        loginAs("ROLE_B2B_ADMIN");
        mvc.perform(post(INVALIDATION_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"MANUAL\",\"operator\":\"ops\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("权限不足"));
        verify(adminService, never()).invalidate(anyLong(), any(), any(), any());
    }

    @Test
    void b2bAdminGets403OnTrustStart() throws Exception {
        loginAs("ROLE_B2B_ADMIN");
        mvc.perform(put(TRUST_START_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"since\":\"2026-12-19T00:00:00Z\",\"operator\":\"ops\"}"))
                .andExpect(status().isForbidden());
        verify(adminService, never()).setTrustStart(anyLong(), any(), any(), any());
    }

    @Test
    void unauthenticatedGets403OnBothEndpoints() throws Exception {
        mvc.perform(post(INVALIDATION_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"MANUAL\",\"operator\":\"ops\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put(TRUST_START_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operator\":\"ops\"}"))
                .andExpect(status().isForbidden());
    }

    // ── A5 contract ──────────────────────────────────────────────────────

    @Test
    void platformAdminInvalidationReturns200WithCountAndTrustStart() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        when(adminService.invalidate(eq(7L), eq("FIRMWARE_UPGRADE"), eq("ops@platform"), eq(2L)))
                .thenReturn(new CalibrationLifecycleAdminService.InvalidationResult(
                        7L, 3, Instant.parse("2026-12-20T02:00:00Z")));

        mvc.perform(post(INVALIDATION_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"FIRMWARE_UPGRADE\",\"operator\":\"ops@platform\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deviceId").value(7))
                .andExpect(jsonPath("$.data.invalidatedCount").value(3))
                .andExpect(jsonPath("$.data.effectiveSince").value("2026-12-20T02:00:00Z"));
    }

    @Test
    void invalidationReasonOutsideWhitelistMapsTo400WithBilingualMessage() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        when(adminService.invalidate(eq(7L), eq("NOT_A_REASON"), eq("ops"), eq(2L)))
                .thenThrow(new ApiException(ErrorCode.VALIDATION_ERROR,
                        "error.calibrationReasonInvalid",
                        new Object[]{"NOT_A_REASON",
                                "HARDWARE_SWAP/FIRMWARE_UPGRADE/LOCATION_PARAM_CHANGE/MANUAL"}));

        mvc.perform(post(INVALIDATION_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"NOT_A_REASON\",\"operator\":\"ops\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value(
                        "Unsupported invalidation reason: NOT_A_REASON (allowed: "
                                + "HARDWARE_SWAP/FIRMWARE_UPGRADE/LOCATION_PARAM_CHANGE/MANUAL)"));
    }

    @Test
    void invalidationReasonMessageResolvesInChinese() throws Exception {
        // zh half of the bilingual pair (en asserted above); the same
        // ResourceBundleMessageSource basename as production. Standalone
        // MockMvc resolves the message locale from the REQUEST (its default
        // is ENGLISH, overriding the test thread's LocaleContextHolder), so
        // the zh half must come through Accept-Language.
        loginAs("ROLE_PLATFORM_ADMIN");
        when(adminService.invalidate(eq(7L), eq("NOT_A_REASON"), eq("ops"), eq(2L)))
                .thenThrow(new ApiException(ErrorCode.VALIDATION_ERROR,
                        "error.calibrationReasonInvalid",
                        new Object[]{"NOT_A_REASON",
                                "HARDWARE_SWAP/FIRMWARE_UPGRADE/LOCATION_PARAM_CHANGE/MANUAL"}));

        mvc.perform(post(INVALIDATION_URL).contentType(MediaType.APPLICATION_JSON)
                        .header("Accept-Language", "zh-CN")
                        .content("{\"reason\":\"NOT_A_REASON\",\"operator\":\"ops\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "不支持的失效原因: NOT_A_REASON（可选: "
                                + "HARDWARE_SWAP/FIRMWARE_UPGRADE/LOCATION_PARAM_CHANGE/MANUAL）"));
    }

    @Test
    void invalidationMissingOperatorMapsTo400WithBilingualMessage() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        when(adminService.invalidate(eq(7L), eq("MANUAL"), isNull(), eq(2L)))
                .thenThrow(new ApiException(ErrorCode.VALIDATION_ERROR, "error.operatorRequired"));

        mvc.perform(post(INVALIDATION_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"MANUAL\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Audit operator is required"));
    }

    @Test
    void unknownDeviceMapsTo404WithBilingualMessage() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        when(adminService.invalidate(eq(7L), eq("MANUAL"), eq("ops"), eq(2L)))
                .thenThrow(new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "error.deviceNotFound", new Object[]{7L}));

        mvc.perform(post(INVALIDATION_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"MANUAL\",\"operator\":\"ops\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Device not found: 7"));
    }

    // ── A6 contract ──────────────────────────────────────────────────────

    @Test
    void platformAdminTrustStartReturns200WithEffectiveSince() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        when(adminService.setTrustStart(eq(7L),
                eq(Instant.parse("2026-12-19T08:30:00Z")), eq("ops@platform"), eq(2L)))
                .thenReturn(new CalibrationLifecycleAdminService.TrustStartResult(
                        7L, Instant.parse("2026-12-19T08:30:00Z")));

        mvc.perform(put(TRUST_START_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"since\":\"2026-12-19T08:30:00Z\",\"operator\":\"ops@platform\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deviceId").value(7))
                .andExpect(jsonPath("$.data.effectiveSince").value("2026-12-19T08:30:00Z"));
    }

    @Test
    void omittedSinceReachesServiceAsNull_p2_3Clearance() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        when(adminService.setTrustStart(eq(7L), isNull(), eq("ops@platform"), eq(2L)))
                .thenReturn(new CalibrationLifecycleAdminService.TrustStartResult(7L, null));

        mvc.perform(put(TRUST_START_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operator\":\"ops@platform\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.effectiveSince").value(
                        org.hamcrest.Matchers.nullValue()));

        verify(adminService).setTrustStart(eq(7L), isNull(), eq("ops@platform"), eq(2L));
    }

    @Test
    void malformedSinceIsRejectedInController400() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        // The timestamp parsing lives IN the controller — no service call.
        mvc.perform(put(TRUST_START_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"since\":\"19-12-2026\",\"operator\":\"ops\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Invalid trust start timestamp: 19-12-2026 "
                                + "(expected ISO-8601 UTC, e.g. 2026-12-19T00:00:00Z)"));
        verify(adminService, never()).setTrustStart(anyLong(), any(), any(), any());
    }

    @Test
    void futureSinceMapsTo400WithBilingualMessage_s4() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        String future = Instant.now().plusSeconds(86400).toString();
        when(adminService.setTrustStart(eq(7L), any(Instant.class), eq("ops"), eq(2L)))
                .thenThrow(new ApiException(ErrorCode.VALIDATION_ERROR,
                        "error.trustStartInFuture", new Object[]{future}));

        mvc.perform(put(TRUST_START_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"since\":\"" + future + "\",\"operator\":\"ops\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Trust start cannot be in the future: " + future));
    }

    @Test
    void trustStartMissingOperatorMapsTo400WithBilingualMessage() throws Exception {
        loginAs("ROLE_PLATFORM_ADMIN");
        when(adminService.setTrustStart(eq(7L),
                eq(Instant.parse("2026-12-19T00:00:00Z")), isNull(), eq(2L)))
                .thenThrow(new ApiException(ErrorCode.VALIDATION_ERROR, "error.operatorRequired"));

        mvc.perform(put(TRUST_START_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"since\":\"2026-12-19T00:00:00Z\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Audit operator is required"));
    }
}
