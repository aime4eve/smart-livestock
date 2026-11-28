package com.smartlivestock.ranch.domain.model;

import com.smartlivestock.shared.domain.Entity;

import java.time.Instant;

/**
 * L2 natural-observation review of one real alert (spec §4.3). At most one
 * verdict per (session, alert) — enforced by the unique constraint on
 * {@code fence_validation_alert_reviews}.
 *
 * <p>{@code alertId} intentionally has no FK: retention maintenance may prune
 * alerts while review history is kept for reporting.</p>
 */
public class FenceValidationAlertReview extends Entity {

    private Long sessionId;
    private Long alertId;

    private ReviewVerdict verdict;
    private String note;
    private Long reviewedBy;
    private Instant reviewedAt;

    public FenceValidationAlertReview() {}

    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }

    public Long getAlertId() { return alertId; }
    public void setAlertId(Long alertId) { this.alertId = alertId; }

    public ReviewVerdict getVerdict() { return verdict; }
    public void setVerdict(ReviewVerdict verdict) { this.verdict = verdict; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public Long getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(Long reviewedBy) { this.reviewedBy = reviewedBy; }

    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
}
