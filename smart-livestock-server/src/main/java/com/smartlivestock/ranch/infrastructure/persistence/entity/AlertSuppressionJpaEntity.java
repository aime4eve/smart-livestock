package com.smartlivestock.ranch.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * JPA mapping of alert_suppressions (dismiss = silence until the condition
 * clears). Column types are aligned 1:1 with the Flyway DDL
 * (V20261225100000__alert_suppressions.sql); the table intentionally has
 * no foreign keys and no created_at column.
 */
@Entity
@Table(name = "alert_suppressions")
public class AlertSuppressionJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "farm_id", nullable = false)
    private Long farmId;

    @Column(name = "alert_type", nullable = false, length = 30)
    private String alertType;

    @Column(name = "livestock_id")
    private Long livestockId;

    @Column(name = "fence_id")
    private Long fenceId;

    @Column(name = "device_id")
    private Long deviceId;

    @Column(name = "scene", nullable = false, length = 100)
    private String scene;

    @Column(name = "scope_key", nullable = false, length = 200)
    private String scopeKey;

    @Column(name = "suppressed_phase_rank", nullable = false)
    private Integer suppressedPhaseRank;

    @Column(name = "suppressed_severity", nullable = false, length = 10)
    private String suppressedSeverity;

    @Column(name = "suppressed_alert_id")
    private Long suppressedAlertId;

    @Column(name = "suppressed_by")
    private Long suppressedBy;

    @Column(name = "suppressed_at", nullable = false)
    private Instant suppressedAt;

    @Column(name = "cleared_at")
    private Instant clearedAt;

    @Column(name = "cleared_reason", length = 30)
    private String clearedReason;

    // --- Getters and Setters ---

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFarmId() { return farmId; }
    public void setFarmId(Long farmId) { this.farmId = farmId; }

    public String getAlertType() { return alertType; }
    public void setAlertType(String alertType) { this.alertType = alertType; }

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

    public String getSuppressedSeverity() { return suppressedSeverity; }
    public void setSuppressedSeverity(String suppressedSeverity) { this.suppressedSeverity = suppressedSeverity; }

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
