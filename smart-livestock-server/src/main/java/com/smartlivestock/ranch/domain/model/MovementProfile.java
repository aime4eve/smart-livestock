package com.smartlivestock.ranch.domain.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One animal's own movement picture (issue #23, rulings D1 / D2 / D3).
 *
 * <p>Learned from the animal's trusted fix pairs over a rolling window of
 * farm-local days. With at least {@code minQualifiedDays} qualified days
 * the profile is LEARNED and {@code thresholdMps} replaces the species
 * ceiling when judging the animal's fixes; until then the animal keeps the
 * species ceiling and the profile is DEFAULT (speed fields null).
 */
public class MovementProfile {

    public enum Source { DEFAULT, LEARNED }

    private Long livestockId;
    private Long farmId;
    private Source source = Source.DEFAULT;
    private BigDecimal speedP50Mps;
    private BigDecimal speedP95Mps;
    private BigDecimal speedMaxMps;
    /** The ruler applied while LEARNED: min(max(k × P95, floor), species ceiling). */
    private BigDecimal thresholdMps;
    private int sampleCount;
    private int qualifiedDays;
    private Instant windowStart;
    private Instant computedAt;
    private String algorithmVersion;

    public Long getLivestockId() { return livestockId; }
    public void setLivestockId(Long livestockId) { this.livestockId = livestockId; }

    public Long getFarmId() { return farmId; }
    public void setFarmId(Long farmId) { this.farmId = farmId; }

    public Source getSource() { return source; }
    public void setSource(Source source) { this.source = source; }

    public BigDecimal getSpeedP50Mps() { return speedP50Mps; }
    public void setSpeedP50Mps(BigDecimal speedP50Mps) { this.speedP50Mps = speedP50Mps; }

    public BigDecimal getSpeedP95Mps() { return speedP95Mps; }
    public void setSpeedP95Mps(BigDecimal speedP95Mps) { this.speedP95Mps = speedP95Mps; }

    public BigDecimal getSpeedMaxMps() { return speedMaxMps; }
    public void setSpeedMaxMps(BigDecimal speedMaxMps) { this.speedMaxMps = speedMaxMps; }

    public BigDecimal getThresholdMps() { return thresholdMps; }
    public void setThresholdMps(BigDecimal thresholdMps) { this.thresholdMps = thresholdMps; }

    public int getSampleCount() { return sampleCount; }
    public void setSampleCount(int sampleCount) { this.sampleCount = sampleCount; }

    public int getQualifiedDays() { return qualifiedDays; }
    public void setQualifiedDays(int qualifiedDays) { this.qualifiedDays = qualifiedDays; }

    public Instant getWindowStart() { return windowStart; }
    public void setWindowStart(Instant windowStart) { this.windowStart = windowStart; }

    public Instant getComputedAt() { return computedAt; }
    public void setComputedAt(Instant computedAt) { this.computedAt = computedAt; }

    public String getAlgorithmVersion() { return algorithmVersion; }
    public void setAlgorithmVersion(String algorithmVersion) { this.algorithmVersion = algorithmVersion; }

    public boolean isLearned() { return source == Source.LEARNED; }
}
