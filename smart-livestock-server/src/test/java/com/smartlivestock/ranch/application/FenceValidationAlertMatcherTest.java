package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.service.FenceValidationAlertMatcher;
import com.smartlivestock.ranch.application.service.FenceValidationPairingService;
import com.smartlivestock.ranch.application.signal.AlertCreatedEvent;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Alert-created listener filters (spec §6.3): only RULE-sourced fence alerts
 * for the active session's site fence and participant livestock are handed to
 * the pairing transaction. DATAGEN/AI alerts never enter validation metrics.
 */
@ExtendWith(MockitoExtension.class)
class FenceValidationAlertMatcherTest {

    private static final Long FARM_ID = 7L;
    private static final Long SESSION_ID = 21L;
    private static final Long SITE_FENCE_ID = 11L;
    private static final Long ALERT_ID = 31L;
    private static final Long LIVESTOCK_ID = 2101L;

    @Mock
    private AlertRepository alertRepository;
    @Mock
    private FenceValidationSessionRepository sessionRepository;
    @Mock
    private FenceValidationPairingService pairingService;

    private FenceValidationAlertMatcher matcher;

    @BeforeEach
    void setUp() {
        matcher = new FenceValidationAlertMatcher(
                alertRepository, sessionRepository, pairingService);
    }

    @Test
    void ruleFenceBreachOfParticipantIsHandedToThePairingTransaction() {
        stub(ruleAlert(AlertType.FENCE_BREACH), activeSession(ValidationSessionStatus.RUNNING));

        matcher.onAlertCreated(new AlertCreatedEvent(FARM_ID, ALERT_ID));

        verify(pairingService).attributeAndPair(ALERT_ID, SESSION_ID);
    }

    @Test
    void ruleFenceApproachIsAlsoACandidate() {
        stub(ruleAlert(AlertType.FENCE_APPROACH), activeSession(ValidationSessionStatus.RUNNING));

        matcher.onAlertCreated(new AlertCreatedEvent(FARM_ID, ALERT_ID));

        verify(pairingService).attributeAndPair(ALERT_ID, SESSION_ID);
    }

    @Test
    void naturalSessionStillAttributes() {
        stub(ruleAlert(AlertType.FENCE_BREACH), activeSession(ValidationSessionStatus.NATURAL));

        matcher.onAlertCreated(new AlertCreatedEvent(FARM_ID, ALERT_ID));

        verify(pairingService).attributeAndPair(ALERT_ID, SESSION_ID);
    }

    @Test
    void datagenAlertIsIgnored() {
        Alert alert = ruleAlert(AlertType.FENCE_BREACH);
        alert.setSource("DATAGEN");
        when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.of(alert));

        matcher.onAlertCreated(new AlertCreatedEvent(FARM_ID, ALERT_ID));

        verifyNoInteractions(sessionRepository, pairingService);
    }

    @Test
    void nonFenceAlertTypeIsIgnored() {
        when(alertRepository.findById(ALERT_ID))
                .thenReturn(Optional.of(ruleAlert(AlertType.TEMPERATURE_ABNORMAL)));

        matcher.onAlertCreated(new AlertCreatedEvent(FARM_ID, ALERT_ID));

        verifyNoInteractions(sessionRepository, pairingService);
    }

    @Test
    void noActiveSessionMeansNothingToAttribute() {
        when(alertRepository.findById(ALERT_ID))
                .thenReturn(Optional.of(ruleAlert(AlertType.FENCE_BREACH)));
        when(sessionRepository.findActiveByFarmId(FARM_ID)).thenReturn(Optional.empty());

        matcher.onAlertCreated(new AlertCreatedEvent(FARM_ID, ALERT_ID));

        verifyNoInteractions(pairingService);
    }

    @Test
    void alertFromAnotherFenceIsIgnored() {
        Alert alert = ruleAlert(AlertType.FENCE_BREACH);
        alert.setFenceId(999L);
        stub(alert, activeSession(ValidationSessionStatus.RUNNING));

        matcher.onAlertCreated(new AlertCreatedEvent(FARM_ID, ALERT_ID));

        verifyNoInteractions(pairingService);
    }

    @Test
    void alertOfNonParticipantLivestockIsIgnored() {
        Alert alert = ruleAlert(AlertType.FENCE_BREACH);
        alert.setLivestockId(9999L);
        stub(alert, activeSession(ValidationSessionStatus.RUNNING));

        matcher.onAlertCreated(new AlertCreatedEvent(FARM_ID, ALERT_ID));

        verifyNoInteractions(pairingService);
    }

    @Test
    void missingAlertIsANoOp() {
        when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.empty());

        matcher.onAlertCreated(new AlertCreatedEvent(FARM_ID, ALERT_ID));

        verifyNoInteractions(sessionRepository, pairingService);
    }

    @Test
    void nullEventOrIdsNeverTouchTheDatabase() {
        matcher.onAlertCreated(null);
        matcher.onAlertCreated(new AlertCreatedEvent(null, ALERT_ID));
        matcher.onAlertCreated(new AlertCreatedEvent(FARM_ID, null));

        verifyNoInteractions(alertRepository, sessionRepository, pairingService);
    }

    @Test
    void pairingFailureNeverPropagatesToThePublisher() {
        stub(ruleAlert(AlertType.FENCE_BREACH), activeSession(ValidationSessionStatus.RUNNING));
        doThrow(new IllegalStateException("db down"))
                .when(pairingService).attributeAndPair(anyLong(), anyLong());

        assertThatCode(() -> matcher.onAlertCreated(new AlertCreatedEvent(FARM_ID, ALERT_ID)))
                .doesNotThrowAnyException();
    }

    // ── fixtures ─────────────────────────────────────────────────────────────

    private void stub(Alert alert, FenceValidationSession session) {
        when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.of(alert));
        when(sessionRepository.findActiveByFarmId(FARM_ID)).thenReturn(Optional.of(session));
    }

    private Alert ruleAlert(AlertType type) {
        Alert alert = new Alert();
        alert.setId(ALERT_ID);
        alert.setFarmId(FARM_ID);
        alert.setLivestockId(LIVESTOCK_ID);
        alert.setFenceId(SITE_FENCE_ID);
        alert.setType(type);
        alert.setSource("RULE");
        alert.setCreatedAt(Instant.parse("2026-11-27T06:00:30Z"));
        return alert;
    }

    private FenceValidationSession activeSession(ValidationSessionStatus status) {
        FenceValidationSession session = new FenceValidationSession();
        session.setId(SESSION_ID);
        session.setFarmId(FARM_ID);
        session.setSiteFenceId(SITE_FENCE_ID);
        session.setStatus(status);
        session.setAlertTimeoutSeconds(90);
        session.setParticipantLivestockIds(List.of(LIVESTOCK_ID));
        return session;
    }
}
