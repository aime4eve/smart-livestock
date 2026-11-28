package com.smartlivestock.ranch.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.smartlivestock.ranch.application.dto.FenceValidationAlertReviewRequest;
import com.smartlivestock.ranch.application.dto.FenceValidationCompareDto;
import com.smartlivestock.ranch.application.dto.FenceValidationConclusionSnapshot;
import com.smartlivestock.ranch.application.dto.FenceValidationReportDto;
import com.smartlivestock.ranch.application.dto.ReadinessCheckDto;
import com.smartlivestock.ranch.application.service.FenceValidationReportService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceValidationAlertReview;
import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.ReviewVerdict;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationAlertReviewRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationEventRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationSessionRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceValidationMetricsCalculator;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.common.MessageResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Report / CSV / review / compare behaviour at the application-service
 * boundary. Repositories are mocks; no Spring context and no database.
 */
@ExtendWith(MockitoExtension.class)
class FenceValidationReportServiceTest {

    private static final Long FARM_ID = 7L;
    private static final Long SESSION_ID = 21L;
    private static final Long OTHER_SESSION_ID = 22L;
    private static final Long FENCE_ID = 11L;
    private static final Long LIVESTOCK_ID = 101L;
    private static final Long ALERT_ID = 55L;
    private static final Instant STARTED = Instant.parse("2026-11-27T00:00:00Z");
    private static final Instant COMPLETED = Instant.parse("2026-11-30T00:00:00Z");

    @Mock
    private FenceValidationSessionRepository sessionRepository;
    @Mock
    private FenceValidationEventRepository eventRepository;
    @Mock
    private FenceValidationAlertReviewRepository reviewRepository;
    @Mock
    private AlertRepository alertRepository;
    @Mock
    private FenceRepository fenceRepository;
    @Mock
    private LivestockRepository livestockRepository;

