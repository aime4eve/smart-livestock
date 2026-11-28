package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationEventRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Attribution and pairing transaction for one rule alert (spec §6.3).
 *
 * <p>This is a separate bean on purpose: {@link FenceValidationAlertMatcher}
 * runs in the AFTER_COMMIT phase where no transaction is active, so the
 * writes must start a fresh {@code REQUIRES_NEW} transaction — a plain
 * method call on the same bean would bypass the proxy and silently lose the
 * writes.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FenceValidationPairingService {

    private final AlertRepository alertRepository;
    private final FenceValidationSessionRepository sessionRepository;
    private final FenceValidationEventRepository eventRepository;

    /**
     * Attribute the alert to its session and, for RUNNING sessions, claim the
     * matching pending EXIT. All validation repeated here is cheap and keeps
     * the contract enforced even when the caller is not the listener.
     *
     * @return {@code true} when this call actually paired the alert
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean attributeAndPair(Long alertId, Long sessionId) {
        if (alertId == null || sessionId == null) {
            return false;
        }
        Alert alert = alertRepository.findById(alertId).orElse(null);
        if (alert == null) {
            return false;
        }
        FenceValidationSession session = sessionRepository.findById(sessionId).orElse(null);
        if (session == null) {
            return false;
        }
        ValidationSessionStatus status = session.getStatus();
        if (status != ValidationSessionStatus.RUNNING && status != ValidationSessionStatus.NATURAL) {
            return false;
        }
        if (!Objects.equals(alert.getFenceId(), session.getSiteFenceId())) {
            return false;
        }
        if (session.getParticipantLivestockIds() == null
                || !session.getParticipantLivestockIds().contains(alert.getLivestockId())) {
            return false;
        }

        // Attribution first (spec §6.3): the alert belongs to the session even
        // when it is a duplicate or fires without any pending ground truth.
        alert.setValidationSessionId(session.getId());
        alertRepository.save(alert);

        if (status == ValidationSessionStatus.NATURAL) {
            log.debug("Alert {} attributed to NATURAL session {} (no pairing)", alertId, sessionId);
            return false;
        }
        Instant alertTime = alert.getCreatedAt();
        if (alertTime == null) {
            return false;
        }
        if (alreadyHitInWindow(session.getId(), alert.getLivestockId(), alertTime)) {
            log.debug("Alert {} is a duplicate inside an already-hit window of session {}",
                    alertId, sessionId);
            return false;
        }
        FenceValidationEvent target = eventRepository
                .findPendingExitCovering(session.getId(), alert.getLivestockId(), alertTime)
                .orElse(null);
        if (target == null) {
            // Spontaneous rule alert: no ground truth to pair, counted as a
            // controlled false-alarm candidate by the report.
            return false;
        }
        long latency = Duration.between(target.getOccurredAt(), alertTime).getSeconds();
        int updated = eventRepository.markHitIfPending(
                target.getId(), alert.getId(), Instant.now(), (int) Math.max(0L, latency));
        if (updated == 0) {
            log.debug("Alert {} lost the race for event {} (already claimed)",
                    alertId, target.getId());
            return false;
        }
        log.info("Alert {} paired with event {} of session {} (latency {}s)",
                alertId, target.getId(), sessionId, latency);
        return true;
    }

    /** A HIT whose window still covers {@code alertTime} means "same round". */
    private boolean alreadyHitInWindow(Long sessionId, Long livestockId, Instant alertTime) {
        List<FenceValidationEvent> hits =
                eventRepository.findBySessionIdAndOutcome(sessionId, ValidationOutcome.HIT);
        for (FenceValidationEvent hit : hits) {
            if (!Objects.equals(hit.getLivestockId(), livestockId)) {
                continue;
            }
            if (hit.getKind() != ValidationEventKind.EXIT) {
                continue;
            }
            if (hit.getOccurredAt() == null || hit.getWindowEndAt() == null) {
                continue;
            }
            if (!alertTime.isBefore(hit.getOccurredAt())
                    && !alertTime.isAfter(hit.getWindowEndAt())) {
                return true;
            }
        }
        return false;
    }
}
