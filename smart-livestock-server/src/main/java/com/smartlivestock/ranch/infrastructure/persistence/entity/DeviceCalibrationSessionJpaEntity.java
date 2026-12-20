package com.smartlivestock.ranch.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * JPA mirror of {@code device_calibration_sessions}
 * (V20261219120000, issue #141).
 *
 * <p>NOT NULL + DEFAULT + CHECK constraints (chk_dcs_status /
 * chk_dcs_abort / chk_dcs_source) live in the DB migration; JPA only
 * maps the columns. {@code createdAt} is set in {@link PrePersist} so an
 * insert never sends an explicit NULL to the NOT NULL DEFAULT NOW()
 * column.</p>
 */
@Entity
@Table(name = "device_calibration_sessions")
public class DeviceCalibrationSessionJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_id", nullable = false)
    private Long deviceId;

    @Column(name = "farm_id", nullable = false)
    private Long farmId;

    /** Rancher phone GPS anchor (#141 anchor-ruler split). */
    @Column(name = "anchor_lat", nullable = false, precision = 10, scale = 7)
    private BigDecimal anchorLat;

    @Column(name = "anchor_lng", nullable = false, precision = 10, scale = 7)
    private BigDecimal anchorLng;

    /** Session frame median (written at finish; null while in progress). */
    @Column(name = "basis_lat", precision = 10, scale = 7)
    private BigDecimal basisLat;

    @Column(name = "basis_lng", precision = 10, scale = 7)
    private BigDecimal basisLng;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "IN_PROGRESS";

    @Column(name = "frame_count", nullable = false)
    private Integer frameCount = 0;

    @Column(name = "e_p90", precision = 8, scale = 2)
    private BigDecimal eP90M;

    @Column(name = "abort_reason", length = 30)
    private String abortReason;

    /** Session origin (orthogonal to device_gps_quality.e_static_source). */
    @Column(name = "source", nullable = false, length = 20)
    private String source = "RANCHER_SESSION";

    /**
     * Event-level invalidation stamp (lifecycle spec §1.5, M2): set when a
     * hardware swap / firmware upgrade / location parameter change / manual
     * ruling invalidates this COMPLETED session. NULL = still valid
     * (grandfather: every pre-M2 row stays valid). Written by the admin
     * invalidation registration (Task 6); the CHECK constraint
     * chk_dcs_invalidation_reason on {@code invalidation_reason} lives in
     * the DB migration, JPA only maps the columns.
     */
    @Column(name = "invalidated_at")
    private Instant invalidatedAt;

    /** HARDWARE_SWAP / FIRMWARE_UPGRADE / LOCATION_PARAM_CHANGE / MANUAL. */
    @Column(name = "invalidation_reason", length = 30)
    private String invalidationReason;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDeviceId() { return deviceId; }
    public void setDeviceId(Long deviceId) { this.deviceId = deviceId; }

    public Long getFarmId() { return farmId; }
    public void setFarmId(Long farmId) { this.farmId = farmId; }

    public BigDecimal getAnchorLat() { return anchorLat; }
    public void setAnchorLat(BigDecimal anchorLat) { this.anchorLat = anchorLat; }

    public BigDecimal getAnchorLng() { return anchorLng; }
    public void setAnchorLng(BigDecimal anchorLng) { this.anchorLng = anchorLng; }

    public BigDecimal getBasisLat() { return basisLat; }
    public void setBasisLat(BigDecimal basisLat) { this.basisLat = basisLat; }

    public BigDecimal getBasisLng() { return basisLng; }
    public void setBasisLng(BigDecimal basisLng) { this.basisLng = basisLng; }

    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }

    public Instant getEndedAt() { return endedAt; }
    public void setEndedAt(Instant endedAt) { this.endedAt = endedAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getFrameCount() { return frameCount; }
    public void setFrameCount(Integer frameCount) { this.frameCount = frameCount; }

    public BigDecimal getEP90M() { return eP90M; }
    public void setEP90M(BigDecimal eP90M) { this.eP90M = eP90M; }

    public String getAbortReason() { return abortReason; }
    public void setAbortReason(String abortReason) { this.abortReason = abortReason; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public Instant getInvalidatedAt() { return invalidatedAt; }
    public void setInvalidatedAt(Instant invalidatedAt) {
        this.invalidatedAt = invalidatedAt;
    }

    public String getInvalidationReason() { return invalidationReason; }
    public void setInvalidationReason(String invalidationReason) {
        this.invalidationReason = invalidationReason;
    }

    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
