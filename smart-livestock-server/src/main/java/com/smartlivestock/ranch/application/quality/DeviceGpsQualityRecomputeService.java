package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Issue #78 D5 / P3-T2: recompute the persisted per-device GPS quality row.
 * The alert engine keeps using {@link DeviceQualityProvider}; this table backs
 * the quality page and the feedback loop (P3-T4/T5, P5). Rolling 30 days,
 * idempotent upsert by device id.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceGpsQualityRecomputeService {

    private static final Duration LOOKBACK = Duration.ofDays(30);

    private final DeviceSignalPort deviceSignalPort;
    private final HistoricalRestQualityProvider historicalProvider;
    private final DefaultQualityProvider defaultProvider;
    private final DeviceGpsQualityRepository qualityRepository;
    private final StaticErrorResolver staticResolver;
    /** Plan Task 9: the e-window-semantics switch + sliding maxAge floor
     *  for the dual-component window_start (review ISS-02). */
    private final GpsQualityProperties properties;

    /** Recomputes every installed device; returns the number of rows written. */
    @Transactional
    public int recomputeAll() {
        Set<Long> deviceIds = new TreeSet<>();
        deviceSignalPort.findInstalledDeviceSignals().stream()
                .map(DeviceSignalPort.DeviceSignal::deviceId)
                .filter(Objects::nonNull)
                .forEach(deviceIds::add);
        for (Long deviceId : deviceIds) {
            recompute(deviceId);
        }
        return deviceIds.size();
    }

    @Transactional
    public DeviceGpsQuality recompute(Long deviceId) {
        QualityEstimate estimate = historicalProvider.estimate(deviceId);
        if (estimate == null) {
            // R6: no rest estimate keeps the DEFAULT source, not a fake
            // HISTORICAL row.
            estimate = defaultProvider.estimate(deviceId);
        }
        Instant now = Instant.now();
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(deviceId);
        quality.setEP95M(estimate.eMeters());
        quality.setEP50M(estimate.eP50M() != null ? estimate.eP50M() : estimate.eMeters());
        quality.setEStaticM(estimate.eStaticM());
        // #141 B1/R3: provenance lives in its own NOT NULL column now; the
        // details JSONB no longer carries a staticSource key.
        // #141 live-verification fix: the resolver overlay also applies on
        // the persistence path — a DEFAULT-fallback device (no rest windows)
        // still gets its calibration session recorded as e_static.
        String staticSource = estimate.staticSource();
        if (estimate.eStaticM() == null) {
            StaticErrorResolver.StaticEstimation overlay = staticResolver.resolve(deviceId);
            if (overlay != null && overlay.eStaticM() != null) {
                quality.setEStaticM(overlay.eStaticM());
                staticSource = overlay.source();
            }
        }
        quality.setEStaticSource(staticSource == null ? "MODEL_DEFAULT" : staticSource);
        quality.setConfidence(estimate.confidence());
        quality.setSource(estimate.source());
        quality.setSampleCount(estimate.sampleCount() == null ? 0 : estimate.sampleCount());
        quality.setRestSampleCount(
                estimate.restSampleCount() == null ? 0 : estimate.restSampleCount());
        // Lifecycle spec §2.1/§2.2 / plan Task 8+9 (review ISS-02): window_start
        // stops being a decorative now−30d stamp and records the REAL
        // estimation-window lower bound. rolling keeps the Task-8 single
        // component — max(effective_since, 30-day calendar bound) — and never
        // reads the estimate's window-set bound (a rolling estimate never
        // carries one). sliding completes the dual component: the estimate
        // carries the oldest kept window's start, floored at now−maxAge when
        // the window set is absent (DEFAULT fallback) — realStart =
        // max(effective_since, window-set start, now−maxAge); with
        // effective_since NULL only the window-set component speaks.
        Instant effectiveSince = qualityRepository.findById(deviceId)
                .map(DeviceGpsQuality::getEffectiveSince)
                .orElse(null);
        Instant windowSetBound = null;
        if (properties.isSlidingWindow()) {
            Instant maxAgeFloor = now.minus(Duration.ofDays(
                    properties.getStaticWindow().getMaxAgeDays()));
            windowSetBound = estimate.estimationWindowFrom() != null
                    ? estimate.estimationWindowFrom()
                    : maxAgeFloor;
        }
        quality.setWindowStart(windowSetBound != null
                ? TrustStartPolicy.sampleWindowFrom(windowSetBound, effectiveSince)
                : TrustStartPolicy.sampleWindowFrom(now.minus(LOOKBACK), effectiveSince));
        quality.setWindowEnd(now);
        quality.setDetails("{\"lookbackDays\":30,\"windowHours\":2}");
        quality.setUpdatedAt(now);
        DeviceGpsQuality saved = qualityRepository.save(quality);
        log.debug("Recomputed GPS quality for device [{}]: E={}m source={} confidence={}",
                deviceId, saved.getEP95M(), saved.getSource(), saved.getConfidence());
        return saved;
    }
}
