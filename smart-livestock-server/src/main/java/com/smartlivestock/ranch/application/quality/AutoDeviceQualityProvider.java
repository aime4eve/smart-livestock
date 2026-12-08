package com.smartlivestock.ranch.application.quality;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Composite provider (issue #78): prefers REPORTED_ACCURACY, then
 * HISTORICAL_REST, then DEFAULT. This is what the alert engine injects; P3
 * adds the historical implementation and P6 adds the reported one without
 * touching the engine. When P6 is never delivered, AUTO stays on
 * HISTORICAL/DEFAULT and the product remains fully usable.
 */
@Slf4j
@Component
@Primary
public class AutoDeviceQualityProvider implements DeviceQualityProvider {

    static final List<String> AUTO_PRIORITY =
            List.of("REPORTED_ACCURACY", "HISTORICAL_REST", "DEFAULT");

    private final List<DeviceQualityProvider> delegates;
    private final GpsQualityProperties properties;

    public AutoDeviceQualityProvider(List<DeviceQualityProvider> delegates,
                                     GpsQualityProperties properties) {
        this.delegates = delegates.stream()
                .filter(provider -> !(provider instanceof AutoDeviceQualityProvider))
                .toList();
        this.properties = properties;
    }

    @Override
    public String source() {
        return "AUTO";
    }

    @Override
    public QualityEstimate estimate(Long deviceId) {
        String configured = properties.getSource();
        if (configured != null && !configured.isBlank()
                && !"AUTO".equalsIgnoreCase(configured.trim())) {
            String target = switch (configured.trim().toUpperCase()) {
                case "REPORTED" -> "REPORTED_ACCURACY";
                case "HISTORICAL" -> "HISTORICAL_REST";
                case "DEFAULT" -> "DEFAULT";
                default -> null;
            };
            if (target != null) {
                QualityEstimate selected = firstOf(target, deviceId);
                return selected != null ? selected : defaultFallback(deviceId);
            }
            log.warn("Unknown smartlivestock.gps-quality.source '{}', using AUTO", configured);
        }
        for (String source : AUTO_PRIORITY) {
            QualityEstimate estimate = firstOf(source, deviceId);
            if (estimate != null) {
                return estimate;
            }
        }
        return defaultFallback(deviceId);
    }

    private QualityEstimate firstOf(String source, Long deviceId) {
        for (DeviceQualityProvider provider : delegates) {
            if (!source.equals(provider.source())) {
                continue;
            }
            QualityEstimate estimate = provider.estimate(deviceId);
            if (estimate != null) {
                return estimate;
            }
        }
        return null;
    }

    private QualityEstimate defaultFallback(Long deviceId) {
        QualityEstimate fallback = firstOf("DEFAULT", deviceId);
        if (fallback != null) {
            return fallback;
        }
        return new QualityEstimate(
                DefaultQualityProvider.DEFAULT_E_METERS,
                DefaultQualityProvider.DEFAULT_CONFIDENCE,
                DefaultQualityProvider.DEFAULT_SOURCE,
                0,
                java.time.Instant.now());
    }
}
