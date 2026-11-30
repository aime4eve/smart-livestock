package com.smartlivestock.ranch.application.dto;

/** Request body of {@code POST /sessions/{id}/alert-reviews} (spec §5.2 #9). */
public record FenceValidationAlertReviewRequest(Long alertId, String verdict, String note) {
}
