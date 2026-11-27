package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.service.FenceValidationPairingService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationEventRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Pairing transaction rules (spec §6.3): attribution, NATURAL attribution-only,
 * duplicate suppression, window boundaries, and the conditional-update race.
 */
@ExtendWith(MockitoExtension.class)
class FenceValidationPairingServiceTest {

    private static final Long FARM_ID = 7L;
    private static final Long SESSION_ID = 21L;
    private static final Long SITE_FENCE_ID = 11L;
    private static final Long ALERT_ID = 31L;
    private static final Long EVENT_ID = 41L;
    private static final Long LIVESTOCK_ID = 2101L;
    private static final Instant T0 = Instant.parse("2026-11-27T06:00:00Z");
    private static final int TIMEOUT_SECONDS = 90;

    @Mock
    private AlertRepository alertRepository;
    @Mock
    private FenceValidationSessionRepository sessionRepository;
    @Mock
    private FenceValidationEventRepository eventRepository;

    private FenceValidationPairingService service;

    @BeforeEach
    void setUp() {
        service = new FenceValidationPairingService(
                alertRepository, sessionRepository, eventRepository);
    }

    // ── attribution ──────────────────────────────────────────────────────────

    @Test
    void naturalSessionAttributesTheAlertWithoutPairing() {
        Alert alert = ruleAlert(AlertType.FENCE_BREACH, T0.plusSeconds(30));
        stubLoad(alert, session(ValidationSessionStatus.NATURAL));

        assertThat(service.attributeAndPair(ALERT_ID, SESSION_ID)).isFalse();

        assertThat(alert.getValidationSessionId()).isEqualTo(SESSION_ID);
        verify(alertRepository).save(alert);
        verify(eventRepository, never()).findBySessionIdAndOutcome(anyLong(), any());
        verify(eventRepository, never()).findPendingExitCovering(anyLong(), anyLong(), any());
        verify(eventRepository, never()).markHitIfPending(anyLong(), anyLong(), any(), anyInt());
    }

    @Test
    void runningSessionAttributesEvenWhenNoGroundTruthExists() {
        Alert alert = ruleAlert(AlertType.FENCE_BREACH, T0.plusSeconds(30));
        stubLoad(alert, session(ValidationSessionStatus.RUNNING));
        when(eventRepository.findPendingExitCovering(SESSION_ID, LIVESTOCK_ID, alert.getCreatedAt()))
                .thenReturn(Optional.empty());

        assertThat(service.attributeAndPair(ALERT_ID, SESSION_ID)).isFalse();

        assertThat(alert.getValidationSessionId()).isEqualTo(SESSION_ID);
        verify(alertRepository).save(alert);
        verify(eventRepository, never()).markHitIfPending(anyLong(), anyLong(), any(), anyInt());
    }

    // ── window boundaries ────────────────────────────────────────────────────

    @Test
    void alertExactlyAtWindowStartPairs() {
        Alert alert = ruleAlert(AlertType.FENCE_BREACH, T0);
        stubLoad(alert, session(ValidationSessionStatus.RUNNING));
        when(eventRepository.findPendingExitCovering(SESSION_ID, LIVESTOCK_ID, alert.getCreatedAt()))
                .thenReturn(Optional.of(pendingExit()));
        when(eventRepository.markHitIfPending(eq(EVENT_ID), eq(ALERT_ID), any(), eq(0)))
                .thenReturn(1);

        assertThat(service.attributeAndPair(ALERT_ID, SESSION_ID)).isTrue();

        verify(eventRepository).markHitIfPending(eq(EVENT_ID), eq(ALERT_ID), any(), eq(0));
    }

    @Test
    void alertExactlyAtWindowEndPairs() {
        Alert alert = ruleAlert(AlertType.FENCE_BREACH, T0.plusSeconds(TIMEOUT_SECONDS));
        stubLoad(alert, session(ValidationSessionStatus.RUNNING));
        when(eventRepository.findPendingExitCovering(SESSION_ID, LIVESTOCK_ID, alert.getCreatedAt()))
                .thenReturn(Optional.of(pendingExit()));
        when(eventRepository.markHitIfPending(
                eq(EVENT_ID), eq(ALERT_ID), any(), eq(TIMEOUT_SECONDS))).thenReturn(1);

        assertThat(service.attributeAndPair(ALERT_ID, SESSION_ID)).isTrue();

        verify(eventRepository).markHitIfPending(
                eq(EVENT_ID), eq(ALERT_ID), any(), eq(TIMEOUT_SECONDS));
    }

