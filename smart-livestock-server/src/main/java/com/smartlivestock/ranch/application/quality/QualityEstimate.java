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
        Instant updatedAt
) {
}
