package com.smartlivestock.ranch.domain.model;

import com.smartlivestock.shared.domain.AggregateRoot;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * One fence validation trial (spec §4.1). Aggregate root: the controlled
 * events and alert reviews of the trial are only meaningful through it.
 *
 * <p>Parameter fields are a creation-time snapshot. The application layer may
 * still rewrite them while the session is DRAFT, but must never do so once it
 * is RUNNING (spec §6.1). {@code participantLivestockIds} is the operator
 * confirmed roster that scopes readiness checks, event registration and alert
 * pairing.</p>
 *
 * <p>JSON payload columns ({@code readinessSnapshot},
 * {@code conclusionSnapshot}) are kept as raw JSON strings so the domain layer
 * stays agnostic of their shape; the JPA entity maps them to {@code jsonb}.</p>
 */
public class FenceValidationSession extends AggregateRoot {

    private Long farmId;
    private Long siteFenceId;

    /**
     * Creation-time snapshot of the site fence name. Kept after the fence is
     * deleted (siteFenceId becomes null) so history stays readable.
     */
    private String siteFenceName;

    /** Original fence id, retained after deletion so cross-session compare is stable. */
    private Long siteFenceOriginalId;

    /** EXISTING (an existing fence) or NEW (created through the wizard). */
    private String siteSource;

    private ValidationSessionStatus status = ValidationSessionStatus.DRAFT;

    // Parameters (snapshot at creation, immutable once RUNNING)
    private Integer alertTimeoutSeconds = 90;
    private BigDecimal minDetectRate = new BigDecimal("95.00");
    private BigDecimal maxFalseAlarmRate = new BigDecimal("5.00");
    private BigDecimal maxFalseAlarmsPerDay = new BigDecimal("2.00");
    private Integer minControlledEvents = 10;
    private Integer observationHours = 72;
    private Integer maxLatencySeconds = 90;

    private List<Long> participantLivestockIds = new ArrayList<>();

    private String readinessSnapshot;

    private Instant startedAt;
    private Instant controlledEndedAt;
    private Instant naturalStartedAt;
    private Instant completedAt;
    private String abortReason;

    /** PASS, FAIL or INSUFFICIENT_SAMPLE; NULL until the session completes. */
    private String conclusion;
    private String conclusionSnapshot;

    private Long createdBy;
    private Instant createdAt;
    private Instant updatedAt;
    private Long version = 0L;

    public FenceValidationSession() {}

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

    public List<Long> getParticipantLivestockIds() { return participantLivestockIds; }
    public void setParticipantLivestockIds(List<Long> participantLivestockIds) {
        this.participantLivestockIds = participantLivestockIds == null ? new ArrayList<>() : participantLivestockIds;
    }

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
