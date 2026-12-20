package com.smartlivestock.ranch.application.quality;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One device-quality estimate (issue #78). {@code source} is the
 * {@code device_gps_quality.source} value: REPORTED_ACCURACY, HISTORICAL_REST
 * or DEFAULT. {@code confidence} is HIGH / MEDIUM / LOW / UNCALIBRATED.
 *
 * <p>#141 (2026-12-18): {@code eStaticM} is the device's static positioning
 * error — per-device when a calibration point has enough near-point frames
 * ({@code staticSource=CALIBRATION_POINT}), else the model-level RTK constant
 * ({@code MODEL_DEFAULT}). The alert engine consumes the layer selected by
 * {@code smartlivestock.gps-quality.engine-uses} (default static, user
 * ruling); {@link #eMeters()} stays the raw envelope estimate so persistence
 * keeps all layers separately.</p>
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
        Integer restSampleCount,
        /** Static positioning error (#141); null when not estimated. */
        BigDecimal eStaticM,
        /** CALIBRATION_POINT / MODEL_DEFAULT / null (no static estimate). */
        String staticSource,
        /**
         * Lower bound of the window set behind this estimate (lifecycle plan
         * Task 9, review ISS-02): the start of the oldest qualified window of
         * the sliding set — only set in sliding mode. Null (rolling, DEFAULT
         * fallback, mock estimates) means "no window-set component", so the
         * persistence layer falls back to its calendar floor when computing
         * {@code window_start}.
         */
        Instant estimationWindowFrom
) {

    /** Compatibility constructor for providers that only estimate p95. */
    public QualityEstimate(BigDecimal eMeters, String confidence, String source,
                           Integer sampleCount, Instant updatedAt) {
        this(eMeters, confidence, source, sampleCount, updatedAt, null, 0, null, null, null);
    }

    public QualityEstimate(BigDecimal eMeters, String confidence, String source,
                           Integer sampleCount, Instant updatedAt, BigDecimal eP50M) {
        this(eMeters, confidence, source, sampleCount, updatedAt, eP50M, 0, null, null, null);
    }

    public QualityEstimate(BigDecimal eMeters, String confidence, String source,
                           Integer sampleCount, Instant updatedAt,
                           BigDecimal eP50M, Integer restSampleCount) {
        this(eMeters, confidence, source, sampleCount, updatedAt,
                eP50M, restSampleCount, null, null, null);
    }

    /**
     * Pre-Task-9 canonical shape (review-safe shim): every caller built with
     * nine components carries no window-set bound.
     */
    public QualityEstimate(BigDecimal eMeters, String confidence, String source,
                           Integer sampleCount, Instant updatedAt,
                           BigDecimal eP50M, Integer restSampleCount,
                           BigDecimal eStaticM, String staticSource) {
        this(eMeters, confidence, source, sampleCount, updatedAt,
                eP50M, restSampleCount, eStaticM, staticSource, null);
    }

    /** Copy with a different engine-facing eMeters (#141 engine-uses switch). */
    public QualityEstimate withEMeters(BigDecimal overridden) {
        return new QualityEstimate(overridden, confidence, source, sampleCount,
                updatedAt, eP50M, restSampleCount, eStaticM, staticSource,
                estimationWindowFrom);
    }

    /** Copy with a static-layer overlay (#141 live-verification fix): the
     * resolver must apply even when the envelope provider had no rest
     * windows and fell back to DEFAULT — e.g. TB-channel devices whose
     * telemetry carries no activity_class, so the HISTORICAL provider
     * returns null before its embedded resolver call ever runs. */
    public QualityEstimate withStatic(BigDecimal eStaticM, String staticSource) {
        return new QualityEstimate(eMeters, confidence, source, sampleCount,
                updatedAt, eP50M, restSampleCount, eStaticM, staticSource,
                estimationWindowFrom);
    }
}
