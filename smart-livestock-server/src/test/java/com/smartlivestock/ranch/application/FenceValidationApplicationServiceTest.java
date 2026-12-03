package com.smartlivestock.ranch.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.smartlivestock.ranch.application.dto.CreateFenceValidationSessionRequest;
import com.smartlivestock.ranch.application.dto.FenceValidationConclusionSnapshot;
import com.smartlivestock.ranch.application.dto.FenceValidationSessionDto;
import com.smartlivestock.ranch.application.dto.PatchFenceValidationSessionRequest;
import com.smartlivestock.ranch.application.dto.ReadinessCheckDto;
import com.smartlivestock.ranch.application.service.FenceValidationApplicationService;
import com.smartlivestock.ranch.application.service.FenceValidationReportService;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationEventRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationSessionRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceValidationMetricsCalculator;
import com.smartlivestock.ranch.domain.service.FenceValidationReadinessChecker;
import com.smartlivestock.ranch.domain.service.FenceValidationTimeoutSweeper;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.common.MessageResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.mockito.ArgumentMatchers;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Session lifecycle rules (spec §6.1) and request validation at the
 * application-service boundary. Repositories and the readiness checker are
 * mocks, so this runs without Docker.
 */
@ExtendWith(MockitoExtension.class)
class FenceValidationApplicationServiceTest {

    private static final Long FARM_ID = 7L;
    private static final Long FENCE_ID = 11L;
    private static final Long SESSION_ID = 21L;
    private static final Long OTHER_FARM_ID = 8L;

    @Mock
    private FenceValidationSessionRepository sessionRepository;
    @Mock
    private FenceValidationEventRepository eventRepository;
    @Mock
    private FenceRepository fenceRepository;
    @Mock
    private LivestockRepository livestockRepository;
    @Mock
    private FenceValidationReadinessChecker readinessChecker;
    @Mock
    private FenceValidationTimeoutSweeper timeoutSweeper;
    @Mock
    private FenceValidationReportService reportService;

    private ObjectMapper objectMapper;
    private FenceValidationApplicationService service;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        ReloadableResourceBundleMessageSource messageSource =
                new ReloadableResourceBundleMessageSource();
        messageSource.setBasename("classpath:messages");
        messageSource.setDefaultEncoding("UTF-8");
        messageSource.setUseCodeAsDefaultMessage(true);
        service = new FenceValidationApplicationService(
                sessionRepository, eventRepository, fenceRepository,
                livestockRepository, readinessChecker, timeoutSweeper,
                objectMapper, new MessageResolver(messageSource), reportService);
        LocaleContextHolder.setLocale(Locale.ENGLISH);
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    // ── create ───────────────────────────────────────────────────────────────

    @Test
    void createRejectsParticipantFromAnotherFarm() {
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(activeFence(FARM_ID)));
        Livestock foreign = new Livestock();
        foreign.setId(101L);
        foreign.setFarmId(OTHER_FARM_ID);
        when(livestockRepository.findAllByIdIn(List.of(101L))).thenReturn(List.of(foreign));

        assertThatThrownBy(() -> service.create(FARM_ID,
                new CreateFenceValidationSessionRequest(
                        FENCE_ID, "EXISTING", List.of(101L), null), 1L))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void createRejectsEmptyParticipants() {
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(activeFence(FARM_ID)));

