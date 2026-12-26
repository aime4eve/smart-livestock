package com.smartlivestock.ranch.domain.model;

import com.smartlivestock.shared.domain.AggregateRoot;

import java.time.Instant;

/**
 * Ranch-side alert suppression ("dismiss = silence until the condition
 * clears"). One ACTIVE row per (farm_id, scope_key) — see
 * {@code alert_suppressions} migration. Cleared rows are kept as history;
 * the active row is cleared when the condition recovers.
 */
public class AlertSuppression extends AggregateRoot {

    private Long farmId;
    private AlertType alertType;
    private Long livestockId;
    private Long fenceId;
    private Long deviceId;
    /** Scene key ('D' for device scopes; fence scenes derive from the message-key base). */
    private String scene;
    /** Normalized scope key — the uniqueness carrier of the active row. */
    private String scopeKey;
    /** Fence phase rank 0-3 (FenceState declaration order); devices always report their current rank. */
    private Integer suppressedPhaseRank;
    private Severity suppressedSeverity;
    /** Id of the dismissed NEEDS_ON_SITE alert row; null for every other scope. */
    private Long suppressedAlertId;
    private Long suppressedBy;
    private Instant suppressedAt;
    private Instant clearedAt;
    private String clearedReason;

    public AlertSuppression() {
    }

    public AlertSuppression(Long farmId, AlertType alertType, Long livestockId, Long fenceId,
                            Long deviceId, String scene, String scopeKey,
                            Integer suppressedPhaseRank, Severity suppressedSeverity,
                            Long suppressedAlertId, Long suppressedBy, Instant suppressedAt) {
        this.farmId = farmId;
        this.alertType = alertType;
        this.livestockId = livestockId;
        this.fenceId = fenceId;
        this.deviceId = deviceId;
        this.scene = scene;
        this.scopeKey = scopeKey;
        this.suppressedPhaseRank = suppressedPhaseRank;
        this.suppressedSeverity = suppressedSeverity;
        this.suppressedAlertId = suppressedAlertId;
        this.suppressedBy = suppressedBy;
        this.suppressedAt = suppressedAt;
    }

    // --- Getters and Setters ---

    public Long getFarmId() { return farmId; }
    public void setFarmId(Long farmId) { this.farmId = farmId; }

    public AlertType getAlertType() { return alertType; }
    public void setAlertType(AlertType alertType) { this.alertType = alertType; }

    public Long getLivestockId() { return livestockId; }
    public void setLivestockId(Long livestockId) { this.livestockId = livestockId; }

    public Long getFenceId() { return fenceId; }
    public void setFenceId(Long fenceId) { this.fenceId = fenceId; }

    public Long getDeviceId() { return deviceId; }
    public void setDeviceId(Long deviceId) { this.deviceId = deviceId; }

    public String getScene() { return scene; }
    public void setScene(String scene) { this.scene = scene; }

    public String getScopeKey() { return scopeKey; }
    public void setScopeKey(String scopeKey) { this.scopeKey = scopeKey; }

    public Integer getSuppressedPhaseRank() { return suppressedPhaseRank; }
    public void setSuppressedPhaseRank(Integer suppressedPhaseRank) { this.suppressedPhaseRank = suppressedPhaseRank; }

    public Severity getSuppressedSeverity() { return suppressedSeverity; }
    public void setSuppressedSeverity(Severity suppressedSeverity) { this.suppressedSeverity = suppressedSeverity; }

    public Long getSuppressedAlertId() { return suppressedAlertId; }
    public void setSuppressedAlertId(Long suppressedAlertId) { this.suppressedAlertId = suppressedAlertId; }

    public Long getSuppressedBy() { return suppressedBy; }
    public void setSuppressedBy(Long suppressedBy) { this.suppressedBy = suppressedBy; }

    public Instant getSuppressedAt() { return suppressedAt; }
    public void setSuppressedAt(Instant suppressedAt) { this.suppressedAt = suppressedAt; }

    public Instant getClearedAt() { return clearedAt; }
    public void setClearedAt(Instant clearedAt) { this.clearedAt = clearedAt; }

    public String getClearedReason() { return clearedReason; }
    public void setClearedReason(String clearedReason) { this.clearedReason = clearedReason; }
}
