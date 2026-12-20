package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.application.quality.ThresholdOverrideGuardrails;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Device GPS quality DTO. {@code deviceQualityConfidence} describes the
 * estimate itself (HIGH/MEDIUM/LOW/UNCALIBRATED); it is deliberately named
 * differently from {@link AlertDto#alertConfidence()}, which describes one
 * alert (OK/MARGINAL/LOW).
 *
 * <p>D-W1 (lifecycle walkthrough 2026-12-20): the device-detail quality card
 * renders the engine's effective static layer, so this DTO now carries
 * {@code eStaticM}/{@code eStaticSource} straight from the persisted row
 * (null static value → null fields, the card keeps its legacy rows only).
 * {@code thresholdOverrideM}/{@code thresholdOverrideValid} use the minimal
 * read caliber: the persisted override plus the
 * {@link ThresholdOverrideGuardrails} interval check against this row's
 * {@code eStaticM}. That omits the engine-mode gate of
 * {@code ThresholdOverrideService.status} (engine-uses defaults to static);
 * the tuning UI keeps consuming {@code status} as the full-predicate
 * authority, so the two never drift on the interval arithmetic itself.</p>
 */
public record DeviceQualityDto(
        Long deviceId,
        BigDecimal eP50M,
        BigDecimal eP95M,
        String deviceQualityConfidence,
        String source,
        Integer sampleCount,
        Integer restSampleCount,
        BigDecimal snrMedian,
        Instant windowStart,
        Instant windowEnd,
        Instant updatedAt,
        BigDecimal eStaticM,
        String eStaticSource,
        BigDecimal thresholdOverrideM,
        Boolean thresholdOverrideValid
) {
    public static DeviceQualityDto from(DeviceGpsQuality quality) {
        BigDecimal eStatic = quality.getEStaticM();
        BigDecimal override = quality.getThresholdOverrideM();
        return new DeviceQualityDto(
                quality.getDeviceId(),
                quality.getEP50M(),
                quality.getEP95M(),
                quality.getConfidence(),
                quality.getSource(),
                quality.getSampleCount(),
                quality.getRestSampleCount(),
                quality.getSnrMedian(),
                quality.getWindowStart(),
                quality.getWindowEnd(),
                quality.getUpdatedAt(),
                eStatic,
                quality.getEStaticSource(),
                override,
                // Minimal caliber: valid iff a static baseline exists and the
                // override sits inside [0.5 × E, 2 × E] (±0.01 tolerance).
                eStatic != null && override != null
                        && ThresholdOverrideGuardrails.inGuardrail(override, eStatic)
        );
    }
}
