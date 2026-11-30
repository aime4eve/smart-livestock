package com.smartlivestock.ranch.infrastructure.persistence.entity;

import com.smartlivestock.ranch.domain.model.MovementProfile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/** Maps {@code livestock_movement_profiles}, one row per animal. */
@Entity
@Table(name = "livestock_movement_profiles")
public class MovementProfileJpaEntity {

    @Id
    @Column(name = "livestock_id", nullable = false)
    private Long livestockId;

    @Column(name = "farm_id", nullable = false)
    private Long farmId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 12)
    private MovementProfile.Source source;

    @Column(name = "speed_p50_mps", precision = 7, scale = 4)
    private BigDecimal speedP50Mps;

    @Column(name = "speed_p95_mps", precision = 7, scale = 4)
    private BigDecimal speedP95Mps;

    @Column(name = "speed_max_mps", precision = 7, scale = 4)
    private BigDecimal speedMaxMps;

    @Column(name = "threshold_mps", precision = 7, scale = 4)
    private BigDecimal thresholdMps;

    @Column(name = "sample_count", nullable = false)
    private Integer sampleCount;

    @Column(name = "qualified_days", nullable = false)
    private Integer qualifiedDays;

    @Column(name = "window_start")
    private Instant windowStart;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt;

    @Column(name = "algorithm_version", nullable = false, length = 16)
    private String algorithmVersion;

    public Long getLivestockId() { return livestockId; }
    public void setLivestockId(Long livestockId) { this.livestockId = livestockId; }

    public Long getFarmId() { return farmId; }
    public void setFarmId(Long farmId) { this.farmId = farmId; }

    public MovementProfile.Source getSource() { return source; }
    public void setSource(MovementProfile.Source source) { this.source = source; }

    public BigDecimal getSpeedP50Mps() { return speedP50Mps; }
    public void setSpeedP50Mps(BigDecimal speedP50Mps) { this.speedP50Mps = speedP50Mps; }

    public BigDecimal getSpeedP95Mps() { return speedP95Mps; }
    public void setSpeedP95Mps(BigDecimal speedP95Mps) { this.speedP95Mps = speedP95Mps; }

    public BigDecimal getSpeedMaxMps() { return speedMaxMps; }
    public void setSpeedMaxMps(BigDecimal speedMaxMps) { this.speedMaxMps = speedMaxMps; }

    public BigDecimal getThresholdMps() { return thresholdMps; }
    public void setThresholdMps(BigDecimal thresholdMps) { this.thresholdMps = thresholdMps; }

    public Integer getSampleCount() { return sampleCount; }
    public void setSampleCount(Integer sampleCount) { this.sampleCount = sampleCount; }

    public Integer getQualifiedDays() { return qualifiedDays; }
    public void setQualifiedDays(Integer qualifiedDays) { this.qualifiedDays = qualifiedDays; }

    public Instant getWindowStart() { return windowStart; }
    public void setWindowStart(Instant windowStart) { this.windowStart = windowStart; }

    public Instant getComputedAt() { return computedAt; }
    public void setComputedAt(Instant computedAt) { this.computedAt = computedAt; }

    public String getAlgorithmVersion() { return algorithmVersion; }
    public void setAlgorithmVersion(String algorithmVersion) { this.algorithmVersion = algorithmVersion; }
}
