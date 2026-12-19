package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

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
    private final DeviceGpsQualityRepository qualityRepository;
    private final ThresholdOverrideCache overrideCache;
    private final StaticErrorResolver staticResolver;

    public AutoDeviceQualityProvider(List<DeviceQualityProvider> delegates,
                                     GpsQualityProperties properties,
                                     DeviceGpsQualityRepository qualityRepository,
                                     ThresholdOverrideCache overrideCache) {
        this(delegates, properties, qualityRepository, overrideCache, null);
    }

    // With multiple constructors Spring needs an explicit injection marker,
    // otherwise it falls back to a non-existent no-arg constructor and the
    // whole context fails to start (caught live on test, 2026-12-19).
    @org.springframework.beans.factory.annotation.Autowired
    public AutoDeviceQualityProvider(List<DeviceQualityProvider> delegates,
                                     GpsQualityProperties properties,
                                     DeviceGpsQualityRepository qualityRepository,
                                     ThresholdOverrideCache overrideCache,
                                     StaticErrorResolver staticResolver) {
        this.delegates = delegates.stream()
                .filter(provider -> !(provider instanceof AutoDeviceQualityProvider))
                .toList();
        this.properties = properties;
        this.qualityRepository = qualityRepository;
        this.overrideCache = overrideCache;
        this.staticResolver = staticResolver;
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
                return selected != null
                        ? applyEngineUses(selected, deviceId) : defaultFallback(deviceId);
            }
            log.warn("Unknown smartlivestock.gps-quality.source '{}', using AUTO", configured);
        }
        for (String source : AUTO_PRIORITY) {
            QualityEstimate estimate = firstOf(source, deviceId);
            if (estimate != null) {
                return applyEngineUses(estimate, deviceId);
            }
        }
        return defaultFallback(deviceId);
    }

    /**
     * #141 (user ruling 2026-12-18): the alert engine consumes the layer
     * selected by {@code smartlivestock.gps-quality.engine-uses} — static
     * (default), p95 or p50. Applied here so the engine code stays untouched
     * and persistence keeps every layer separately.
     */
    private QualityEstimate applyEngineUses(QualityEstimate estimate, Long deviceId) {
        if (estimate == null) {
            return null;
        }
        // #141 live-verification fix (2026-12-19): overlay the static layer
        // regardless of which envelope provider won. A device whose
        // HISTORICAL estimate is null (no rest windows — e.g. TB-channel
        // telemetry without activity_class) must still surface a COMPLETED
        // calibration session as e_static instead of silently losing it to
        // the DEFAULT fallback.
        if (estimate.eStaticM() == null && staticResolver != null) {
            StaticErrorResolver.StaticEstimation overlay = staticResolver.resolve(deviceId);
            if (overlay != null && overlay.eStaticM() != null) {
                estimate = estimate.withStatic(overlay.eStaticM(), overlay.source());
            }
        }
        String uses = properties.effectiveEngineUses();
        switch (uses) {
            case "static" -> {
                if (estimate.eStaticM() != null) {
                    return applyThresholdOverride(
                            estimate.withEMeters(estimate.eStaticM()),
                            estimate.eStaticM(),
                            deviceId);
                }
                log.debug("engine-uses=static but no static estimate for source {}, "
                        + "keeping eMeters as-is", estimate.source());
            }
            case "p50" -> {
                if (estimate.eP50M() != null) {
                    return estimate.withEMeters(estimate.eP50M());
                }
            }
            case "p95", "" -> {
                // Passthrough: raw envelope estimate.
            }
            default -> log.warn("Unknown smartlivestock.gps-quality.engine-uses '{}', "
                    + "keeping eMeters as-is", uses);
        }
        return estimate;
    }

    /**
     * B4 read-side re-check (#141, Task 8): apply the rancher's threshold
     * override only while it stays inside the CURRENT guardrail interval
     * [0.5 × eStatic, 2 × eStatic] — the write-side validated the interval
     * at PUT time, but a later recalibration moves E_static and silently
     * invalidates the stored value; here the engine falls back to E_static
     * (debug log) and the quality GET reports overrideValid=false. The
     * stored value is never auto-deleted (audit preservation).
     *
     * <p>This runs per frame resolution, so the row lookup goes through
     * {@link ThresholdOverrideCache} (short TTL, evicted by the override
     * service on every write) instead of hitting the DB each time. The
     * interval is re-checked on every call against the live {@code eStatic}
     * — the cache never hides an invalidation.</p>
     */
    private QualityEstimate applyThresholdOverride(QualityEstimate estimate,
                                                   BigDecimal eStatic,
                                                   Long deviceId) {
        BigDecimal override = overrideCache
                .get(deviceId, this::loadThresholdOverride)
                .orElse(null);
        if (override == null) {
            return estimate;
        }
        if (ThresholdOverrideGuardrails.inGuardrail(override, eStatic)) {
            return estimate.withEMeters(override);
        }
        log.debug("threshold override {} m outside guardrail [{}, {}] for device [{}] "
                        + "- ignored, using E_static (B4)",
                override,
                ThresholdOverrideGuardrails.lowerBound(eStatic),
                ThresholdOverrideGuardrails.upperBound(eStatic),
                deviceId);
        return estimate;
    }

    /** Cache loader: the rancher's stored override, empty when none. */
    private Optional<BigDecimal> loadThresholdOverride(Long deviceId) {
        return qualityRepository.findById(deviceId)
                .map(DeviceGpsQuality::getThresholdOverrideM)
                .map(Optional::ofNullable)
                .orElse(Optional.empty());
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
