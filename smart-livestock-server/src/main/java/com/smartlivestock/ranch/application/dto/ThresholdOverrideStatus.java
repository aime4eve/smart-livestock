package com.smartlivestock.ranch.application.dto;

import java.math.BigDecimal;

/**
 * Threshold-override state for one device (issue #141 B4, Task 8).
 *
 * <p>{@code thresholdOverrideM} is the persisted adjustment — it survives a
 * recalibration (no auto-delete, audit preservation) even when it stops
 * being effective. {@code overrideValid=false} with a non-null override
 * means exactly that: the engine is ignoring it because the current
 * E_static moved the guardrail interval; the UI renders the slider grey and
 * asks the rancher to re-set it.</p>
 *
 * <p>{@code guardrailMinM}/{@code guardrailMaxM} mirror the current
 * [0.5 × E, 2 × E] endpoints for the slider rails; {@code eStaticM} is the
 * static layer they are derived from. Computed by
 * {@code ThresholdOverrideService.status} and reused by the Task 10
 * three-layer quality endpoint.</p>
 */
public record ThresholdOverrideStatus(
        BigDecimal thresholdOverrideM,
        boolean overrideValid,
        BigDecimal guardrailMinM,
        BigDecimal guardrailMaxM,
        BigDecimal eStaticM
) {
}
