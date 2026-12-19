package com.smartlivestock.ranch.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnTransformer;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "device_gps_quality")
public class DeviceGpsQualityJpaEntity {

    @Id
    @Column(name = "device_id")
    private Long deviceId;

    @Column(name = "e_p50_m", precision = 8, scale = 2)
    private BigDecimal eP50M;

    @Column(name = "e_p95_m", precision = 8, scale = 2)
    private BigDecimal eP95M;

    /** Static positioning error (#141): calibration-point P90 or model RTK constant. */
    @jakarta.persistence.Column(name = "e_static_m", precision = 8, scale = 2)
    private BigDecimal eStaticM;

    /**
     * Provenance of {@code eStaticM} (#141 B1/R3). NOT NULL + DEFAULT +
     * CHECK (chk_dgq_static_source) live in the DB migration; JPA only
     * maps the column.
     */
    @Column(name = "e_static_source", length = 30)
    private String eStaticSource = "MODEL_DEFAULT";

    /**
     * Rancher's in-guardrail threshold adjustment in meters (#141 B4).
     * Nullable; NULL = no override. Deliberately written only through the
     * targeted {@code updateThresholdOverride} query — full-row saves keep
     * this column untouched so recomputes cannot clobber it.
     */
    @Column(name = "threshold_override_m", precision = 8, scale = 2)
    private BigDecimal thresholdOverrideM;

    /**
     * Per-device trust start for every E source (lifecycle spec §2.1, M3).
     * Nullable; NULL = not set, current behaviour. Deliberately written only
     * through the targeted {@code updateEffectiveSince} query — full-row
     * saves keep this column untouched so recomputes cannot clobber it
     * (same write-protection contract as {@code threshold_override_m}).
     */
    @Column(name = "effective_since")
    private Instant effectiveSince;

    @Column(name = "confidence", nullable = false, length = 20)
    private String confidence;

    @Column(name = "source", nullable = false, length = 20)
    private String source;

    @Column(name = "sample_count", nullable = false)
    private Integer sampleCount = 0;

    @Column(name = "rest_sample_count", nullable = false)
    private Integer restSampleCount = 0;

    @Column(name = "snr_median", precision = 4, scale = 1)
    private BigDecimal snrMedian;

    @Column(name = "window_start")
    private Instant windowStart;

    @Column(name = "window_end")
    private Instant windowEnd;

    @Column(name = "details", columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String details;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    protected void touch() {
        this.updatedAt = Instant.now();
    }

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
