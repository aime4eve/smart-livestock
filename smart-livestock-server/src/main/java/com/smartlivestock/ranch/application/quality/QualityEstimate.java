package com.smartlivestock.ranch.application.quality;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One device-quality estimate (issue #78). {@code source} is the
 * {@code device_gps_quality.source} value: REPORTED_ACCURACY, HISTORICAL_REST
 * or DEFAULT. {@code confidence} is HIGH / MEDIUM / LOW / UNCALIBRATED.
 */
public record QualityEstimate(
        BigDecimal eMeters,
        String confidence,
        String source,
        Integer sampleCount,
        Instant updatedAt,
        /** Display-only median; null when the provider has no p50. */
        BigDecimal eP50M,
        /** Frames inside qualifying rest windows; 0 when not applicable. */
        Integer restSampleCount
) {

    /** Compatibility constructor for providers that only estimate p95. */
    public QualityEstimate(BigDecimal eMeters, String confidence, String source,
                           Integer sampleCount, Instant updatedAt) {
        this(eMeters, confidence, source, sampleCount, updatedAt, null, 0);
    }

    public QualityEstimate(BigDecimal eMeters, String confidence, String source,
                           Integer sampleCount, Instant updatedAt, BigDecimal eP50M) {
        this(eMeters, confidence, source, sampleCount, updatedAt, eP50M, 0);
    }
}