    private ObjectMapper objectMapper;
    private FenceValidationReportService service;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        ReloadableResourceBundleMessageSource messageSource =
                new ReloadableResourceBundleMessageSource();
        messageSource.setBasename("classpath:messages");
        messageSource.setDefaultEncoding("UTF-8");
        messageSource.setUseCodeAsDefaultMessage(true);
        service = new FenceValidationReportService(
                sessionRepository, eventRepository, reviewRepository, alertRepository,
                fenceRepository, livestockRepository, objectMapper,
                new MessageResolver(messageSource));
    }

    // ── report ──────────────────────────────────────────────────────────────

    @Test
    void reportPrefersPersistedSnapshot() throws Exception {
        FenceValidationSession session = completedSession();
        session.setConclusion("FAIL");
        session.setConclusionSnapshot(snapshotJson("FAIL", 90.0));
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(session));
        when(eventRepository.findBySessionId(SESSION_ID)).thenReturn(List.of());
        when(eventRepository.countBySessionIdAndKindAndOutcomeNot(
                SESSION_ID, ValidationEventKind.EXIT, ValidationOutcome.VOID)).thenReturn(0L);
        when(eventRepository.countValidControlledExits(SESSION_ID)).thenReturn(11L);
        when(alertRepository.findFenceValidationAlerts(any(), any(), anyCollection(), any(), any(), any()))
                .thenReturn(List.of());
        when(reviewRepository.findBySessionId(SESSION_ID)).thenReturn(List.of());
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(fence("北区试验围栏")));

        FenceValidationReportDto report = service.report(FARM_ID, SESSION_ID);

        assertThat(report.fromSnapshot()).isTrue();
        assertThat(report.conclusion()).isEqualTo("FAIL");
        assertThat(report.metrics()).hasSize(8);
        assertThat(report.metrics().get(0).value()).isEqualTo(90.0);
        assertThat(report.session().id()).isEqualTo(SESSION_ID);
        assertThat(report.session().siteFenceName()).isEqualTo("北区试验围栏");
        // Snapshot-first means the live calculator is never consulted.
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void sessionAlertsJoinStoredReviews() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(completedSession()));
        when(alertRepository.findByValidationSessionId(SESSION_ID))
                .thenReturn(List.of(alert(ALERT_ID), alert(ALERT_ID + 1)));
        FenceValidationAlertReview review = new FenceValidationAlertReview();
        review.setSessionId(SESSION_ID);
        review.setAlertId(ALERT_ID);
        review.setVerdict(ReviewVerdict.FALSE);
        when(reviewRepository.findBySessionId(SESSION_ID)).thenReturn(List.of(review));

        var alerts = service.sessionAlerts(FARM_ID, SESSION_ID);

        // The saved verdict comes back inline so the panel needs no second call.
        assertThat(alerts).hasSize(2);
        assertThat(alerts.get(0).alertId()).isEqualTo(ALERT_ID);
        assertThat(alerts.get(0).reviewVerdict()).isEqualTo("FALSE");
        assertThat(alerts.get(1).reviewVerdict()).isNull();
    }

    @Test
    void reportFallsBackToLiveComputationWhenSnapshotMissing() {
        FenceValidationSession session = completedSession();
        session.setConclusionSnapshot(null);
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(session));
        when(eventRepository.findBySessionId(SESSION_ID)).thenReturn(List.of());
        when(eventRepository.countBySessionIdAndKindAndOutcomeNot(
                SESSION_ID, ValidationEventKind.EXIT, ValidationOutcome.VOID)).thenReturn(0L);
        when(eventRepository.countValidControlledExits(SESSION_ID)).thenReturn(0L);
        when(alertRepository.findFenceValidationAlerts(any(), any(), anyCollection(), any(), any(), any()))
                .thenReturn(List.of());
        when(reviewRepository.findBySessionId(SESSION_ID)).thenReturn(List.of());

        FenceValidationReportDto report = service.report(FARM_ID, SESSION_ID);

        assertThat(report.fromSnapshot()).isFalse();
        assertThat(report.conclusion()).isEqualTo(FenceValidationMetricsCalculator.INSUFFICIENT_SAMPLE);
        assertThat(report.metrics()).hasSize(8);
        assertThat(report.insufficientReasons()).isNotEmpty();
    }

    @Test
    void reportRejectsSessionOfAnotherFarm() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.report(FARM_ID, SESSION_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
    }

    // ── CSV ─────────────────────────────────────────────────────────────────

    @Test
    void exportCsvStartsWithBomAndEndsWithEightSummaryRows() throws Exception {
        FenceValidationSession session = completedSession();
        session.setConclusionSnapshot(snapshotJson("INSUFFICIENT_SAMPLE", 10.0));
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(session));
        FenceValidationEvent hit = new FenceValidationEvent();
        hit.setId(1L);
        hit.setSessionId(SESSION_ID);
        hit.setLivestockId(LIVESTOCK_ID);
        hit.setKind(ValidationEventKind.EXIT);
        hit.setOccurredAt(STARTED.plusSeconds(60));
        hit.setWindowEndAt(STARTED.plusSeconds(150));
        hit.setOutcome(ValidationOutcome.HIT);
        hit.setExpectedAlertType("FENCE_BREACH");
        hit.setMatchedAlertId(ALERT_ID);
        hit.setLatencySeconds(12);
        when(eventRepository.findBySessionId(SESSION_ID)).thenReturn(List.of(hit));
        when(eventRepository.countBySessionIdAndKindAndOutcomeNot(
                SESSION_ID, ValidationEventKind.EXIT, ValidationOutcome.VOID)).thenReturn(1L);
        when(eventRepository.countValidControlledExits(SESSION_ID)).thenReturn(1L);
        Alert matched = alert(ALERT_ID);
        matched.setCreatedAt(STARTED.plusSeconds(72));
        when(alertRepository.findFenceValidationAlerts(any(), any(), anyCollection(), any(), any(), any()))
                .thenReturn(List.of(matched));
        when(reviewRepository.findBySessionId(SESSION_ID)).thenReturn(List.of());
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(fence("北区试验围栏")));

        FenceValidationReportService.CsvExport export =
                service.exportCsv(FARM_ID, SESSION_ID, Locale.ENGLISH);
        String csv = new String(export.body(), StandardCharsets.UTF_8);

        assertThat(csv).startsWith("\uFEFF");
        assertThat(csv).contains("Event time");
        assertThat(csv).contains("Detection rate");
        assertThat(csv).contains(",55,");
        assertThat(csv).contains("EXIT");
        assertThat(export.filename()).isEqualTo("fence-validation-21.csv");
        // BOM + header + 1 detail + blank + summary header + 8 metric rows.
        assertThat(csv.lines().count()).isEqualTo(12);
    }

    @Test
    void exportRejectsMoreThanTenThousandRows() throws Exception {
        FenceValidationSession session = completedSession();
        session.setConclusionSnapshot(snapshotJson("INSUFFICIENT_SAMPLE", 10.0));
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(session));
        List<FenceValidationEvent> events = new ArrayList<>(10_001);
        for (int i = 0; i < 10_001; i++) {
            FenceValidationEvent event = new FenceValidationEvent();
            event.setId((long) i + 1);
            event.setSessionId(SESSION_ID);
            event.setLivestockId(LIVESTOCK_ID);
            event.setKind(ValidationEventKind.EXIT);
            event.setOccurredAt(STARTED.plusSeconds(i));
            event.setWindowEndAt(STARTED.plusSeconds(i + 90L));
            event.setOutcome(ValidationOutcome.MISS);
            events.add(event);
        }
        when(eventRepository.findBySessionId(SESSION_ID)).thenReturn(events);
        when(eventRepository.countBySessionIdAndKindAndOutcomeNot(
                SESSION_ID, ValidationEventKind.EXIT, ValidationOutcome.VOID)).thenReturn(10_001L);
        when(eventRepository.countValidControlledExits(SESSION_ID)).thenReturn(10_001L);
        when(alertRepository.findFenceValidationAlerts(any(), any(), anyCollection(), any(), any(), any()))
                .thenReturn(List.of());
        when(reviewRepository.findBySessionId(SESSION_ID)).thenReturn(List.of());

        assertThatThrownBy(() -> service.exportCsv(FARM_ID, SESSION_ID, Locale.ENGLISH))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    // ── alert review ────────────────────────────────────────────────────────

    @Test
    void reviewUpsertsExistingRowAndReturnsDto() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(completedSession()));
        Alert alert = alert(ALERT_ID);
        when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.of(alert));
        when(reviewRepository.findBySessionIdAndAlertId(SESSION_ID, ALERT_ID))
                .thenReturn(Optional.empty());
        when(reviewRepository.save(any(FenceValidationAlertReview.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var dto = service.reviewAlert(FARM_ID, SESSION_ID,
                new FenceValidationAlertReviewRequest(ALERT_ID, "false", "goat crossed"), 3L);

        assertThat(dto.alertId()).isEqualTo(ALERT_ID);
        assertThat(dto.verdict()).isEqualTo("FALSE");
        assertThat(dto.note()).isEqualTo("goat crossed");
        assertThat(dto.reviewedBy()).isEqualTo(3L);
        assertThat(dto.reviewedAt()).isNotNull();
    }

    @Test
    void reviewRejectsAlertOfAnotherSession() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(completedSession()));
        Alert alert = alert(ALERT_ID);
        alert.setValidationSessionId(OTHER_SESSION_ID);
        when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.of(alert));

        assertThatThrownBy(() -> service.reviewAlert(FARM_ID, SESSION_ID,
                new FenceValidationAlertReviewRequest(ALERT_ID, "TRUE", null), 3L))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getMessage())
                        .isEqualTo("error.fenceValidation.alertNotInSession"));
    }

    @Test
    void reviewRejectsNonRuleAlert() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(completedSession()));
        Alert alert = alert(ALERT_ID);
        alert.setSource("DATAGEN");
        when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.of(alert));

        assertThatThrownBy(() -> service.reviewAlert(FARM_ID, SESSION_ID,
                new FenceValidationAlertReviewRequest(ALERT_ID, "TRUE", null), 3L))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getMessage())
                        .isEqualTo("error.fenceValidation.alertNotRule"));
    }

    @Test
    void reviewRejectsUnknownVerdict() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(completedSession()));
        when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.of(alert(ALERT_ID)));

        assertThatThrownBy(() -> service.reviewAlert(FARM_ID, SESSION_ID,
                new FenceValidationAlertReviewRequest(ALERT_ID, "MAYBE", null), 3L))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getMessage())
                        .isEqualTo("error.fenceValidation.reviewVerdictInvalid"));
    }

    // ── compare ─────────────────────────────────────────────────────────────

    @Test
    void compareComputesDeltasAndFlagsCrossSiteAndForced() throws Exception {
        FenceValidationSession a = completedSession();
        a.setConclusion("FAIL");
        a.setConclusionSnapshot(snapshotJson("FAIL", 90.0));
        FenceValidationSession b = completedSessionFor(OTHER_SESSION_ID);
        b.setSiteFenceId(12L);
        b.setStatus(ValidationSessionStatus.COMPLETED);
        b.setReadinessSnapshot(objectMapper.writeValueAsString(new ReadinessCheckDto(
                true, false, true, 10.0, OffsetDateTime.now(ZoneOffset.UTC), List.of(), List.of())));
        b.setConclusion("PASS");
        b.setConclusionSnapshot(snapshotJson("PASS", 96.0));
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID)).thenReturn(Optional.of(a));
        when(sessionRepository.findByIdAndFarmId(OTHER_SESSION_ID, FARM_ID)).thenReturn(Optional.of(b));

        FenceValidationCompareDto compare = service.compare(FARM_ID, SESSION_ID, OTHER_SESSION_ID);

        assertThat(compare.conclusionA()).isEqualTo("FAIL");
        assertThat(compare.conclusionB()).isEqualTo("PASS");
        assertThat(compare.conclusionChanged()).isTrue();
        assertThat(compare.flags().crossSite()).isTrue();
        assertThat(compare.flags().containsForced()).isTrue();
        FenceValidationCompareDto.MetricComparison detect = compare.metrics().stream()
                .filter(item -> FenceValidationMetricsCalculator.KEY_DETECT_RATE.equals(item.key()))
                .findFirst().orElseThrow();
        assertThat(detect.a()).isEqualTo(90.0);
        assertThat(detect.b()).isEqualTo(96.0);
        assertThat(detect.delta()).isEqualTo(6.0);
    }

    @Test
    void compareRejectsMissingParameter() {
        assertThatThrownBy(() -> service.compare(FARM_ID, SESSION_ID, null))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    // ── helpers ─────────────────────────────────────────────────────────────

    private FenceValidationSession completedSession() {
        return completedSessionFor(SESSION_ID);
    }

    private FenceValidationSession completedSessionFor(Long id) {
        FenceValidationSession session = new FenceValidationSession();
        session.setId(id);
        session.setFarmId(FARM_ID);
        session.setSiteFenceId(FENCE_ID);
        session.setStatus(ValidationSessionStatus.COMPLETED);
        session.setParticipantLivestockIds(List.of(LIVESTOCK_ID));
        session.setStartedAt(STARTED);
        session.setControlledEndedAt(STARTED.plusSeconds(72 * 3600L));
        session.setNaturalStartedAt(STARTED.plusSeconds(72 * 3600L));
        session.setCompletedAt(COMPLETED);
        session.setObservationHours(72);
        session.setMinDetectRate(new java.math.BigDecimal("95.00"));
        session.setMaxFalseAlarmRate(new java.math.BigDecimal("5.00"));
        session.setMaxFalseAlarmsPerDay(new java.math.BigDecimal("2.00"));
        session.setMinControlledEvents(10);
        session.setMaxLatencySeconds(90);
        return session;
    }

    private String snapshotJson(String conclusion, double detectRate) throws Exception {
        List<FenceValidationMetricsCalculator.MetricItem> metrics = new ArrayList<>();
        metrics.add(metric(FenceValidationMetricsCalculator.KEY_DETECT_RATE, detectRate, 95.0,
                FenceValidationMetricsCalculator.DIRECTION_GTE, detectRate >= 95.0, true,
                FenceValidationMetricsCalculator.UNIT_PERCENT));
        metrics.add(metric(FenceValidationMetricsCalculator.KEY_MISS_RATE, 100.0 - detectRate,
                null, FenceValidationMetricsCalculator.DIRECTION_REFERENCE, null, false,
                FenceValidationMetricsCalculator.UNIT_PERCENT));
        metrics.add(metric(FenceValidationMetricsCalculator.KEY_FALSE_ALARM_RATE, 4.0, 5.0,
                FenceValidationMetricsCalculator.DIRECTION_LTE, true, false,
                FenceValidationMetricsCalculator.UNIT_PERCENT));
        metrics.add(metric(FenceValidationMetricsCalculator.KEY_FALSE_ALARMS_PER_DAY, 1.33, 2.0,
                FenceValidationMetricsCalculator.DIRECTION_LTE, true, false,
                FenceValidationMetricsCalculator.UNIT_COUNT_PER_DAY));
        metrics.add(metric(FenceValidationMetricsCalculator.KEY_P95_LATENCY, 47.75, 90.0,
                FenceValidationMetricsCalculator.DIRECTION_LTE, true, false,
                FenceValidationMetricsCalculator.UNIT_SECONDS));
        metrics.add(metric(FenceValidationMetricsCalculator.KEY_RECOVERY_RATE, 100.0, 90.0,
                FenceValidationMetricsCalculator.DIRECTION_GTE, true, false,
                FenceValidationMetricsCalculator.UNIT_PERCENT));
        metrics.add(metric(FenceValidationMetricsCalculator.KEY_TYPE_ACCURACY, 100.0, 95.0,
                FenceValidationMetricsCalculator.DIRECTION_GTE, true, false,
                FenceValidationMetricsCalculator.UNIT_PERCENT));
        metrics.add(metric(FenceValidationMetricsCalculator.KEY_DUPLICATE_RATE, 0.0, 10.0,
                FenceValidationMetricsCalculator.DIRECTION_LTE, true, false,
                FenceValidationMetricsCalculator.UNIT_PERCENT));
        return objectMapper.writeValueAsString(new FenceValidationConclusionSnapshot(
                conclusion, metrics, List.of(), List.of(), 0, false, 72,
                new FenceValidationConclusionSnapshot.Window(
                        OffsetDateTime.ofInstant(STARTED, ZoneOffset.UTC),
                        OffsetDateTime.ofInstant(COMPLETED, ZoneOffset.UTC),
                        OffsetDateTime.ofInstant(COMPLETED, ZoneOffset.UTC),
                        OffsetDateTime.ofInstant(COMPLETED, ZoneOffset.UTC)),
                new FenceValidationConclusionSnapshot.Counts(
                        11L, 10L, 2L, 1L, 5L, 5L, 8L, 0.625)));
    }

    private FenceValidationMetricsCalculator.MetricItem metric(
            String key, Double value, Double threshold, String direction, Boolean met,
            boolean insufficientSample, String unit) {
        return new FenceValidationMetricsCalculator.MetricItem(
                key, value, threshold, direction, met, insufficientSample, unit);
    }

    private Alert alert(Long id) {
        Alert alert = new Alert(FARM_ID, LIVESTOCK_ID, FENCE_ID,
                AlertType.FENCE_BREACH, Severity.WARNING, "test alert");
        alert.setId(id);
        alert.setValidationSessionId(SESSION_ID);
        alert.setSource("RULE");
        alert.setStatus(AlertStatus.ACTIVE);
        alert.setCreatedAt(STARTED.plusSeconds(60));
        return alert;
    }

    private Fence fence(String name) {
        Fence fence = new Fence();
        fence.setId(FENCE_ID);
        fence.setFarmId(FARM_ID);
        fence.setName(name);
        return fence;
    }
}
