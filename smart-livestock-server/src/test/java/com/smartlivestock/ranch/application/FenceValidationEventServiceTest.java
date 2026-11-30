package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.dto.FenceValidationEventDto;
import com.smartlivestock.ranch.application.dto.L3ReviewRequest;
import com.smartlivestock.ranch.application.dto.RegisterFenceValidationEventRequest;
import com.smartlivestock.ranch.application.service.FenceValidationEventService;
import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.L3Verdict;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.domain.repository.FenceValidationEventRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationSessionRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Registration snapshots the expectation, voiding respects the HIT permission
 * split, and an L3 correction only applies to a MISS. A voided HIT keeps its
 * matched_alert_id but leaves every outcome-filtered metric denominator
 * (spec §5.3 / §6.5).
 */
@ExtendWith(MockitoExtension.class)
class FenceValidationEventServiceTest {

    private static final Long FARM_ID = 7L;
    private static final Long SESSION_ID = 21L;
    private static final Long SITE_FENCE_ID = 11L;
    private static final Long EVENT_ID = 41L;
    private static final Long LIVESTOCK_ID = 2101L;
    private static final int TIMEOUT_SECONDS = 90;

    @Mock
    private FenceValidationSessionRepository sessionRepository;
    @Mock
    private FenceValidationEventRepository eventRepository;

    private FenceValidationEventService service;

    @BeforeEach
    void setUp() {
        ReloadableResourceBundleMessageSource messageSource =
                new ReloadableResourceBundleMessageSource();
        messageSource.setBasename("classpath:messages");
        messageSource.setDefaultEncoding("UTF-8");
        messageSource.setUseCodeAsDefaultMessage(true);
        service = new FenceValidationEventService(
                sessionRepository, eventRepository);
        LocaleContextHolder.setLocale(Locale.ENGLISH);
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void exitRegistrationSnapshotsWindowAndExpectedType() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(runningSession()));
        when(eventRepository.save(any())).thenAnswer(invocation -> {
            FenceValidationEvent event = invocation.getArgument(0);
            event.setId(EVENT_ID);
            return event;
        });
        OffsetDateTime occurredAt = OffsetDateTime.ofInstant(
                Instant.parse("2026-11-27T06:00:00Z"), ZoneOffset.UTC);

        FenceValidationEventDto dto = service.register(
                FARM_ID,
                SESSION_ID,
                new RegisterFenceValidationEventRequest(
                        ValidationEventKind.EXIT, LIVESTOCK_ID, occurredAt, "round 7"),
                99L);

