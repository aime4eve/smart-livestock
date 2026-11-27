package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.L3Verdict;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.infrastructure.persistence.entity.FenceValidationEventJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data access to {@code fence_validation_events}. Pairing writes must
 * use a conditional update on {@code outcome = 'PENDING'} (spec §6.3) so two
 * concurrent matchers cannot both claim the same event; the partial unique
 * index {@code uq_fve_matched_alert} is the second line of defence.
 */
public interface SpringDataFenceValidationEventRepository
        extends JpaRepository<FenceValidationEventJpaEntity, Long> {

    List<FenceValidationEventJpaEntity> findBySessionIdOrderByOccurredAtAsc(Long sessionId);

    List<FenceValidationEventJpaEntity> findBySessionIdAndOutcomeOrderByOccurredAtAsc(
            Long sessionId, ValidationOutcome outcome);

    List<FenceValidationEventJpaEntity> findBySessionIdAndLivestockIdAndKindOrderByOccurredAtDesc(
            Long sessionId, Long livestockId, ValidationEventKind kind);

    /** Latest still-pending event of a kind — target of the pairing sweep. */
    Optional<FenceValidationEventJpaEntity> findFirstBySessionIdAndLivestockIdAndKindAndOutcomeOrderByOccurredAtDesc(
            Long sessionId, Long livestockId, ValidationEventKind kind, ValidationOutcome outcome);

    Optional<FenceValidationEventJpaEntity> findByMatchedAlertId(Long matchedAlertId);

    long countBySessionIdAndOutcome(Long sessionId, ValidationOutcome outcome);

    /** Non-voided EXIT rounds — the progress counter on the badge endpoint. */
    long countBySessionIdAndKindAndOutcomeNot(
            Long sessionId, ValidationEventKind kind, ValidationOutcome outcome);

    /**
     * Valid controlled EXITs (HIT/MISS, excluding STRUCTURAL_MISS) for the
     * RUNNING -> NATURAL gate (spec §6.1).
     */
    @Query("SELECT COUNT(e) FROM FenceValidationEventJpaEntity e "
            + "WHERE e.sessionId = :sessionId "
            + "AND e.kind = :kind "
            + "AND e.outcome IN :outcomes "
            + "AND (e.l3Verdict IS NULL OR e.l3Verdict <> :structural)")
    long countValidControlledExits(
            @Param("sessionId") Long sessionId,
            @Param("kind") ValidationEventKind kind,
            @Param("outcomes") List<ValidationOutcome> outcomes,
            @Param("structural") L3Verdict structural);

    /**
     * PENDING events whose pairing window closed inside RUNNING sessions —
     * the timeout scanner's only input (spec §6.4). Completed/aborted
     * sessions are excluded so their leftovers never re-scan.
     */
    @Query("SELECT e FROM FenceValidationEventJpaEntity e "
            + "WHERE e.outcome = :outcome "
            + "AND e.windowEndAt <= :now "
            + "AND e.sessionId IN (SELECT s.id FROM FenceValidationSessionJpaEntity s "
            + "WHERE s.status = :status)")
    List<FenceValidationEventJpaEntity> findTimedOutPending(
            @Param("outcome") ValidationOutcome outcome,
            @Param("now") Instant now,
            @Param("status") ValidationSessionStatus status);
}
