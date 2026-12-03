package com.smartlivestock.ranch.infrastructure.persistence.entity;

import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.ColumnTransformer;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * JPA mirror of {@code fence_validation_sessions}
 * (V20261127100000). JSONB columns follow the CI-guard §5b.4 pattern:
 * {@code String} field plus {@code columnDefinition = "jsonb"} and
 * {@code @ColumnTransformer(write = "?::jsonb")}.
 *
 * <p>{@code version} is BIGINT in the DDL, hence {@code Long} here (not the
 * {@code int} used by {@code fences.version}, which is INT).</p>
 */
@Entity
@Table(name = "fence_validation_sessions")
public class FenceValidationSessionJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "farm_id", nullable = false)
    private Long farmId;

    @Column(name = "site_fence_id")
    private Long siteFenceId;

    @Column(name = "site_fence_name", length = 100)
    private String siteFenceName;

    @Column(name = "site_fence_original_id")
    private Long siteFenceOriginalId;

    @Column(name = "site_source", nullable = false, length = 20)
    private String siteSource;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ValidationSessionStatus status = ValidationSessionStatus.DRAFT;

    // Parameter snapshot (immutable once RUNNING)
    @Column(name = "alert_timeout_seconds", nullable = false)
    private Integer alertTimeoutSeconds = 90;

    @Column(name = "min_detect_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal minDetectRate = new BigDecimal("95.00");

    @Column(name = "max_false_alarm_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal maxFalseAlarmRate = new BigDecimal("5.00");

    @Column(name = "max_false_alarms_per_day", nullable = false, precision = 5, scale = 2)
    private BigDecimal maxFalseAlarmsPerDay = new BigDecimal("2.00");

    @Column(name = "min_controlled_events", nullable = false)
    private Integer minControlledEvents = 10;

    @Column(name = "observation_hours", nullable = false)
    private Integer observationHours = 72;

    @Column(name = "max_latency_seconds", nullable = false)
    private Integer maxLatencySeconds = 90;

    // NOT NULL with DB default '[]' — mirror the default so an insert without
    // an explicit roster cannot violate the constraint.
    @Column(name = "participant_livestock_ids", nullable = false, columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String participantLivestockIds = "[]";

    @Column(name = "readiness_snapshot", columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String readinessSnapshot;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "controlled_ended_at")
    private Instant controlledEndedAt;

    @Column(name = "natural_started_at")
    private Instant naturalStartedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "abort_reason", columnDefinition = "TEXT")
    private String abortReason;

    @Column(name = "conclusion", length = 24)
    private String conclusion;

    @Column(name = "conclusion_snapshot", columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String conclusionSnapshot;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    // --- Getters and Setters ---

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFarmId() { return farmId; }
    public void setFarmId(Long farmId) { this.farmId = farmId; }

    public Long getSiteFenceId() { return siteFenceId; }
    public void setSiteFenceId(Long siteFenceId) { this.siteFenceId = siteFenceId; }

    public String getSiteFenceName() { return siteFenceName; }
    public void setSiteFenceName(String siteFenceName) { this.siteFenceName = siteFenceName; }

    public Long getSiteFenceOriginalId() { return siteFenceOriginalId; }
    public void setSiteFenceOriginalId(Long siteFenceOriginalId) { this.siteFenceOriginalId = siteFenceOriginalId; }

    public String getSiteSource() { return siteSource; }
    public void setSiteSource(String siteSource) { this.siteSource = siteSource; }

    public ValidationSessionStatus getStatus() { return status; }
    public void setStatus(ValidationSessionStatus status) { this.status = status; }

    public Integer getAlertTimeoutSeconds() { return alertTimeoutSeconds; }
    public void setAlertTimeoutSeconds(Integer alertTimeoutSeconds) { this.alertTimeoutSeconds = alertTimeoutSeconds; }

    public BigDecimal getMinDetectRate() { return minDetectRate; }
    public void setMinDetectRate(BigDecimal minDetectRate) { this.minDetectRate = minDetectRate; }

    public BigDecimal getMaxFalseAlarmRate() { return maxFalseAlarmRate; }
    public void setMaxFalseAlarmRate(BigDecimal maxFalseAlarmRate) { this.maxFalseAlarmRate = maxFalseAlarmRate; }

    public BigDecimal getMaxFalseAlarmsPerDay() { return maxFalseAlarmsPerDay; }
    public void setMaxFalseAlarmsPerDay(BigDecimal maxFalseAlarmsPerDay) { this.maxFalseAlarmsPerDay = maxFalseAlarmsPerDay; }

    public Integer getMinControlledEvents() { return minControlledEvents; }
    public void setMinControlledEvents(Integer minControlledEvents) { this.minControlledEvents = minControlledEvents; }

    public Integer getObservationHours() { return observationHours; }
    public void setObservationHours(Integer observationHours) { this.observationHours = observationHours; }

    public Integer getMaxLatencySeconds() { return maxLatencySeconds; }
    public void setMaxLatencySeconds(Integer maxLatencySeconds) { this.maxLatencySeconds = maxLatencySeconds; }

    public String getParticipantLivestockIds() { return participantLivestockIds; }
    public void setParticipantLivestockIds(String participantLivestockIds) { this.participantLivestockIds = participantLivestockIds; }

    public String getReadinessSnapshot() { return readinessSnapshot; }
    public void setReadinessSnapshot(String readinessSnapshot) { this.readinessSnapshot = readinessSnapshot; }

    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }

    public Instant getControlledEndedAt() { return controlledEndedAt; }
    public void setControlledEndedAt(Instant controlledEndedAt) { this.controlledEndedAt = controlledEndedAt; }

    public Instant getNaturalStartedAt() { return naturalStartedAt; }
    public void setNaturalStartedAt(Instant naturalStartedAt) { this.naturalStartedAt = naturalStartedAt; }

    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }

    public String getAbortReason() { return abortReason; }
    public void setAbortReason(String abortReason) { this.abortReason = abortReason; }

    public String getConclusion() { return conclusion; }
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }

    public String getConclusionSnapshot() { return conclusionSnapshot; }
    public void setConclusionSnapshot(String conclusionSnapshot) { this.conclusionSnapshot = conclusionSnapshot; }

    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
