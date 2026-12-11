package com.smartlivestock.ranch.application.dto;

import java.math.BigDecimal;

/** P3-T5: one device's persisted GPS quality inside a site. */
public record DeviceQualityItem(
        Long deviceId,
        Long livestockId,
        String livestockCode,
        BigDecimal eP95M,
        String confidence,
        String source,
        boolean lowConfidence
) {
}
