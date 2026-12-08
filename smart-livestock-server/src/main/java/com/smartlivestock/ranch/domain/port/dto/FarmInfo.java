package com.smartlivestock.ranch.domain.port.dto;

import java.math.BigDecimal;

public record FarmInfo(Long id, Long tenantId, String name, BigDecimal latitude, BigDecimal longitude,
                       String alertMode) {

    /** Compatibility constructor for callers that do not care about the alert mode. */
    public FarmInfo(Long id, Long tenantId, String name, BigDecimal latitude, BigDecimal longitude) {
        this(id, tenantId, name, latitude, longitude, "LEGACY");
    }
}
