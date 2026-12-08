package com.smartlivestock.ranch.application.quality;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Provider selection for the per-device GPS quality estimate (issue #78).
 *
 * <p>AUTO (default) tries REPORTED_ACCURACY, then HISTORICAL_REST, then
 * DEFAULT. REPORTED/HISTORICAL force one source and fall back to DEFAULT when
 * that source has no estimate. P6 not being delivered is normal: AUTO simply
 * stays on HISTORICAL/DEFAULT.</p>
 */
@Component
@ConfigurationProperties(prefix = "smartlivestock.gps-quality")
@Getter
@Setter
public class GpsQualityProperties {

    private String source = "AUTO";
}
