package com.smartlivestock.ranch.domain.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One evaluated GPS fix of an installed animal (issue #23). Distance is
 * measured from the previous CREDIBLE fix, so a jump or a transport never
 * inflates it; {@code movementState} is the state the fix landed in.
 */
public class LivestockMovementLog {

    private Long id;
    private Long livestockId;
    private Long deviceId;
    private Long farmId;
    private Instant prevRecordedAt;
    private Instant recordedAt;
    private BigDecimal distanceM;
    /** Implied speed from the previous credible fix; null when not inferable. */
    private BigDecimal speedMps;
    private MovementState movementState;
    private String source;
    private Instant createdAt;

    public LivestockMovementLog() {}

    public LivestockMovementLog(Long livestockId, Long deviceId, Long farmId,
                                Instant prevRecordedAt, Instant recordedAt,
                                BigDecimal distanceM, BigDecimal speedMps,
                                MovementState movementState, String source) {
        this.livestockId = livestockId;
        this.deviceId = deviceId;
        this.farmId = farmId;
        this.prevRecordedAt = prevRecordedAt;
        this.recordedAt = recordedAt;
        this.distanceM = distanceM;
        this.speedMps = speedMps;
        this.movementState = movementState;
        this.source = source;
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
