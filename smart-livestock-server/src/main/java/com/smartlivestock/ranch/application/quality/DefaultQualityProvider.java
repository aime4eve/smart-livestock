package com.smartlivestock.ranch.application.quality;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Last-resort estimate: E = 30 m, UNCALIBRATED. Used for devices without
 * enough rest windows and while P6 (reported accuracy) is not delivered.
 */
@Component
public class DefaultQualityProvider implements DeviceQualityProvider {

    public static final BigDecimal DEFAULT_E_METERS = BigDecimal.valueOf(30);
    public static final String DEFAULT_CONFIDENCE = "UNCALIBRATED";
    public static final String DEFAULT_SOURCE = "DEFAULT";

    @Override
    public String source() {
        return "DEFAULT";
    }

    @Override
    public QualityEstimate estimate(Long deviceId) {
        return new QualityEstimate(
                DEFAULT_E_METERS, DEFAULT_CONFIDENCE, DEFAULT_SOURCE, 0, Instant.now());
    }
}