        assertThatThrownBy(() -> service.create(FARM_ID,
                new CreateFenceValidationSessionRequest(
                        FENCE_ID, "EXISTING", List.of(), null), 1L))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void createRejectsSecondNonTerminalSessionWith409Code() {
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(activeFence(FARM_ID)));
        when(livestockRepository.findAllByIdIn(List.of(101L)))
                .thenReturn(List.of(farmLivestock(101L, FARM_ID)));
        when(sessionRepository.existsByFarmIdAndStatusIn(anyLong(), anyCollection()))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create(FARM_ID,
                new CreateFenceValidationSessionRequest(
                        FENCE_ID, "EXISTING", List.of(101L), null), 1L))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.FENCE_VALIDATION_ALREADY_ACTIVE));
    }

    @Test
    void createAppliesSpecDefaults() {
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(activeFence(FARM_ID)));
        when(livestockRepository.findAllByIdIn(List.of(101L)))
                .thenReturn(List.of(farmLivestock(101L, FARM_ID)));
        when(sessionRepository.existsByFarmIdAndStatusIn(anyLong(), anyCollection()))
                .thenReturn(false);
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        FenceValidationSessionDto dto = service.create(FARM_ID,
                new CreateFenceValidationSessionRequest(
                        FENCE_ID, "EXISTING", List.of(101L), null), 1L);

        assertThat(dto.status()).isEqualTo("DRAFT");
        assertThat(dto.params().alertTimeoutSeconds()).isEqualTo(90);
        assertThat(dto.params().observationHours()).isEqualTo(72);
        assertThat(dto.participantLivestockIds()).containsExactly(101L);
    }

    // ── state machine ────────────────────────────────────────────────────────

    @Test
    void startFromDraftIsNotReady() {
        givenSession(status(ValidationSessionStatus.DRAFT));

        assertThatThrownBy(() -> service.start(FARM_ID, SESSION_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.FENCE_VALIDATION_NOT_READY));
    }

    @Test
    void startFromCompletedIsIllegalState() {
        givenSession(status(ValidationSessionStatus.COMPLETED));

        assertThatThrownBy(() -> service.start(FARM_ID, SESSION_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.FENCE_VALIDATION_ILLEGAL_STATE));
    }

    @Test
    void startChecksForAnotherActiveSession() {
        FenceValidationSession ready = status(ValidationSessionStatus.READY);
        ready.setReadinessSnapshot(snapshot(false, false, 5.0));
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(ready));
        FenceValidationSession running = status(ValidationSessionStatus.RUNNING);
        running.setId(999L);
        when(sessionRepository.findActiveByFarmId(FARM_ID)).thenReturn(Optional.of(running));

        assertThatThrownBy(() -> service.start(FARM_ID, SESSION_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.FENCE_VALIDATION_ALREADY_ACTIVE));
    }

    @Test
    void startAllowsForcedReadinessWhenNoHardGateBlocked() {
        FenceValidationSession ready = status(ValidationSessionStatus.READY);
        ready.setReadinessSnapshot(snapshot(false, true, 25.0));
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(ready));
        when(sessionRepository.findActiveByFarmId(FARM_ID)).thenReturn(Optional.empty());
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(activeFence(FARM_ID)));

        FenceValidationSessionDto dto = service.start(FARM_ID, SESSION_ID);

        assertThat(dto.status()).isEqualTo("RUNNING");
        assertThat(ready.getStartedAt()).isNotNull();
    }

    @Test
    void patchRunningSessionIsIllegal() {
        givenSession(status(ValidationSessionStatus.RUNNING));

        assertThatThrownBy(() -> service.patch(FARM_ID, SESSION_ID,
                new PatchFenceValidationSessionRequest(
                        new FenceValidationSessionDto.Params(
                                120, null, null, null, null, null, null),
                        null, null)))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.FENCE_VALIDATION_ILLEGAL_STATE));
    }

    @Test
    void patchReadySessionFallsBackToDraftAndClearsSnapshot() {
        FenceValidationSession ready = status(ValidationSessionStatus.READY);
        ready.setReadinessSnapshot(snapshot(false, false, 5.0));
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(ready));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        FenceValidationSessionDto dto = service.patch(FARM_ID, SESSION_ID,
                new PatchFenceValidationSessionRequest(
                        new FenceValidationSessionDto.Params(
                                120, new BigDecimal("98.00"), null, null, null, null, null),
                        null, null));

        assertThat(dto.status()).isEqualTo("DRAFT");
        assertThat(dto.params().alertTimeoutSeconds()).isEqualTo(120);
        assertThat(dto.readiness()).isNull();
    }

    @Test
    void patchCanChangeSiteFenceAndClearsReadiness() {
        givenSession(status(ValidationSessionStatus.READY));
        when(fenceRepository.findById(12L)).thenReturn(Optional.of(activeFence(12L, FARM_ID)));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        FenceValidationSessionDto dto = service.patch(FARM_ID, SESSION_ID,
                new PatchFenceValidationSessionRequest(null, 12L, null));

        assertThat(dto.siteFenceId()).isEqualTo(12L);
        assertThat(dto.status()).isEqualTo("DRAFT");
        assertThat(dto.readiness()).isNull();
    }

    @Test
    void patchRejectsFenceFromAnotherFarm() {
        givenSession(status(ValidationSessionStatus.DRAFT));
        when(fenceRepository.findById(12L)).thenReturn(Optional.of(activeFence(12L, OTHER_FARM_ID)));

        assertThatThrownBy(() -> service.patch(FARM_ID, SESSION_ID,
                new PatchFenceValidationSessionRequest(null, 12L, null)))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void patchCanChangeParticipants() {
        givenSession(status(ValidationSessionStatus.READY));
        when(livestockRepository.findAllByIdIn(List.of(102L)))
                .thenReturn(List.of(farmLivestock(102L, FARM_ID)));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        FenceValidationSessionDto dto = service.patch(FARM_ID, SESSION_ID,
                new PatchFenceValidationSessionRequest(null, null, List.of(102L)));

        assertThat(dto.participantLivestockIds()).containsExactly(102L);
        assertThat(dto.status()).isEqualTo("DRAFT");
    }

    @Test
    void patchRejectsParticipantFromAnotherFarm() {
        givenSession(status(ValidationSessionStatus.DRAFT));
        when(livestockRepository.findAllByIdIn(List.of(102L)))
                .thenReturn(List.of(farmLivestock(102L, OTHER_FARM_ID)));

        assertThatThrownBy(() -> service.patch(FARM_ID, SESSION_ID,
                new PatchFenceValidationSessionRequest(null, null, List.of(102L))))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void patchWithNoEditableFieldIsRejected() {
        givenSession(status(ValidationSessionStatus.DRAFT));

        assertThatThrownBy(() -> service.patch(FARM_ID, SESSION_ID,
                new PatchFenceValidationSessionRequest(null, null, null)))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void enterNaturalWithoutEnoughValidExitsIsRejected() {
        FenceValidationSession running = status(ValidationSessionStatus.RUNNING);
        running.setMinControlledEvents(10);
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(running));
        when(eventRepository.countValidControlledExits(SESSION_ID)).thenReturn(3L);

        assertThatThrownBy(() -> service.enterNatural(FARM_ID, SESSION_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.FENCE_VALIDATION_INSUFFICIENT_EVENTS));
    }

    @Test
    void completeBeforeObservationWindowIsIllegal() {
        FenceValidationSession natural = status(ValidationSessionStatus.NATURAL);
        natural.setObservationHours(72);
        natural.setNaturalStartedAt(Instant.now().minusSeconds(3600));
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(natural));

        assertThatThrownBy(() -> service.complete(FARM_ID, SESSION_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.FENCE_VALIDATION_ILLEGAL_STATE));
    }

    @Test
    void completeFreezesConclusionAndSnapshot() {
        FenceValidationSession natural = status(ValidationSessionStatus.NATURAL);
        natural.setObservationHours(72);
        natural.setNaturalStartedAt(Instant.now().minusSeconds(73 * 3600L));
        givenSession(natural);
        when(reportService.computeSnapshot(natural)).thenReturn(
                new FenceValidationConclusionSnapshot(
                        "PASS", List.of(), List.of(), List.of(), 2, false, 72, null, null));
        when(sessionRepository.save(natural)).thenReturn(natural);
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(activeFence(FARM_ID)));

        FenceValidationSessionDto dto = service.complete(FARM_ID, SESSION_ID);

        // Spec §7.2 / A8: the conclusion is frozen with the session, not recomputed later.
        assertThat(dto.conclusion()).isEqualTo("PASS");
        assertThat(natural.getConclusion()).isEqualTo("PASS");
        assertThat(natural.getConclusionSnapshot()).contains("\"conclusion\":\"PASS\"");
        assertThat(natural.getStatus()).isEqualTo(ValidationSessionStatus.COMPLETED);
        assertThat(natural.getCompletedAt()).isNotNull();
    }

    @Test
    void abortCompletedSessionIsIllegal() {
        givenSession(status(ValidationSessionStatus.COMPLETED));

        assertThatThrownBy(() -> service.abort(FARM_ID, SESSION_ID, "test"))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.FENCE_VALIDATION_ILLEGAL_STATE));
    }

    @Test
    void abortSessionsForFenceDeletionAbortsOnlyNonTerminalSessionsOfTheFarm() {
        FenceValidationSession draft = status(ValidationSessionStatus.DRAFT);
        FenceValidationSession running = status(ValidationSessionStatus.RUNNING);
        FenceValidationSession completed = status(ValidationSessionStatus.COMPLETED);
        FenceValidationSession foreignFarm = status(ValidationSessionStatus.DRAFT);
        foreignFarm.setFarmId(OTHER_FARM_ID);
        when(sessionRepository.findBySiteFenceId(FENCE_ID))
                .thenReturn(List.of(draft, running, completed, foreignFarm));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        int aborted = service.abortSessionsForFenceDeletion(FARM_ID, FENCE_ID);

        assertThat(aborted).isEqualTo(2);
        assertThat(draft.getStatus()).isEqualTo(ValidationSessionStatus.ABORTED);
        assertThat(draft.getAbortReason()).isEqualTo("FENCE_DELETED");
        assertThat(running.getStatus()).isEqualTo(ValidationSessionStatus.ABORTED);
        assertThat(running.getAbortReason()).isEqualTo("FENCE_DELETED");
        assertThat(completed.getStatus()).isEqualTo(ValidationSessionStatus.COMPLETED);
        assertThat(foreignFarm.getStatus()).isEqualTo(ValidationSessionStatus.DRAFT);
        // Only the RUNNING session needs the forced timeout sweep.
        verify(timeoutSweeper).sweepSession(SESSION_ID);
        verify(sessionRepository, times(2)).save(any());
    }

    @Test
    void getFallsBackToSnapshotNameAfterFenceWasDeleted() {
        FenceValidationSession completed = status(ValidationSessionStatus.COMPLETED);
        completed.setSiteFenceId(null);
        completed.setSiteFenceOriginalId(FENCE_ID);
        completed.setSiteFenceName("轨迹围栏 11-26o");
        givenSession(completed);

        FenceValidationSessionDto dto = service.get(FARM_ID, SESSION_ID);

        assertThat(dto.siteFenceId()).isNull();
        assertThat(dto.siteFenceName()).isEqualTo("轨迹围栏 11-26o");
    }

    @Test
    void getActiveWithoutActiveSessionReturnsNull() {
        when(sessionRepository.findActiveByFarmId(FARM_ID)).thenReturn(Optional.empty());

        // Spec §5.3: empty state is a normal 200, not a 404.
        assertThat(service.getActive(FARM_ID)).isNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void listLiftsHeadlineMetricsFromFrozenSnapshot() {
        FenceValidationSession completed = status(ValidationSessionStatus.COMPLETED);
        completed.setConclusion("FAIL");
        completed.setConclusionSnapshot(snapshotJson("FAIL", List.of(
                metric("detectRate", 92.0, 95.0),
                metric("p95Latency", 78.0, 90.0),
                metric("falseAlarmRate", 3.8, 5.0),
                metric("recoveryRate", 96.0, 90.0))));
        when(sessionRepository.findPageByFarmId(FARM_ID, null, 1, 20))
                .thenReturn(List.of(completed));
        when(sessionRepository.countByFarmId(FARM_ID, null)).thenReturn(1L);
        when(fenceRepository.findById(FENCE_ID))
                .thenReturn(Optional.of(activeFence(FARM_ID)));

        Map<String, Object> page = service.list(FARM_ID, null, 1, 20);

        List<FenceValidationSessionDto> items =
                (List<FenceValidationSessionDto>) page.get("items");
        FenceValidationSessionDto.Summary summary = items.get(0).summary();
        assertThat(summary).isNotNull();
        assertThat(summary.conclusion()).isEqualTo("FAIL");
        assertThat(summary.detectRate()).isEqualTo(92.0);
        assertThat(summary.p95LatencySeconds()).isEqualTo(78.0);
        assertThat(summary.falseAlarmRate()).isEqualTo(3.8);
    }

    @Test
    void listToleratesNullMetricValueInFrozenSnapshot() {
        // Regression: a metric judged INSUFFICIENT_SAMPLE freezes a null value.
        // Stream.findFirst() wraps null in Optional.of(null) and throws NPE, which
        // used to break both the session list and the complete() response.
        FenceValidationSession completed = status(ValidationSessionStatus.COMPLETED);
        completed.setConclusion("INSUFFICIENT_SAMPLE");
        completed.setConclusionSnapshot(snapshotJson("INSUFFICIENT_SAMPLE", List.of(
                metric("detectRate", 50.0, 95.0),
                insufficientMetric("p95Latency", 90.0),
                insufficientMetric("falseAlarmRate", 5.0))));
        when(sessionRepository.findPageByFarmId(FARM_ID, null, 1, 20))
                .thenReturn(List.of(completed));
        when(sessionRepository.countByFarmId(FARM_ID, null)).thenReturn(1L);
        when(fenceRepository.findById(FENCE_ID))
                .thenReturn(Optional.of(activeFence(FARM_ID)));

        Map<String, Object> page = service.list(FARM_ID, null, 1, 20);

        FenceValidationSessionDto.Summary summary =
                ((List<FenceValidationSessionDto>) page.get("items")).get(0).summary();
        assertThat(summary).isNotNull();
        assertThat(summary.detectRate()).isEqualTo(50.0);
        assertThat(summary.p95LatencySeconds()).isNull();
        assertThat(summary.falseAlarmRate()).isNull();
    }

    @Test
    void listHasNoSummaryForSessionWithoutSnapshot() {
        FenceValidationSession running = status(ValidationSessionStatus.RUNNING);
        when(sessionRepository.findPageByFarmId(FARM_ID, null, 1, 20))
                .thenReturn(List.of(running));
        when(sessionRepository.countByFarmId(FARM_ID, null)).thenReturn(1L);
        when(fenceRepository.findById(FENCE_ID))
                .thenReturn(Optional.of(activeFence(FARM_ID)));

        @SuppressWarnings("unchecked")
        List<FenceValidationSessionDto> items =
                (List<FenceValidationSessionDto>) service.list(FARM_ID, null, 1, 20).get("items");

        assertThat(items.get(0).summary()).isNull();
    }

    @Test
    void cleanupOrphanSessionsAbortsOnlyStaleNonStarted() {
        FenceValidationSession staleDraft = status(ValidationSessionStatus.DRAFT);
        FenceValidationSession staleReady = status(ValidationSessionStatus.READY);
        when(sessionRepository.findOrphansCreatedBefore(
                ArgumentMatchers.eq(List.of(
                        ValidationSessionStatus.DRAFT, ValidationSessionStatus.READY)),
                any(Instant.class)))
                .thenReturn(List.of(staleDraft, staleReady));

        int cleaned = service.cleanupOrphanSessions();

        assertThat(cleaned).isEqualTo(2);
        assertThat(staleDraft.getStatus()).isEqualTo(ValidationSessionStatus.ABORTED);
        assertThat(staleReady.getStatus()).isEqualTo(ValidationSessionStatus.ABORTED);
        assertThat(staleDraft.getAbortReason()).contains("never started");
        verify(sessionRepository, times(2)).save(any(FenceValidationSession.class));
    }

    @Test
    void cleanupOrphanSessionsReturnsZeroWhenNone() {
        when(sessionRepository.findOrphansCreatedBefore(any(), any(Instant.class)))
                .thenReturn(List.of());

        assertThat(service.cleanupOrphanSessions()).isZero();
        verify(sessionRepository, never()).save(any(FenceValidationSession.class));
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private FenceValidationMetricsCalculator.MetricItem insufficientMetric(
            String key, double threshold) {
        return new FenceValidationMetricsCalculator.MetricItem(
                key, null, threshold, "GTE", null, true, "PERCENT");
    }

    private FenceValidationMetricsCalculator.MetricItem metric(
            String key, double value, double threshold) {
        return new FenceValidationMetricsCalculator.MetricItem(
                key, value, threshold, "GTE", value >= threshold, false, "PERCENT");
    }

    private String snapshotJson(
            String conclusion, List<FenceValidationMetricsCalculator.MetricItem> metrics) {
        FenceValidationConclusionSnapshot snapshot = new FenceValidationConclusionSnapshot(
                conclusion, metrics, List.of(), List.of(), 0, false, 72, null, null);
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private void givenSession(FenceValidationSession session) {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(session));
    }

    private FenceValidationSession status(ValidationSessionStatus status) {
        FenceValidationSession session = new FenceValidationSession();
        session.setId(SESSION_ID);
        session.setFarmId(FARM_ID);
        session.setSiteFenceId(FENCE_ID);
        session.setStatus(status);
        session.setMinControlledEvents(10);
        session.setObservationHours(72);
        session.setParticipantLivestockIds(List.of(101L));
        return session;
    }

    private String snapshot(boolean blocked, boolean forced, Double median) {
        ReadinessCheckDto dto = new ReadinessCheckDto(
                false, blocked, forced, median,
                OffsetDateTime.now(ZoneOffset.UTC), List.of(), List.of());
        try {
            return objectMapper.writeValueAsString(dto);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private Fence activeFence(Long farmId) {
        return activeFence(FENCE_ID, farmId);
    }

    private Fence activeFence(Long id, Long farmId) {
        Fence fence = new Fence();
        fence.setId(id);
        fence.setFarmId(farmId);
        fence.setName("北区试验围栏");
        fence.enable();
        return fence;
    }

    private Livestock farmLivestock(Long id, Long farmId) {
        Livestock livestock = new Livestock();
        livestock.setId(id);
        livestock.setFarmId(farmId);
        return livestock;
    }
}
