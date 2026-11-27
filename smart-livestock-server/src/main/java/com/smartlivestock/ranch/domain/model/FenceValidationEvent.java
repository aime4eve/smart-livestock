package com.smartlivestock.ranch.domain.model;

import com.smartlivestock.shared.domain.Entity;

import java.time.Instant;

/**
 * Controlled ground-truth event of a validation session (spec §4.2).
 *
 * <p>{@code occurredAt} is T0, the operator-registered truth instant.
 * {@code windowEndAt} is T0 + the session's {@code alertTimeoutSeconds} and
 * bounds alert pairing. {@code expectedFenceId} is a snapshot so the row stays
 * meaningful after the fence is edited or deleted. A VOID outcome marks a
 * mis-registered event and is excluded from every metric denominator.</p>
 *
 * <p>{@code matchedAlertId} intentionally has no FK: retention maintenance may
 * prune alerts while the event ledger keeps its pairing history.</p>
 */
public class FenceValidationEvent extends Entity {

    private Long sessionId;
    private Long livestockId;

    private ValidationEventKind kind;

    private Instant occurredAt;
    private Instant windowEndAt;

    /** EXIT -> FENCE_BREACH; RETURN -> NULL. Stored by name. */
    private String expectedAlertType;
    private Long expectedFenceId;

    private ValidationOutcome outcome = ValidationOutcome.PENDING;
    private String voidReason;
    private Long matchedAlertId;
    private Instant matchedAt;
    private Integer latencySeconds;

    private L3Verdict l3Verdict;
    private String l3Note;

    private Long createdBy;
    private Instant createdAt;

    public FenceValidationEvent() {}

    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }

    public Long getLivestockId() { return livestockId; }
    public void setLivestockId(Long livestockId) { this.livestockId = livestockId; }

    public ValidationEventKind getKind() { return kind; }
    public void setKind(ValidationEventKind kind) { this.kind = kind; }

    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }

    public Instant getWindowEndAt() { return windowEndAt; }
    public void setWindowEndAt(Instant windowEndAt) { this.windowEndAt = windowEndAt; }

    public String getExpectedAlertType() { return expectedAlertType; }
    public void setExpectedAlertType(String expectedAlertType) { this.expectedAlertType = expectedAlertType; }

    public Long getExpectedFenceId() { return expectedFenceId; }
    public void setExpectedFenceId(Long expectedFenceId) { this.expectedFenceId = expectedFenceId; }

    public ValidationOutcome getOutcome() { return outcome; }
    public void setOutcome(ValidationOutcome outcome) { this.outcome = outcome; }

    public String getVoidReason() { return voidReason; }
    public void setVoidReason(String voidReason) { this.voidReason = voidReason; }

    public Long getMatchedAlertId() { return matchedAlertId; }
    public void setMatchedAlertId(Long matchedAlertId) { this.matchedAlertId = matchedAlertId; }

    public Instant getMatchedAt() { return matchedAt; }
    public void setMatchedAt(Instant matchedAt) { this.matchedAt = matchedAt; }

    public Integer getLatencySeconds() { return latencySeconds; }
    public void setLatencySeconds(Integer latencySeconds) { this.latencySeconds = latencySeconds; }

    public L3Verdict getL3Verdict() { return l3Verdict; }
    public void setL3Verdict(L3Verdict l3Verdict) { this.l3Verdict = l3Verdict; }

    public String getL3Note() { return l3Note; }
    public void setL3Note(String l3Note) { this.l3Note = l3Note; }

    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
