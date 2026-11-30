package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.dto.ActiveSessionDto;
import com.smartlivestock.ranch.application.dto.FenceValidationAlertReviewDto;
import com.smartlivestock.ranch.application.dto.FenceValidationCompareDto;
import com.smartlivestock.ranch.application.dto.FenceValidationConclusionSnapshot;
import com.smartlivestock.ranch.application.dto.FenceValidationReportDto;
import com.smartlivestock.ranch.application.dto.FenceValidationSessionDto;
import com.smartlivestock.ranch.application.dto.ReadinessCheckDto;
import com.smartlivestock.ranch.application.dto.FenceValidationEventDto;
import com.smartlivestock.ranch.application.service.FenceValidationApplicationService;
import com.smartlivestock.ranch.application.service.FenceValidationEventService;
import com.smartlivestock.ranch.application.service.FenceValidationReportService;
import com.smartlivestock.ranch.domain.model.FenceValidationAlertReview;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.ReviewVerdict;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.domain.service.ReadinessCheckResult;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.common.GlobalExceptionHandler;
import com.smartlivestock.shared.common.MessageResolver;
import com.smartlivestock.shared.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Authorization and response-shape tests for {@link FenceValidationController}.
 * Same assembly as {@code FenceControllerTest}: a minimal
 * {@code @EnableMethodSecurity} context supplies the real @PreAuthorize
 * interceptor, services are Mockito mocks.
 */
@ExtendWith(MockitoExtension.class)
class FenceValidationControllerTest {

    private static final Long FARM_ID = 7L;
    private static final Long TENANT_ID = 42L;
    private static final String BASE = "/api/v1/farms/" + FARM_ID + "/fence-validation";

    @Mock
    private FenceValidationApplicationService service;
    @Mock
    private FenceValidationEventService eventService;
    @Mock
    private FenceValidationReportService reportService;
    @Mock
    private IdentityQueryPort identityQueryPort;

    private AnnotationConfigApplicationContext context;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        context = new AnnotationConfigApplicationContext();
        context.register(MethodSecurityConfiguration.class);
        context.registerBean(FenceValidationApplicationService.class, () -> service);
        context.registerBean(FenceValidationEventService.class, () -> eventService);
        context.registerBean(FenceValidationReportService.class, () -> reportService);
        context.registerBean(IdentityQueryPort.class, () -> identityQueryPort);
        context.registerBean(FenceValidationController.class,
                () -> new FenceValidationController(
                        service, eventService, reportService, identityQueryPort));
        context.refresh();

