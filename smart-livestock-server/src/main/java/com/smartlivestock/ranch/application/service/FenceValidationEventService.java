package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.application.dto.FenceValidationEventDto;
import com.smartlivestock.ranch.application.dto.L3ReviewRequest;
import com.smartlivestock.ranch.application.dto.RegisterFenceValidationEventRequest;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

/**
 * Controlled ground-truth ledger writes (spec §5.3 / §6.3): register an
 * EXIT/RETURN event, void it, or correct its L3 verdict.
 *
 * <p>Registration snapshots the expectation at the moment of the observation
 * ({@code window_end_at = occurred_at + alert_timeout_seconds}) so a later
 * parameter change never rewrites historical truth. Pairing itself is not
 * here: it runs in the alert-created listener (see
 * {@link FenceValidationAlertMatcher}).</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FenceValidationEventService {

    /** Spec §5.3: clock skew tolerance for a manually recorded timestamp. */
    private static final Duration FUTURE_TOLERANCE = Duration.ofSeconds(60);
    private static final String EXPECTED_ALERT_TYPE_EXIT = "FENCE_BREACH";

    private final FenceValidationSessionRepository sessionRepository;
    private final FenceValidationEventRepository eventRepository;

    @Transactional
    public FenceValidationEventDto register(
            Long farmId,
            Long sessionId,
            RegisterFenceValidationEventRequest request,
            Long createdBy) {
        FenceValidationSession session = requireSession(farmId, sessionId);
        if (session.getStatus() != ValidationSessionStatus.RUNNING) {
            throw new ApiException(
                    ErrorCode.FENCE_VALIDATION_ILLEGAL_STATE,
                    "error.fenceValidation.illegalState",
                    new Object[]{session.getStatus() != null ? session.getStatus().name() : "UNKNOWN"});
        }
        if (request == null || request.kind() == null || request.livestockId() == null) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR, "error.fenceValidation.eventFieldsRequired");
        }
        if (session.getParticipantLivestockIds() == null
                || !session.getParticipantLivestockIds().contains(request.livestockId())) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR, "error.fenceValidation.participantNotInFarm");
        }
        Instant now = Instant.now();
        Instant occurredAt = request.occurredAt() != null ? request.occurredAt().toInstant() : now;
        if (occurredAt.isAfter(now.plus(FUTURE_TOLERANCE))) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR, "error.fenceValidation.eventInFuture");
        }

        FenceValidationEvent event = new FenceValidationEvent();
        event.setSessionId(session.getId());
        event.setLivestockId(request.livestockId());
        event.setKind(request.kind());
        event.setOccurredAt(occurredAt);
        event.setWindowEndAt(occurredAt.plusSeconds(session.getAlertTimeoutSeconds()));
        event.setOutcome(ValidationOutcome.PENDING);
        if (request.kind() == ValidationEventKind.EXIT) {
            event.setExpectedAlertType(EXPECTED_ALERT_TYPE_EXIT);
            event.setExpectedFenceId(session.getSiteFenceId());
        }
        event.setCreatedBy(createdBy);
        FenceValidationEvent saved = eventRepository.save(event);
        log.info("Registered {} event {} for session {} (livestock {}, window {})",
                saved.getKind(), saved.getId(), session.getId(), saved.getLivestockId(),
                saved.getWindowEndAt());
        return FenceValidationEventDto.of(saved);
    }

    /**
     * Void an operator-judged event. WORKER may void PENDING/MISS; voiding a
     * paired HIT is reserved for OWNER/B2B_ADMIN because it removes a real
     * detection from the metrics (spec §9).
     */
    @Transactional
    public FenceValidationEventDto voidEvent(
            Long farmId,
            Long sessionId,
            Long eventId,
            String reason,
            boolean privileged) {
        FenceValidationSession session = requireSession(farmId, sessionId);
        FenceValidationEvent event = requireEvent(session, eventId);
        ValidationOutcome outcome = event.getOutcome();
        if (outcome == ValidationOutcome.VOID) {
            throw new ApiException(
                    ErrorCode.FENCE_VALIDATION_ILLEGAL_STATE,
                    "error.fenceValidation.eventAlreadyVoided");
        }
        if (outcome == ValidationOutcome.HIT && !privileged) {
            throw new ApiException(
                    ErrorCode.AUTH_FORBIDDEN, "error.fenceValidation.voidHitForbidden");
        }
        if (reason == null || reason.isBlank()) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR, "error.fenceValidation.voidReasonRequired");
        }
        // matched_alert_id is intentionally kept: the alert still happened, the
        // operator only rejects the round as evidence (spec §5.3).
        event.setOutcome(ValidationOutcome.VOID);
        event.setVoidReason(reason.trim());
        FenceValidationEvent saved = eventRepository.save(event);
        log.info("Voided event {} of session {} (was {}, by privileged={})",
                eventId, sessionId, outcome, privileged);
        return FenceValidationEventDto.of(saved);
    }

    /**
     * Manual L3 correction, only meaningful on a MISS (spec §6.5): an operator
     * may reclassify STRUCTURAL_MISS back to ALGORITHM, or an automatic
     * timeout to DATA_GAP when the tracker simply had no points.
     */
    @Transactional
    public FenceValidationEventDto reviewL3(
            Long farmId, Long sessionId, Long eventId, L3ReviewRequest request) {
        FenceValidationSession session = requireSession(farmId, sessionId);
        FenceValidationEvent event = requireEvent(session, eventId);
        if (event.getOutcome() != ValidationOutcome.MISS) {
            throw new ApiException(
                    ErrorCode.FENCE_VALIDATION_ILLEGAL_STATE,
                    "error.fenceValidation.l3ReviewNotMiss");
        }
        L3Verdict verdict = parseVerdict(request != null ? request.l3Verdict() : null);
        event.setL3Verdict(verdict);
        event.setL3Note(request.l3Note());
        FenceValidationEvent saved = eventRepository.save(event);
        log.info("L3 review of event {}: {} (note={})", eventId, verdict, request.l3Note());
        return FenceValidationEventDto.of(saved);
    }

    private L3Verdict parseVerdict(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR, "error.fenceValidation.l3VerdictInvalid");
        }
        try {
            return L3Verdict.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR, "error.fenceValidation.l3VerdictInvalid");
        }
    }

    private FenceValidationSession requireSession(Long farmId, Long sessionId) {
        if (sessionId == null) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.fenceValidation.notFound");
        }
        return sessionRepository.findByIdAndFarmId(sessionId, farmId)
                .orElseThrow(() -> new ApiException(
                        ErrorCode.RESOURCE_NOT_FOUND, "error.fenceValidation.notFound"));
    }

    private FenceValidationEvent requireEvent(FenceValidationSession session, Long eventId) {
        if (eventId == null) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.fenceValidation.eventNotFound");
        }
        return eventRepository.findById(eventId)
                .filter(event -> session.getId().equals(event.getSessionId()))
                .orElseThrow(() -> new ApiException(
                        ErrorCode.RESOURCE_NOT_FOUND, "error.fenceValidation.eventNotFound"));
    }
}
