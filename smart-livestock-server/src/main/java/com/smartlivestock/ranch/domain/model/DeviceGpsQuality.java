package com.smartlivestock.ranch.domain.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Current per-device GPS quality estimate (issue #78). {@code eP95M} is the
 * envelope estimate (median of rest-window P90 spreads since #141); the alert
 * engine consumes the layer selected by
 * {@code smartlivestock.gps-quality.engine-uses} (default {@code eStaticM},
 * the static positioning error — #141 user ruling 2026-12-18);
 * {@code eP50M} is display-only. {@code eStaticSource} names where
 * {@code eStaticM} came from (CALIBRATION_SESSION / CALIBRATION_POINT /
 * REPORTED_ACCURACY / MODEL_DEFAULT — #141 B1/R3).
 *
 * <p>{@code thresholdOverrideM} is the rancher's in-guardrail adjustment
 * (#141 B4): the engine consumes it only while it stays inside
 * [0.5 × eStaticM, 2 × eStaticM]; it is orthogonal user state — recomputes
 * never touch it (audit preservation), only the threshold-override API
 * writes it.</p>
 */
public class DeviceGpsQuality {

    private Long deviceId;
    private BigDecimal eP50M;
    private BigDecimal eP95M;
    private BigDecimal eStaticM;
    /** Provenance of {@code eStaticM} (#141 B1/R3); never {@code null}. */
    private String eStaticSource = "MODEL_DEFAULT";
    /** Rancher's in-guardrail threshold adjustment in meters (#141 B4); null = none. */
    private BigDecimal thresholdOverrideM;
    /**
     * Per-device trust start for every E source (lifecycle spec §2.1); null =
     * not set. Orthogonal user/admin state like {@code thresholdOverrideM} —
     * recomputes never touch it: this object is built by recompute WITHOUT it
     * and the mapper's full-row update path keeps the column out, so only the
     * targeted repository write can change it.
     */
    private Instant effectiveSince;
    private String confidence;
    private String source;
    private Integer sampleCount = 0;
    private Integer restSampleCount = 0;
    private BigDecimal snrMedian;
    private Instant windowStart;
    private Instant windowEnd;
    private String details;
    private Instant updatedAt;

    public Long getDeviceId() { return deviceId; }
    public void setDeviceId(Long deviceId) { this.deviceId = deviceId; }

    public BigDecimal getEP50M() { return eP50M; }
    public void setEP50M(BigDecimal eP50M) { this.eP50M = eP50M; }

    public BigDecimal getEP95M() { return eP95M; }
    public void setEP95M(BigDecimal eP95M) { this.eP95M = eP95M; }

    public BigDecimal getEStaticM() { return eStaticM; }
    public void setEStaticM(BigDecimal eStaticM) { this.eStaticM = eStaticM; }

    public String getEStaticSource() { return eStaticSource; }
    public void setEStaticSource(String eStaticSource) { this.eStaticSource = eStaticSource; }

    public BigDecimal getThresholdOverrideM() { return thresholdOverrideM; }
    public void setThresholdOverrideM(BigDecimal thresholdOverrideM) {
        this.thresholdOverrideM = thresholdOverrideM;
    }

    public Instant getEffectiveSince() { return effectiveSince; }
    public void setEffectiveSince(Instant effectiveSince) {
        this.effectiveSince = effectiveSince;
    }

    public String getConfidence() { return confidence; }
    public void setConfidence(String confidence) { this.confidence = confidence; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public Integer getSampleCount() { return sampleCount; }
    public void setSampleCount(Integer sampleCount) { this.sampleCount = sampleCount; }

    public Integer getRestSampleCount() { return restSampleCount; }
    public void setRestSampleCount(Integer restSampleCount) { this.restSampleCount = restSampleCount; }

    public BigDecimal getSnrMedian() { return snrMedian; }
    public void setSnrMedian(BigDecimal snrMedian) { this.snrMedian = snrMedian; }

    public Instant getWindowStart() { return windowStart; }
    public void setWindowStart(Instant windowStart) { this.windowStart = windowStart; }

    public Instant getWindowEnd() { return windowEnd; }
    public void setWindowEnd(Instant windowEnd) { this.windowEnd = windowEnd; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
