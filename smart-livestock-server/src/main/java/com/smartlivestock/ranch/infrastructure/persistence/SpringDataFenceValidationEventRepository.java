package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.L3Verdict;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.infrastructure.persistence.entity.FenceValidationEventJpaEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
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

    Optional<FenceValidationEventJpaEntity> findByMatchedAlertId(Long matchedAlertId);

    long countBySessionIdAndOutcome(Long sessionId, ValidationOutcome outcome);

    /** Pending EXIT whose window contains the alert instant (spec §6.3). */
    Optional<FenceValidationEventJpaEntity>
            findFirstBySessionIdAndLivestockIdAndKindAndOutcomeAndOccurredAtLessThanEqualAndWindowEndAtGreaterThanEqualOrderByOccurredAtDesc(
                    Long sessionId, Long livestockId, ValidationEventKind kind,
                    ValidationOutcome outcome, Instant occurredAtFloor, Instant windowEndCeiling);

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
     * sessions are excluded so their leftovers never re-scan. The page size
     * caps one sweep round (spec §9: at most 200 rows).
     */
    @Query("SELECT e FROM FenceValidationEventJpaEntity e "
            + "WHERE e.outcome = :outcome "
            + "AND e.windowEndAt <= :now "
            + "AND e.sessionId IN (SELECT s.id FROM FenceValidationSessionJpaEntity s "
            + "WHERE s.status = :status) "
            + "ORDER BY e.windowEndAt ASC")
    List<FenceValidationEventJpaEntity> findTimedOutPending(
            @Param("outcome") ValidationOutcome outcome,
            @Param("now") Instant now,
            @Param("status") ValidationSessionStatus status,
            Pageable pageable);

    /** Session-scoped expiry scan used before RUNNING -> NATURAL / abort. */
    @Query("SELECT e FROM FenceValidationEventJpaEntity e "
            + "WHERE e.sessionId = :sessionId "
            + "AND e.outcome = :outcome "
            + "AND e.windowEndAt <= :now "
            + "ORDER BY e.windowEndAt ASC")
    List<FenceValidationEventJpaEntity> findTimedOutPendingBySession(
            @Param("sessionId") Long sessionId,
            @Param("outcome") ValidationOutcome outcome,
            @Param("now") Instant now);

    /**
     * Optimistic pairing: only the matcher that still sees PENDING wins, so
     * two concurrent alerts can never claim the same EXIT event.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE FenceValidationEventJpaEntity e "
            + "SET e.outcome = :newOutcome, "
            + "e.matchedAlertId = :alertId, "
            + "e.matchedAt = :matchedAt, "
            + "e.latencySeconds = :latencySeconds "
            + "WHERE e.id = :eventId AND e.outcome = :pending")
    int markHitIfPending(
            @Param("eventId") Long eventId,
            @Param("alertId") Long alertId,
            @Param("matchedAt") Instant matchedAt,
            @Param("latencySeconds") int latencySeconds,
            @Param("pending") ValidationOutcome pending,
            @Param("newOutcome") ValidationOutcome newOutcome);

    /** Optimistic timeout: a hit/void landing first keeps the event as is. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE FenceValidationEventJpaEntity e "
            + "SET e.outcome = :newOutcome, "
            + "e.l3Verdict = :l3Verdict, "
            + "e.l3Note = :l3Note "
            + "WHERE e.id = :eventId AND e.outcome = :pending")
    int markMissIfPending(
            @Param("eventId") Long eventId,
            @Param("l3Verdict") L3Verdict l3Verdict,
            @Param("l3Note") String l3Note,
            @Param("pending") ValidationOutcome pending,
            @Param("newOutcome") ValidationOutcome newOutcome);
}
