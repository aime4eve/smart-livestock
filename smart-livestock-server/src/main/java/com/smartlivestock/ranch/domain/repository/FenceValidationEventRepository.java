package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.L3Verdict;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Domain port for the controlled ground-truth event ledger (spec §4.2).
 *
 * <p>Writes are task-specific on purpose: registration and review go through
 * {@link #save(FenceValidationEvent)}, while pairing and timeout marking use
 * the conditional updates below so concurrent matchers can never claim the
 * same PENDING event twice (spec §6.3 / §6.4).</p>
 */
public interface FenceValidationEventRepository {

    FenceValidationEvent save(FenceValidationEvent event);

    Optional<FenceValidationEvent> findById(Long id);

    List<FenceValidationEvent> findBySessionId(Long sessionId);

    List<FenceValidationEvent> findBySessionIdAndOutcome(
            Long sessionId, ValidationOutcome outcome);

    long countBySessionIdAndOutcome(Long sessionId, ValidationOutcome outcome);

    /** EXIT registrations that were not voided — the "controlled rounds" count. */
    long countBySessionIdAndKindAndOutcomeNot(
            Long sessionId, ValidationEventKind kind, ValidationOutcome outcome);

    /**
     * Valid controlled EXITs for the RUNNING -> NATURAL gate: HIT or MISS,
     * excluding STRUCTURAL_MISS and VOID (spec §6.1).
     */
    long countValidControlledExits(Long sessionId);

    /**
     * Latest still-pending EXIT of one livestock — the pairing target
     * (spec §6.3). If an operator re-registered EXIT without a RETURN, the
     * newest registration wins so the older duplicate stays timeout-killed.
     */
    /**
     * The pending EXIT whose pairing window covers {@code alertTime}. Several
     * EXITs may stay PENDING at once when an operator re-registers a round, so
     * the window has to be part of the query instead of picking the newest row.
     */
    Optional<FenceValidationEvent> findPendingExitCovering(
            Long sessionId, Long livestockId, Instant alertTime);

    /**
     * Conditional claim of a pending event. Returns the number of affected
     * rows: 0 means another matcher (or the timeout scanner) already moved it
     * off PENDING and the caller must abandon the pairing.
     */
    int markHitIfPending(Long eventId, Long alertId, Instant matchedAt, int latencySeconds);

    /**
     * Conditional timeout mark. Returns 0 when the event was hit or voided
     * between the scanner's SELECT and this UPDATE.
     */
    int markMissIfPending(Long eventId, L3Verdict verdict, String note);

    /** Expired PENDING events of RUNNING sessions, oldest window first. */
    List<FenceValidationEvent> findTimedOutPending(Instant now, int limit);

    /**
     * Same as {@link #findTimedOutPending}, scoped to one session so the
     * RUNNING -> NATURAL / abort paths can force a sweep before transitioning.
     */
    List<FenceValidationEvent> findTimedOutPendingBySession(Long sessionId, Instant now);
}
