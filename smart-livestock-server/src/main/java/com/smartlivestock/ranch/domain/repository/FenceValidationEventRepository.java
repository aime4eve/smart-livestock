package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;

import java.util.List;
import java.util.Optional;

/**
 * Domain port for the controlled ground-truth event ledger (spec §4.2).
 *
 * <p>T2 only needs reads/counts; the write paths (registration, pairing,
 * voiding) belong to Task 3.</p>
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
}
