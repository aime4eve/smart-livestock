package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.FenceValidationAlertReview;
import com.smartlivestock.ranch.domain.model.ReviewVerdict;

import java.util.List;
import java.util.Optional;

/**
 * Domain port for L2 alert reviews (spec §4.3). At most one verdict per
 * (session, alert); T3 owns the write path, T4 consumes the tallies.
 */
public interface FenceValidationAlertReviewRepository {

    FenceValidationAlertReview save(FenceValidationAlertReview review);

    Optional<FenceValidationAlertReview> findById(Long id);

    List<FenceValidationAlertReview> findBySessionId(Long sessionId);

    Optional<FenceValidationAlertReview> findBySessionIdAndAlertId(
            Long sessionId, Long alertId);

    long countBySessionId(Long sessionId);

    long countBySessionIdAndVerdict(Long sessionId, ReviewVerdict verdict);
}