    @Test
    void alertOneSecondBeforeTheWindowIsNotPaired() {
        Alert alert = ruleAlert(AlertType.FENCE_BREACH, T0.minusSeconds(1));
        stubLoad(alert, session(ValidationSessionStatus.RUNNING));
        // Window filtering lives in the repository query, which returns no covering event here.
        when(eventRepository.findPendingExitCovering(SESSION_ID, LIVESTOCK_ID, alert.getCreatedAt()))
                .thenReturn(Optional.empty());

        assertThat(service.attributeAndPair(ALERT_ID, SESSION_ID)).isFalse();

        verify(alertRepository).save(alert);
        verify(eventRepository, never()).markHitIfPending(anyLong(), anyLong(), any(), anyInt());
    }

    @Test
    void alertOneSecondAfterTheWindowIsNotPaired() {
        Alert alert = ruleAlert(
                AlertType.FENCE_BREACH, T0.plusSeconds(TIMEOUT_SECONDS + 1));
        stubLoad(alert, session(ValidationSessionStatus.RUNNING));
        when(eventRepository.findPendingExitCovering(SESSION_ID, LIVESTOCK_ID, alert.getCreatedAt()))
                .thenReturn(Optional.empty());

        assertThat(service.attributeAndPair(ALERT_ID, SESSION_ID)).isFalse();

        verify(eventRepository, never()).markHitIfPending(anyLong(), anyLong(), any(), anyInt());
    }

    @Test
    void theAlertTimeSelectsTheCoveringGroundTruthEvent() {
        Alert alert = ruleAlert(AlertType.FENCE_BREACH, T0.plusSeconds(45));
        stubLoad(alert, session(ValidationSessionStatus.RUNNING));
        when(eventRepository.findPendingExitCovering(SESSION_ID, LIVESTOCK_ID, alert.getCreatedAt()))
                .thenReturn(Optional.of(pendingExit()));
        when(eventRepository.markHitIfPending(eq(EVENT_ID), eq(ALERT_ID), any(), eq(45)))
                .thenReturn(1);

        assertThat(service.attributeAndPair(ALERT_ID, SESSION_ID)).isTrue();

        // A stale "latest pending" lookup would have grabbed a later EXIT and missed this alert.
        verify(eventRepository).findPendingExitCovering(SESSION_ID, LIVESTOCK_ID, alert.getCreatedAt());
    }

    // ── duplicate suppression ────────────────────────────────────────────────

    @Test
    void alertInsideAnAlreadyHitWindowIsADuplicateAndNotPaired() {
        Alert alert = ruleAlert(AlertType.FENCE_BREACH, T0.plusSeconds(60));
        stubLoad(alert, session(ValidationSessionStatus.RUNNING));
        FenceValidationEvent hit = pendingExit();
        hit.setOutcome(ValidationOutcome.HIT);
        when(eventRepository.findBySessionIdAndOutcome(SESSION_ID, ValidationOutcome.HIT))
                .thenReturn(List.of(hit));

        assertThat(service.attributeAndPair(ALERT_ID, SESSION_ID)).isFalse();

        assertThat(alert.getValidationSessionId()).isEqualTo(SESSION_ID);
        verify(eventRepository, never()).findPendingExitCovering(anyLong(), anyLong(), any());
        verify(eventRepository, never()).markHitIfPending(anyLong(), anyLong(), any(), anyInt());
    }

    @Test
    void hitOfAnotherLivestockDoesNotSuppressThisAlert() {
        Alert alert = ruleAlert(AlertType.FENCE_APPROACH, T0.plusSeconds(10));
        stubLoad(alert, session(ValidationSessionStatus.RUNNING));
        FenceValidationEvent otherHit = pendingExit();
        otherHit.setId(99L);
        otherHit.setLivestockId(9999L);
        otherHit.setOutcome(ValidationOutcome.HIT);
        when(eventRepository.findBySessionIdAndOutcome(SESSION_ID, ValidationOutcome.HIT))
                .thenReturn(List.of(otherHit));
        when(eventRepository.findPendingExitCovering(SESSION_ID, LIVESTOCK_ID, alert.getCreatedAt()))
                .thenReturn(Optional.of(pendingExit()));
        when(eventRepository.markHitIfPending(eq(EVENT_ID), eq(ALERT_ID), any(), eq(10)))
                .thenReturn(1);

        assertThat(service.attributeAndPair(ALERT_ID, SESSION_ID)).isTrue();
    }

