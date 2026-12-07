package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Device GPS quality DTO. {@code deviceQualityConfidence} describes the
 * estimate itself (HIGH/MEDIUM/LOW/UNCALIBRATED); it is deliberately named
 * differently from {@link AlertDto#alertConfidence()}, which describes one
 * alert (OK/MARGINAL/LOW).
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
        Instant updatedAt
) {
    public static DeviceQualityDto from(DeviceGpsQuality quality) {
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
                quality.getUpdatedAt()
        );
    }
}
