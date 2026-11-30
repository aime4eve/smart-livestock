package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.application.signal.AlertCreatedEvent;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Objects;

/**
 * Listener that attributes freshly created rule alerts to the farm's active
 * fence-validation session and, during RUNNING, pairs them with the pending
 * EXIT event (spec §6.3).
 *
 * <p>The event carries only {@code farmId}/{@code alertId}, so the alert is
 * reloaded here. All filtering happens before any write, which keeps the
 * remaining code paths untouched: the detector and
 * {@code GpsLogEventConsumer} keep owning detection; this listener only
 * observes the committed result.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FenceValidationAlertMatcher {

    /** Only rule-generated alerts participate in validation metrics. */
    private static final String SOURCE_RULE = "RULE";

    private final AlertRepository alertRepository;
    private final FenceValidationSessionRepository sessionRepository;
    private final FenceValidationPairingService pairingService;

    /**
     * {@code fallbackExecution = true} keeps the listener working when the
     * publisher ran without a transaction (for example the GPS consumer's
     * tests); in production the alert is already committed.
     */
    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT,
            fallbackExecution = true)
    public void onAlertCreated(AlertCreatedEvent event) {
        if (event == null || event.alertId() == null || event.farmId() == null) {
            return;
        }
        try {
            handle(event);
        } catch (Exception e) {
            // A validation bookkeeping failure must never break alert delivery
            // or the GPS consumer's post-commit path.
            log.warn("Fence validation matcher failed for alert {}: {}",
                    event.alertId(), e.getMessage(), e);
        }
    }

    private void handle(AlertCreatedEvent event) {
        Alert alert = alertRepository.findById(event.alertId()).orElse(null);
        if (alert == null) {
            return;
        }
        if (!SOURCE_RULE.equals(alert.getSource())) {
            return;
        }
        AlertType type = alert.getType();
        if (type != AlertType.FENCE_BREACH && type != AlertType.FENCE_APPROACH) {
            return;
        }
        FenceValidationSession session =
                sessionRepository.findActiveByFarmId(event.farmId()).orElse(null);
        if (session == null) {
            return;
        }
        if (!Objects.equals(alert.getFenceId(), session.getSiteFenceId())) {
            return;
        }
        if (session.getParticipantLivestockIds() == null
                || !session.getParticipantLivestockIds().contains(alert.getLivestockId())) {
            return;
        }
        pairingService.attributeAndPair(alert.getId(), session.getId());
    }
}
