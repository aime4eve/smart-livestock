package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.FenceValidationAlertReview;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * One alert attributed to a validation session, joined with its L2 review (if
 * any). Backs {@code GET /sessions/{id}/alerts} so the app renders the natural
 * observation review list from session-scoped data instead of re-filtering the
 * farm alert feed on the client (spec §6.6).
 */
public record FenceValidationSessionAlertDto(
        Long alertId,
        String type,
        String severity,
        String status,
        Long livestockId,
        String livestockCode,
        String message,
        Instant createdAt,
        Instant resolvedAt,
        String reviewVerdict,
        String reviewNote,
        OffsetDateTime reviewedAt) {

    public static FenceValidationSessionAlertDto of(Alert alert, FenceValidationAlertReview review,
                                                    String livestockCode) {
        return new FenceValidationSessionAlertDto(
                alert.getId(),
                alert.getType() != null ? alert.getType().name() : null,
                alert.getSeverity() != null ? alert.getSeverity().name() : null,
                alert.getStatus() != null ? alert.getStatus().name() : null,
                alert.getLivestockId(),
                livestockCode,
                alert.getMessage(),
                alert.getCreatedAt(),
                alert.getResolvedAt(),
                review != null && review.getVerdict() != null ? review.getVerdict().name() : null,
                review != null ? review.getNote() : null,
                review != null && review.getReviewedAt() != null
                        ? OffsetDateTime.ofInstant(review.getReviewedAt(), ZoneOffset.UTC) : null);
    }
}
