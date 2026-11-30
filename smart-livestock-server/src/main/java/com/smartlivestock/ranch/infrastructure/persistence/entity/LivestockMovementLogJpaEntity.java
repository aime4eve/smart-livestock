package com.smartlivestock.ranch.infrastructure.persistence.entity;

import com.smartlivestock.ranch.domain.model.MovementState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Maps {@code livestock_movement_logs}, a monthly-partitioned table (no
 * single-column PK, like the other time-series tables).
 */
@Entity
@Table(name = "livestock_movement_logs")
public class LivestockMovementLogJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "livestock_id", nullable = false)
    private Long livestockId;

    @Column(name = "device_id", nullable = false)
    private Long deviceId;

    @Column(name = "farm_id", nullable = false)
    private Long farmId;

    @Column(name = "prev_recorded_at")
    private Instant prevRecordedAt;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(name = "distance_m", precision = 8, scale = 2, nullable = false)
    private BigDecimal distanceM;

    @Column(name = "speed_mps", precision = 6, scale = 2)
    private BigDecimal speedMps;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement_state", nullable = false, length = 20)
    private MovementState movementState;

    @Column(name = "source", nullable = false, length = 20)
    private String source;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getLivestockId() { return livestockId; }
    public void setLivestockId(Long livestockId) { this.livestockId = livestockId; }

    public Long getDeviceId() { return deviceId; }
    public void setDeviceId(Long deviceId) { this.deviceId = deviceId; }

    public Long getFarmId() { return farmId; }
    public void setFarmId(Long farmId) { this.farmId = farmId; }

    public Instant getPrevRecordedAt() { return prevRecordedAt; }
    public void setPrevRecordedAt(Instant prevRecordedAt) { this.prevRecordedAt = prevRecordedAt; }

    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }

    public BigDecimal getDistanceM() { return distanceM; }
    public void setDistanceM(BigDecimal distanceM) { this.distanceM = distanceM; }

    public BigDecimal getSpeedMps() { return speedMps; }
    public void setSpeedMps(BigDecimal speedMps) { this.speedMps = speedMps; }

    public MovementState getMovementState() { return movementState; }
    public void setMovementState(MovementState movementState) { this.movementState = movementState; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
