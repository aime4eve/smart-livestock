package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.FenceValidationAlertReview;
import com.smartlivestock.ranch.infrastructure.persistence.entity.FenceValidationAlertReviewJpaEntity;

/** Maps {@link FenceValidationAlertReview} to/from its JPA mirror. */
public final class FenceValidationAlertReviewMapper {

    private FenceValidationAlertReviewMapper() {
    }

    public static FenceValidationAlertReviewJpaEntity toJpaEntity(
            FenceValidationAlertReview review) {
        FenceValidationAlertReviewJpaEntity jpa = new FenceValidationAlertReviewJpaEntity();
        jpa.setId(review.getId());
        applyFields(jpa, review);
        return jpa;
    }

    public static void updateEntity(
            FenceValidationAlertReviewJpaEntity jpa, FenceValidationAlertReview review) {
        applyFields(jpa, review);
    }

    private static void applyFields(
            FenceValidationAlertReviewJpaEntity jpa, FenceValidationAlertReview review) {
        jpa.setSessionId(review.getSessionId());
        jpa.setAlertId(review.getAlertId());
        jpa.setVerdict(review.getVerdict());
        jpa.setNote(review.getNote());
        jpa.setReviewedBy(review.getReviewedBy());
        jpa.setReviewedAt(review.getReviewedAt());
    }

    public static FenceValidationAlertReview toDomain(
            FenceValidationAlertReviewJpaEntity jpa) {
        FenceValidationAlertReview review = new FenceValidationAlertReview();
        review.setId(jpa.getId());
        review.setSessionId(jpa.getSessionId());
        review.setAlertId(jpa.getAlertId());
        review.setVerdict(jpa.getVerdict());
        review.setNote(jpa.getNote());
        review.setReviewedBy(jpa.getReviewedBy());
        review.setReviewedAt(jpa.getReviewedAt());
        return review;
    }
}
