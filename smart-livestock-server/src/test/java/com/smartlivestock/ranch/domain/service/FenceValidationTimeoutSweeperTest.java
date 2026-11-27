package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.L3Verdict;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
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
 * Timeout judging (spec §6.4 / §6.5): expired PENDING events become MISS,
 * structural misses get STRUCTURAL_MISS, a lost conditional update is not
 * counted, and one round never exceeds 200 events (spec §9).
 */
@ExtendWith(MockitoExtension.class)
class FenceValidationTimeoutSweeperTest {

    private static final Long SESSION_ID = 21L;
    private static final Long EVENT_ID = 41L;
    private static final Long LIVESTOCK_ID = 2101L;
    private static final Instant T0 = Instant.parse("2026-11-27T06:00:00Z");

    @Mock
    private FenceValidationEventRepository eventRepository;
    @Mock
    private FenceValidationSessionRepository sessionRepository;
    @Mock
    private StructuralMissDetector structuralMissDetector;

    private FenceValidationTimeoutSweeper sweeper;

    @BeforeEach
    void setUp() {
        sweeper = new FenceValidationTimeoutSweeper(
                eventRepository, sessionRepository, structuralMissDetector);
    }

    @Test
    void expiredPendingEventBecomesAnAlgorithmMiss() {
        FenceValidationEvent event = pendingEvent();
        when(eventRepository.findTimedOutPending(any(), eq(10))).thenReturn(List.of(event));
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(session()));
        when(structuralMissDetector.isStructuralMiss(any(), any())).thenReturn(false);
        when(eventRepository.markMissIfPending(EVENT_ID, L3Verdict.NONE, null)).thenReturn(1);

        assertThat(sweeper.sweep(10)).isEqualTo(1);

        verify(eventRepository).markMissIfPending(EVENT_ID, L3Verdict.NONE, null);
    }

    @Test
    void animalInsideAnotherFenceBecomesAStructuralMiss() {
        FenceValidationEvent event = pendingEvent();
        when(eventRepository.findTimedOutPending(any(), eq(10))).thenReturn(List.of(event));
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(session()));
        when(structuralMissDetector.isStructuralMiss(any(), any())).thenReturn(true);
        when(eventRepository.markMissIfPending(EVENT_ID, L3Verdict.STRUCTURAL_MISS, null))
                .thenReturn(1);

        assertThat(sweeper.sweep(10)).isEqualTo(1);

        verify(eventRepository).markMissIfPending(EVENT_ID, L3Verdict.STRUCTURAL_MISS, null);
    }

    @Test
    void oneRoundIsCappedAtTwoHundredEvents() {
        when(eventRepository.findTimedOutPending(any(), anyInt())).thenReturn(List.of());

        sweeper.sweep(5_000);

        verify(eventRepository).findTimedOutPending(any(), eq(200));
    }

    @Test
    void nonPositiveLimitStillScansOneRow() {
        when(eventRepository.findTimedOutPending(any(), anyInt())).thenReturn(List.of());

        sweeper.sweep(0);

        verify(eventRepository).findTimedOutPending(any(), eq(1));
    }

    @Test
    void raceLostToAPairingMatcherIsNotCounted() {
        FenceValidationEvent event = pendingEvent();
        when(eventRepository.findTimedOutPending(any(), eq(10))).thenReturn(List.of(event));
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(session()));
        when(eventRepository.markMissIfPending(EVENT_ID, L3Verdict.NONE, null)).thenReturn(0);

        assertThat(sweeper.sweep(10)).isZero();
    }

    @Test
    void missingSessionSkipsTheEvent() {
        when(eventRepository.findTimedOutPending(any(), eq(10)))
                .thenReturn(List.of(pendingEvent()));
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.empty());

        assertThat(sweeper.sweep(10)).isZero();

        verify(eventRepository, never()).markMissIfPending(anyLong(), any(), any());
    }

    @Test
    void emptyRoundDoesNotLoadSessions() {
        when(eventRepository.findTimedOutPending(any(), anyInt())).thenReturn(List.of());

        assertThat(sweeper.sweep(200)).isZero();

        verifyNoInteractions(sessionRepository, structuralMissDetector);
    }

    @Test
    void sessionScopedSweepUsesTheSessionQuery() {
        when(eventRepository.findTimedOutPendingBySession(eq(SESSION_ID), any()))
                .thenReturn(List.of());

        assertThat(sweeper.sweepSession(SESSION_ID)).isZero();

        verify(eventRepository).findTimedOutPendingBySession(eq(SESSION_ID), any());
        verify(eventRepository, never()).findTimedOutPending(any(), anyInt());
    }

    @Test
    void nullSessionIdIsANoOp() {
        assertThat(sweeper.sweepSession(null)).isZero();

        verifyNoInteractions(eventRepository, sessionRepository, structuralMissDetector);
    }

    // ── fixtures ─────────────────────────────────────────────────────────────

    private FenceValidationEvent pendingEvent() {
        FenceValidationEvent event = new FenceValidationEvent();
        event.setId(EVENT_ID);
        event.setSessionId(SESSION_ID);
        event.setLivestockId(LIVESTOCK_ID);
        event.setKind(ValidationEventKind.EXIT);
        event.setOccurredAt(T0);
        event.setWindowEndAt(T0.plusSeconds(90));
        event.setOutcome(ValidationOutcome.PENDING);
        return event;
    }

    private FenceValidationSession session() {
        FenceValidationSession session = new FenceValidationSession();
        session.setId(SESSION_ID);
        session.setStatus(ValidationSessionStatus.RUNNING);
        session.setSiteFenceId(11L);
        session.setFarmId(7L);
        return session;
    }
}
