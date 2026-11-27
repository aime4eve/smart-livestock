package com.smartlivestock.ranch.infrastructure.persistence.entity;

import com.smartlivestock.ranch.domain.model.L3Verdict;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * JPA mirror of {@code fence_validation_events} (V20261127100000). Enum
 * columns use {@code @Enumerated(EnumType.STRING)}; their value domains match
 * the table's CHECK constraints. No JSONB columns on this table.
 */
@Entity
@Table(name = "fence_validation_events")
public class FenceValidationEventJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    @Column(name = "livestock_id", nullable = false)
    private Long livestockId;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 10)
    private ValidationEventKind kind;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "window_end_at", nullable = false)
    private Instant windowEndAt;

    @Column(name = "expected_alert_type", length = 40)
    private String expectedAlertType;

    @Column(name = "expected_fence_id")
    private Long expectedFenceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 10)
    private ValidationOutcome outcome = ValidationOutcome.PENDING;

    @Column(name = "void_reason", columnDefinition = "TEXT")
    private String voidReason;

    @Column(name = "matched_alert_id")
    private Long matchedAlertId;

    @Column(name = "matched_at")
    private Instant matchedAt;

    @Column(name = "latency_seconds")
    private Integer latencySeconds;

    @Enumerated(EnumType.STRING)
    @Column(name = "l3_verdict", length = 20)
    private L3Verdict l3Verdict;

    @Column(name = "l3_note", columnDefinition = "TEXT")
    private String l3Note;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    // --- Getters and Setters ---

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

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
