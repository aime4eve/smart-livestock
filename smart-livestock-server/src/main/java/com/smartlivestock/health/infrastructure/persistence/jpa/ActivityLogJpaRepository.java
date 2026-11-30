package com.smartlivestock.health.infrastructure.persistence.jpa;

import com.smartlivestock.health.infrastructure.persistence.entity.ActivityLogJpaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface ActivityLogJpaRepository extends JpaRepository<ActivityLogJpaEntity, Long> {
    List<ActivityLogJpaEntity> findByLivestockIdAndRecordedAtBetweenOrderByRecordedAtAsc(Long livestockId, Instant from, Instant to);

    /**
     * Half-open window {@code [from, to)} of one livestock (individual
     * baseline learning, plan 2026-11-03) — keeps time-partition pruning
     * intact via the recorded_at bounds.
     */
    List<ActivityLogJpaEntity> findByLivestockIdAndRecordedAtGreaterThanEqualAndRecordedAtLessThanOrderByRecordedAtAsc(
            Long livestockId, Instant from, Instant to);
    Page<ActivityLogJpaEntity> findByLivestockIdAndRecordedAtBetweenOrderByRecordedAtAsc(Long livestockId, Instant from, Instant to, Pageable pageable);
    List<ActivityLogJpaEntity> findByLivestockIdOrderByRecordedAtDesc(Long livestockId);

    /** One row {@code [SUM(stepCount), COUNT(stepCount)]}; both 0 when the window has no step. */
    @org.springframework.data.jpa.repository.Query("""
            SELECT COALESCE(SUM(a.stepCount), 0), COUNT(a.stepCount)
            FROM ActivityLogJpaEntity a
            WHERE a.livestockId = :livestockId AND a.stepCount IS NOT NULL
              AND a.recordedAt >= :from AND a.recordedAt < :to
            """)
    List<Object[]> sumStepsInWindow(@org.springframework.data.repository.query.Param("livestockId") Long livestockId,
                                    @org.springframework.data.repository.query.Param("from") Instant from,
                                    @org.springframework.data.repository.query.Param("to") Instant to);

    @org.springframework.data.jpa.repository.Query("""
            SELECT t FROM ActivityLogJpaEntity t WHERE t.livestockId IN :livestockIds
            ORDER BY t.livestockId ASC, t.recordedAt ASC
            """)
    org.springframework.data.domain.Page<ActivityLogJpaEntity> findPageByLivestockIdIn(
            @org.springframework.data.repository.query.Param("livestockIds") List<Long> livestockIds,
            org.springframework.data.domain.Pageable pageable);
}