        assertThat(dto.kind()).isEqualTo("EXIT");
        assertThat(dto.outcome()).isEqualTo("PENDING");
        assertThat(dto.occurredAt()).isEqualTo(occurredAt);
        assertThat(dto.windowEndAt()).isEqualTo(occurredAt.plusSeconds(TIMEOUT_SECONDS));
        assertThat(dto.expectedAlertType()).isEqualTo("FENCE_BREACH");
        assertThat(dto.livestockId()).isEqualTo(LIVESTOCK_ID);
    }

    @Test
    void returnRegistrationHasNoExpectedAlertTypeOrFence() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(runningSession()));
        when(eventRepository.save(any())).thenAnswer(invocation -> {
            FenceValidationEvent event = invocation.getArgument(0);
            event.setId(EVENT_ID);
            return event;
        });
        OffsetDateTime occurredAt = OffsetDateTime.ofInstant(
                Instant.parse("2026-11-27T06:02:00Z"), ZoneOffset.UTC);

        service.register(
                FARM_ID,
                SESSION_ID,
                new RegisterFenceValidationEventRequest(
                        ValidationEventKind.RETURN, LIVESTOCK_ID, occurredAt, null),
                99L);

        verify(eventRepository).save(org.mockito.ArgumentMatchers.argThat(event ->
                event.getExpectedAlertType() == null
                        && event.getExpectedFenceId() == null
                        && event.getWindowEndAt().equals(occurredAt.plusSeconds(TIMEOUT_SECONDS).toInstant())
                        && event.getCreatedBy().equals(99L)));
    }

    @Test
    void omittedOccurredAtDefaultsToNow() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(runningSession()));
        when(eventRepository.save(any())).thenAnswer(invocation -> {
            FenceValidationEvent event = invocation.getArgument(0);
            event.setId(EVENT_ID);
            return event;
        });

        FenceValidationEventDto dto = service.register(
                FARM_ID,
                SESSION_ID,
                new RegisterFenceValidationEventRequest(
                        ValidationEventKind.EXIT, LIVESTOCK_ID, null, null),
                99L);

        assertThat(dto.occurredAt()).isNotNull();
        assertThat(dto.windowEndAt()).isEqualTo(dto.occurredAt().plusSeconds(TIMEOUT_SECONDS));
    }

    @Test
    void registrationIsOnlyAllowedWhileRunning() {
        FenceValidationSession session = runningSession();
        session.setStatus(ValidationSessionStatus.NATURAL);
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.register(
                FARM_ID, SESSION_ID,
                new RegisterFenceValidationEventRequest(
                        ValidationEventKind.EXIT, LIVESTOCK_ID, null, null), 99L))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.FENCE_VALIDATION_ILLEGAL_STATE));
    }

    @Test
    void registrationRejectsMissingFieldsAndNonParticipants() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(runningSession()));

        assertThatThrownBy(() -> service.register(
                FARM_ID, SESSION_ID,
                new RegisterFenceValidationEventRequest(null, LIVESTOCK_ID, null, null), 99L))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.register(
                FARM_ID, SESSION_ID,
                new RegisterFenceValidationEventRequest(
                        ValidationEventKind.EXIT, 9999L, null, null), 99L))
                .isInstanceOf(ApiException.class);
        verify(eventRepository, never()).save(any());
    }

    @Test
    void registrationRejectsAFutureObservation() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(runningSession()));

        OffsetDateTime farFuture = OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(300);

        assertThatThrownBy(() -> service.register(
                FARM_ID, SESSION_ID,
                new RegisterFenceValidationEventRequest(
                        ValidationEventKind.EXIT, LIVESTOCK_ID, farFuture, null), 99L))
                .isInstanceOf(ApiException.class)
                .extracting("message")
                .isEqualTo("error.fenceValidation.eventInFuture");
        verify(eventRepository, never()).save(any());
    }

    @Test
    void workerMayVoidAPendingEvent() {
        FenceValidationEvent pending = event(ValidationOutcome.PENDING);
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(runningSession()));
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(pending));
        when(eventRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        FenceValidationEventDto dto = service.voidEvent(
                FARM_ID, SESSION_ID, EVENT_ID, "operator error", false);

        assertThat(dto.outcome()).isEqualTo("VOID");
        assertThat(dto.voidReason()).isEqualTo("operator error");
    }

    @Test
    void onlyOwnerOrAdminMayVoidAHit() {
        FenceValidationEvent hit = event(ValidationOutcome.HIT);
        hit.setMatchedAlertId(31L);
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(runningSession()));
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(hit));

        assertThatThrownBy(() -> service.voidEvent(
                FARM_ID, SESSION_ID, EVENT_ID, "wrong pairing", false))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.AUTH_FORBIDDEN));

        when(eventRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        FenceValidationEventDto dto = service.voidEvent(
                FARM_ID, SESSION_ID, EVENT_ID, "wrong pairing", true);
        assertThat(dto.outcome()).isEqualTo("VOID");
        // The voided round keeps its alert link but no longer counts because
        // every metric query filters on outcome (spec §5.3).
        assertThat(dto.matchedAlertId()).isEqualTo(31L);
    }

    @Test
    void alreadyVoidedEventCannotBeVoidedAgain() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(runningSession()));
        when(eventRepository.findById(EVENT_ID))
                .thenReturn(Optional.of(event(ValidationOutcome.VOID)));

        assertThatThrownBy(() -> service.voidEvent(
                FARM_ID, SESSION_ID, EVENT_ID, "again", true))
                .isInstanceOf(ApiException.class)
                .extracting("message")
                .isEqualTo("error.fenceValidation.eventAlreadyVoided");
    }

    @Test
    void voidingRequiresAReason() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(runningSession()));
        when(eventRepository.findById(EVENT_ID))
                .thenReturn(Optional.of(event(ValidationOutcome.MISS)));

        assertThatThrownBy(() -> service.voidEvent(
                FARM_ID, SESSION_ID, EVENT_ID, "  ", true))
                .isInstanceOf(ApiException.class)
                .extracting("message")
                .isEqualTo("error.fenceValidation.voidReasonRequired");
    }

    @Test
    void voidingAnEventOfAnotherSessionIsNotFound() {
        FenceValidationEvent other = event(ValidationOutcome.PENDING);
        other.setSessionId(999L);
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(runningSession()));
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.voidEvent(
                FARM_ID, SESSION_ID, EVENT_ID, "nope", true))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
    }

    @Test
    void l3ReviewAppliesToAMiss() {
        FenceValidationEvent miss = event(ValidationOutcome.MISS);
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(runningSession()));
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(miss));
        when(eventRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        FenceValidationEventDto dto = service.reviewL3(
                FARM_ID, SESSION_ID, EVENT_ID,
                new L3ReviewRequest("data_gap", "collar offline for 20 min"));

        assertThat(dto.l3Verdict()).isEqualTo("DATA_GAP");
        assertThat(dto.l3Note()).isEqualTo("collar offline for 20 min");
    }

    @Test
    void l3ReviewRejectsNonMissAndUnknownVerdict() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.of(runningSession()));
        when(eventRepository.findById(EVENT_ID))
                .thenReturn(Optional.of(event(ValidationOutcome.HIT)));

        assertThatThrownBy(() -> service.reviewL3(
                FARM_ID, SESSION_ID, EVENT_ID,
                new L3ReviewRequest("ALGORITHM", null)))
                .isInstanceOf(ApiException.class)
                .extracting("message")
                .isEqualTo("error.fenceValidation.l3ReviewNotMiss");

        FenceValidationEvent miss = event(ValidationOutcome.MISS);
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(miss));
        assertThatThrownBy(() -> service.reviewL3(
                FARM_ID, SESSION_ID, EVENT_ID,
                new L3ReviewRequest("MAYBE", null)))
                .isInstanceOf(ApiException.class)
                .extracting("message")
                .isEqualTo("error.fenceValidation.l3VerdictInvalid");
    }

    @Test
    void unknownSessionFailsBeforeAnyEventLookup() {
        when(sessionRepository.findByIdAndFarmId(SESSION_ID, FARM_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.voidEvent(
                FARM_ID, SESSION_ID, EVENT_ID, "x", true))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
        verifyNoInteractions(eventRepository);
    }

    // ── fixtures ─────────────────────────────────────────────────────────────

    private FenceValidationSession runningSession() {
        FenceValidationSession session = new FenceValidationSession();
        session.setId(SESSION_ID);
        session.setFarmId(FARM_ID);
        session.setSiteFenceId(SITE_FENCE_ID);
        session.setStatus(ValidationSessionStatus.RUNNING);
        session.setAlertTimeoutSeconds(TIMEOUT_SECONDS);
        session.setParticipantLivestockIds(List.of(LIVESTOCK_ID));
        return session;
    }

    private FenceValidationEvent event(ValidationOutcome outcome) {
        FenceValidationEvent event = new FenceValidationEvent();
        event.setId(EVENT_ID);
        event.setSessionId(SESSION_ID);
        event.setLivestockId(LIVESTOCK_ID);
        event.setKind(ValidationEventKind.EXIT);
        event.setOccurredAt(Instant.parse("2026-11-27T06:00:00Z"));
        event.setWindowEndAt(Instant.parse("2026-11-27T06:01:30Z"));
        event.setOutcome(outcome);
        return event;
    }
}
