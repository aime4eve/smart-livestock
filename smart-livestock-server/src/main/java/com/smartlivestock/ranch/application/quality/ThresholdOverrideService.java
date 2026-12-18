package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.application.dto.ThresholdOverrideStatus;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Optional;

/**
 * Rancher's in-guardrail threshold adjustment (issue #141 B4, spec §4,
 * Task 8): PUT validates against [0.5 × E_static, 2 × E_static], DELETE
 * clears, and nothing is ever auto-deleted — an override that drifted out
 * of the interval after a recalibration stays on the row for audit while
 * the engine ignores it (read-side re-check lives in
 * {@link AutoDeviceQualityProvider}).
 *
 * <p>The guardrail basis is always {@link QualityEstimate#eStaticM()} — the
 * static layer the engine's static branch injects against. It must never be
 * the estimate's {@code eMeters()}, because once a valid override is
 * injected {@code eMeters()} <em>is</em> the override and the interval would
 * chase its own tail (a second PUT would be validated against the first
 * override, not against E_static). {@code withEMeters} leaves
 * {@code eStaticM} untouched, so reading it through the provider is safe.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ThresholdOverrideService {

    /** Column scale of threshold_override_m / e_static_m: two decimals. */
    private static final int COLUMN_SCALE = 2;

    private final DeviceGpsQualityRepository qualityRepository;
    private final AutoDeviceQualityProvider qualityProvider;
    private final ThresholdOverrideCache overrideCache;
    private final GpsQualityProperties properties;

    /**
     * Validates and stores the override. The incoming value is normalized to
     * the column scale first so the guardrail judges exactly what will be
     * stored, then compared against the current interval with the ±0.01
     * rounding tolerance. Out of range → 400
     * {@code error.thresholdOutOfGuardrail} with the {min}/{max} endpoints
     * as message args.
     *
     * <p>A device without a static baseline (E_static unresolved — DEFAULT
     * fallback only) has no interval to guardrail against and the override
     * would never be injected, so the write is rejected with
     * {@code error.thresholdNoStaticBaseline}.</p>
     */
    @Transactional
    public ThresholdOverrideStatus put(Long farmId, Long deviceId,
                                       BigDecimal meters, Long userId) {
        QualityEstimate estimate = qualityProvider.estimate(deviceId);
        BigDecimal eStatic = estimate == null ? null : estimate.eStaticM();
        if (eStatic == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.thresholdNoStaticBaseline");
        }
        BigDecimal normalized = meters.setScale(COLUMN_SCALE, RoundingMode.HALF_UP);
        if (!ThresholdOverrideGuardrails.inGuardrail(normalized, eStatic)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.thresholdOutOfGuardrail",
                    new Object[] {ThresholdOverrideGuardrails.lowerBound(eStatic),
                            ThresholdOverrideGuardrails.upperBound(eStatic)});
        }

        if (qualityRepository.findById(deviceId).isPresent()) {
            qualityRepository.updateThresholdOverride(deviceId, normalized);
        } else {
            // Row-creation precedent of DeviceGpsQualityRecomputeService, but
            // minimal: identity + static identity from the estimate, zeroed
            // counters, empty window. The insert path is the only full-row
            // write that carries the override (the mapper update path never
            // touches the column).
            qualityRepository.save(minimalRow(deviceId, estimate, normalized));
        }
        // The engine resolves E per frame through the provider's cache —
        // drop the entry so the new value is visible on the next estimate.
        overrideCache.evict(deviceId);
        log.info("audit.device.thresholdOverride deviceId={} farmId={} meters={} "
                        + "eStatic={} createdBy={}",
                deviceId, farmId, normalized, eStatic, userId);
        return status(farmId, deviceId);
    }

    /**
     * Clears the override (back to pure E_static). The row — when one exists
     * — is kept for audit; clearing is a targeted null write and a no-op on
     * devices without a quality row.
     */
    @Transactional
    public ThresholdOverrideStatus delete(Long farmId, Long deviceId) {
        qualityRepository.updateThresholdOverride(deviceId, null);
        overrideCache.evict(deviceId);
        log.info("audit.device.thresholdOverrideClear deviceId={} farmId={}",
                deviceId, farmId);
        return status(farmId, deviceId);
    }

    /**
     * Override state for the quality UI (Task 10 reuses this):
     * persisted value + whether the engine actually applies it right now.
     * {@code overrideValid} mirrors the provider's injection predicate
     * exactly — static engine mode, E_static resolved, override inside the
     * current interval — so a stale override after a recalibration reports
     * {@code overrideValid=false} while keeping its value (B4).
     */
    @Transactional(readOnly = true)
    public ThresholdOverrideStatus status(Long farmId, Long deviceId) {
        BigDecimal override = qualityRepository.findById(deviceId)
                .map(DeviceGpsQuality::getThresholdOverrideM)
                .orElse(null);
        QualityEstimate estimate = qualityProvider.estimate(deviceId);
        BigDecimal eStatic = estimate == null ? null : estimate.eStaticM();
        boolean overrideValid = eStatic != null && override != null
                && "static".equals(properties.effectiveEngineUses())
                && ThresholdOverrideGuardrails.inGuardrail(override, eStatic);
        BigDecimal min = eStatic == null ? null
                : ThresholdOverrideGuardrails.lowerBound(eStatic);
        BigDecimal max = eStatic == null ? null
                : ThresholdOverrideGuardrails.upperBound(eStatic);
        return new ThresholdOverrideStatus(override, overrideValid, min, max, eStatic);
    }

    /** Minimal first row so the override has somewhere to live. */
    private static DeviceGpsQuality minimalRow(Long deviceId,
                                               QualityEstimate estimate,
                                               BigDecimal override) {
        Instant now = Instant.now();
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(deviceId);
        quality.setEP50M(estimate.eP50M());
        quality.setEP95M(estimate.eMeters());
        quality.setEStaticM(estimate.eStaticM());
        quality.setEStaticSource(Optional.ofNullable(estimate.staticSource())
                .orElse("MODEL_DEFAULT"));
        quality.setThresholdOverrideM(override);
        quality.setConfidence(Optional.ofNullable(estimate.confidence())
                .orElse(DefaultQualityProvider.DEFAULT_CONFIDENCE));
        quality.setSource(Optional.ofNullable(estimate.source())
                .orElse(DefaultQualityProvider.DEFAULT_SOURCE));
        quality.setSampleCount(0);
        quality.setRestSampleCount(0);
        quality.setWindowStart(now);
        quality.setWindowEnd(now);
        quality.setDetails("{\"origin\":\"THRESHOLD_OVERRIDE\"}");
        quality.setUpdatedAt(now);
        return quality;
    }
}
