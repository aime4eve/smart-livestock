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

    static final BigDecimal DEFAULT_E_METERS = BigDecimal.valueOf(30);

    @Override
    public String source() {
        return "DEFAULT";
    }

    @Override
    public QualityEstimate estimate(Long deviceId) {
        return new QualityEstimate(
                DEFAULT_E_METERS, "UNCALIBRATED", "DEFAULT", 0, Instant.now());
    }
}
