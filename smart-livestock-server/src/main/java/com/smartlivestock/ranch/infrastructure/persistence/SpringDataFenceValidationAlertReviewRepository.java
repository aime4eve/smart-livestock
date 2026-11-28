package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.ReviewVerdict;
import com.smartlivestock.ranch.infrastructure.persistence.entity.FenceValidationAlertReviewJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data access to {@code fence_validation_alert_reviews}. One verdict per
 * (session, alert) row is enforced by the table's unique constraint.
 */
public interface SpringDataFenceValidationAlertReviewRepository
        extends JpaRepository<FenceValidationAlertReviewJpaEntity, Long> {

    List<FenceValidationAlertReviewJpaEntity> findBySessionIdOrderByReviewedAtAsc(Long sessionId);

    Optional<FenceValidationAlertReviewJpaEntity> findBySessionIdAndAlertId(Long sessionId, Long alertId);

    boolean existsBySessionIdAndAlertId(Long sessionId, Long alertId);

    long countBySessionId(Long sessionId);

    /** Verdict tally for the false-alarm-rate metrics. */
    long countBySessionIdAndVerdict(Long sessionId, ReviewVerdict verdict);
}