        mvc = MockMvcBuilders
                .standaloneSetup(context.getBean(FenceValidationController.class))
                .setControllerAdvice(new GlobalExceptionHandler(
                        new MessageResolver(testMessageSource())))
                .build();
    }

    @AfterEach
    void tearDown() {
        context.close();
        TenantContext.clear();
        SecurityContextHolder.clearContext();
        LocaleContextHolder.setLocale(null);
    }

    @Test
    void activeWithoutSessionReturnsOkWithEmptyData() throws Exception {
        givenFarmOwned();
        loginAs(1L, "ROLE_OWNER");
        when(service.getActive(FARM_ID)).thenReturn(null);

        // Spec §5.3: the app renders an empty banner; it must not see a 404.
        mvc.perform(get(BASE + "/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void activeReturnsSessionSummary() throws Exception {
        givenFarmOwned();
        loginAs(1L, "ROLE_OWNER");
        when(service.getActive(FARM_ID)).thenReturn(
                new ActiveSessionDto(21L, 11L, "北区试验围栏", "RUNNING",
                        4L, 10, "Good", false));

        mvc.perform(get(BASE + "/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sessionId").value(21))
                .andExpect(jsonPath("$.data.gpsAccuracyLabel").value("Good"));
    }

    @Test
    void patchAcceptsSiteFenceFieldAndMapsValidationErrorTo400() throws Exception {
        givenFarmOwned();
        loginAs(1L, "ROLE_OWNER");
        when(service.patch(anyLong(), anyLong(), any())).thenThrow(
                new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceValidation.fenceNotFound"));

        // Proves the new siteFenceId field deserializes into the PATCH body and
        // that a validation failure surfaces as 400 (not 500/404).
        mvc.perform(patch(BASE + "/sessions/21")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"siteFenceId\":99}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void workerCanRunReadinessCheck() throws Exception {
        givenFarmOwned();
        loginAs(3L, "ROLE_WORKER");
        ReadinessCheckResult result = new ReadinessCheckResult(
                true, false, false, Instant.parse("2026-11-27T09:00:00Z"),
                List.of(new ReadinessCheckResult.Item(
                        "AREA", "Fence area", true, true, "areaHectares=4.0", "Area meets the pilot minimum")),
                5.0);
        when(service.readinessCheck(FARM_ID, 21L)).thenReturn(ReadinessCheckDto.from(result));

        mvc.perform(post(BASE + "/sessions/21/readiness-check"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.passed").value(true))
                .andExpect(jsonPath("$.data.items[0].name").value("Fence area"));
    }

    @Test
    void workerCanStartSession() throws Exception {
        givenFarmOwned();
        loginAs(3L, "ROLE_WORKER");
        when(service.start(FARM_ID, 21L)).thenReturn(sessionDto(ValidationSessionStatus.RUNNING));

        mvc.perform(post(BASE + "/sessions/21/start"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RUNNING"));
    }

    @Test
    void workerCanEnterNatural() throws Exception {
        givenFarmOwned();
        loginAs(3L, "ROLE_WORKER");
        when(service.enterNatural(FARM_ID, 21L)).thenReturn(sessionDto(ValidationSessionStatus.NATURAL));

        mvc.perform(post(BASE + "/sessions/21/enter-natural"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("NATURAL"));
    }

    @Test
    void workerCannotCreateSession() throws Exception {
        loginAs(3L, "ROLE_WORKER");

        mvc.perform(post(BASE + "/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"siteFenceId\":11,\"participantLivestockIds\":[101]}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerCreatesSessionAndGets201() throws Exception {
        givenFarmOwned();
        loginAs(1L, "ROLE_OWNER");
        when(service.create(anyLong(), any(), anyLong()))
                .thenReturn(sessionDto(ValidationSessionStatus.DRAFT));

        mvc.perform(post(BASE + "/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"siteFenceId\":11,\"participantLivestockIds\":[101]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(21))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    void listSessionsIsReadableByWorker() throws Exception {
        givenFarmOwned();
        loginAs(3L, "ROLE_WORKER");
        when(service.list(FARM_ID, null, 1, 20))
                .thenReturn(Map.of("items", List.of(), "page", 1, "pageSize", 20, "total", 0));

        mvc.perform(get(BASE + "/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
    }


    // ── T4: report / csv / alert reviews / compare ──────────────────────────

    @Test
    void reportIsReadableByWorker() throws Exception {
        givenFarmOwned();
        loginAs(3L, "ROLE_WORKER");
        when(reportService.report(FARM_ID, 21L)).thenReturn(reportDto());

        mvc.perform(get(BASE + "/sessions/21/report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.conclusion").value("INSUFFICIENT_SAMPLE"))
                .andExpect(jsonPath("$.data.metrics.length()").value(0));
    }

    @Test
    void csvExportReturnsAttachment() throws Exception {
        givenFarmOwned();
        loginAs(1L, "ROLE_OWNER");
        byte[] body = new byte[]{'a'};
        when(reportService.exportCsv(anyLong(), anyLong(), any()))
                .thenReturn(new FenceValidationReportService.CsvExport(
                        body, "fence-validation-21.csv"));

        mvc.perform(get(BASE + "/sessions/21/report.csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"fence-validation-21.csv\""));
    }

    @Test
    void workerCanSubmitAlertReview() throws Exception {
        givenFarmOwned();
        loginAs(3L, "ROLE_WORKER");
        when(reportService.reviewAlert(anyLong(), anyLong(), any(), anyLong()))
                .thenReturn(FenceValidationAlertReviewDto.of(review(ReviewVerdict.FALSE)));

        mvc.perform(post(BASE + "/sessions/21/alert-reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"alertId\":55,\"verdict\":\"FALSE\",\"note\":\"goat crossed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alertId").value(55))
                .andExpect(jsonPath("$.data.verdict").value("FALSE"));
    }

    @Test
    void unprivilegedRoleCannotSubmitAlertReview() throws Exception {
        loginAs(9L, "ROLE_VET");

        mvc.perform(post(BASE + "/sessions/21/alert-reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"alertId\":55,\"verdict\":\"TRUE\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void compareReturnsDeltasAndFlags() throws Exception {
        givenFarmOwned();
        loginAs(1L, "ROLE_OWNER");
        when(reportService.compare(FARM_ID, 21L, 22L)).thenReturn(
                new FenceValidationCompareDto(21L, 22L, "PASS", "FAIL", true,
                        List.of(), new FenceValidationCompareDto.Flags(true, true)));

        mvc.perform(get(BASE + "/sessions/compare").param("a", "21").param("b", "22"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.conclusionChanged").value(true))
                .andExpect(jsonPath("$.data.flags.crossSite").value(true))
                .andExpect(jsonPath("$.data.flags.containsForced").value(true));
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private FenceValidationReportDto reportDto() {
        return new FenceValidationReportDto(
                sessionDto(ValidationSessionStatus.COMPLETED),
                List.of(), false, false, "INSUFFICIENT_SAMPLE",
                List.of(), List.of(), List.of("returns"), 0,
                new FenceValidationConclusionSnapshot.Window(null, null, null, null),
                List.of(), true);
    }

    private FenceValidationAlertReview review(ReviewVerdict verdict) {
        FenceValidationAlertReview review = new FenceValidationAlertReview();
        review.setSessionId(21L);
        review.setAlertId(55L);
        review.setVerdict(verdict);
        review.setReviewedBy(3L);
        review.setReviewedAt(Instant.parse("2026-11-27T09:00:00Z"));
        return review;
    }


    private FenceValidationSessionDto sessionDto(ValidationSessionStatus status) {
        FenceValidationSession session = new FenceValidationSession();
        session.setId(21L);
        session.setFarmId(FARM_ID);
        session.setSiteFenceId(11L);
        session.setStatus(status);
        session.setParticipantLivestockIds(List.of(101L));
        session.setAlertTimeoutSeconds(90);
        session.setMinDetectRate(new java.math.BigDecimal("95.00"));
        session.setMaxFalseAlarmRate(new java.math.BigDecimal("5.00"));
        session.setMaxFalseAlarmsPerDay(new java.math.BigDecimal("2.00"));
        session.setMinControlledEvents(10);
        session.setObservationHours(72);
        session.setMaxLatencySeconds(90);
        return FenceValidationSessionDto.of(session, "北区试验围栏", null, 0, 0);
    }

    private void loginAs(Long userId, String... roles) {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(userId, "n/a", roles));
    }

    private void givenFarmOwned() {
        when(identityQueryPort.findFarmById(FARM_ID))
                .thenReturn(Optional.of(new FarmInfo(FARM_ID, TENANT_ID, "示范牧场", null, null)));
        TenantContext.setCurrentTenant(TENANT_ID);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class MethodSecurityConfiguration {
    }

    private static ReloadableResourceBundleMessageSource testMessageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);
        return source;
    }
}