    // ── concurrency ──────────────────────────────────────────────────────────

    @Test
    void losingTheConditionalUpdateLeavesTheEventClaimedByTheWinner() {
        Alert loser = ruleAlert(AlertType.FENCE_BREACH, T0.plusSeconds(20));
        stubLoad(loser, session(ValidationSessionStatus.RUNNING));
        when(eventRepository.findPendingExitCovering(SESSION_ID, LIVESTOCK_ID, loser.getCreatedAt()))
                .thenReturn(Optional.of(pendingExit()));
        // The first matcher already moved the event to HIT.
        when(eventRepository.markHitIfPending(eq(EVENT_ID), eq(ALERT_ID), any(), anyInt()))
                .thenReturn(0);

        assertThat(service.attributeAndPair(ALERT_ID, SESSION_ID)).isFalse();

        verify(eventRepository).markHitIfPending(eq(EVENT_ID), eq(ALERT_ID), any(), eq(20));
    }

    // ── guards ───────────────────────────────────────────────────────────────

    @Test
    void missingAlertOrSessionIsANoOp() {
        when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.empty());

        assertThat(service.attributeAndPair(ALERT_ID, SESSION_ID)).isFalse();

        verifyNoInteractions(sessionRepository, eventRepository);
    }

    @Test
    void completedSessionIsNeverTouched() {
        Alert alert = ruleAlert(AlertType.FENCE_BREACH, T0.plusSeconds(30));
        stubLoad(alert, session(ValidationSessionStatus.COMPLETED));

        assertThat(service.attributeAndPair(ALERT_ID, SESSION_ID)).isFalse();

        assertThat(alert.getValidationSessionId()).isNull();
        verify(alertRepository, never()).save(any());
    }

    @Test
    void alertFromAnotherFenceIsIgnored() {
        Alert alert = ruleAlert(AlertType.FENCE_BREACH, T0.plusSeconds(30));
        alert.setFenceId(999L);
        stubLoad(alert, session(ValidationSessionStatus.RUNNING));

        assertThat(service.attributeAndPair(ALERT_ID, SESSION_ID)).isFalse();

        assertThat(alert.getValidationSessionId()).isNull();
        verify(alertRepository, never()).save(any());
    }

    @Test
    void alertOfNonParticipantLivestockIsIgnored() {
        Alert alert = ruleAlert(AlertType.FENCE_BREACH, T0.plusSeconds(30));
        alert.setLivestockId(9999L);
        stubLoad(alert, session(ValidationSessionStatus.RUNNING));

        assertThat(service.attributeAndPair(ALERT_ID, SESSION_ID)).isFalse();

        assertThat(alert.getValidationSessionId()).isNull();
        verify(alertRepository, never()).save(any());
    }

    // ── fixtures ─────────────────────────────────────────────────────────────

    private void stubLoad(Alert alert, FenceValidationSession session) {
        when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.of(alert));
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(session));
    }

    private Alert ruleAlert(AlertType type, Instant createdAt) {
        Alert alert = new Alert();
        alert.setId(ALERT_ID);
        alert.setFarmId(FARM_ID);
        alert.setLivestockId(LIVESTOCK_ID);
        alert.setFenceId(SITE_FENCE_ID);
        alert.setType(type);
        alert.setSource("RULE");
        alert.setCreatedAt(createdAt);
        return alert;
    }

    private FenceValidationSession session(ValidationSessionStatus status) {
        FenceValidationSession session = new FenceValidationSession();
        session.setId(SESSION_ID);
        session.setFarmId(FARM_ID);
        session.setSiteFenceId(SITE_FENCE_ID);
        session.setStatus(status);
        session.setAlertTimeoutSeconds(TIMEOUT_SECONDS);
        session.setParticipantLivestockIds(List.of(LIVESTOCK_ID));
        return session;
    }

    private FenceValidationEvent pendingExit() {
        FenceValidationEvent event = new FenceValidationEvent();
        event.setId(EVENT_ID);
        event.setSessionId(SESSION_ID);
        event.setLivestockId(LIVESTOCK_ID);
        event.setKind(ValidationEventKind.EXIT);
        event.setOccurredAt(T0);
        event.setWindowEndAt(T0.plusSeconds(TIMEOUT_SECONDS));
        event.setOutcome(ValidationOutcome.PENDING);
        return event;
    }
}
