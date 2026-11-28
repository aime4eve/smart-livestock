package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.domain.model.FenceValidationAlertReview;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** Result of a natural-alert L2 review (spec §6.6). */
public record FenceValidationAlertReviewDto(
        Long id,
        Long sessionId,
        Long alertId,
        String verdict,
        String note,
        Long reviewedBy,
        OffsetDateTime reviewedAt) {

    public static FenceValidationAlertReviewDto of(FenceValidationAlertReview review) {
        return new FenceValidationAlertReviewDto(
                review.getId(),
                review.getSessionId(),
                review.getAlertId(),
                review.getVerdict() != null ? review.getVerdict().name() : null,
                review.getNote(),
                review.getReviewedBy(),
                review.getReviewedAt() != null
                        ? OffsetDateTime.ofInstant(review.getReviewedAt(), ZoneOffset.UTC) : null);
    }
}
