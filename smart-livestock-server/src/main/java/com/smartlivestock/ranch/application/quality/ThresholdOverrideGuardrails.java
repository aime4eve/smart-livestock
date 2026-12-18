package com.smartlivestock.ranch.application.quality;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pure guardrail arithmetic for the rancher threshold override
 * (issue #141 B4, Task 8). One authority for both sides of the rule:
 * the write-side PUT validation and the read-side engine re-check in
 * {@link AutoDeviceQualityProvider} must never drift apart, so the interval
 * lives here instead of in either caller.
 *
 * <p>A static helper class rather than a bean on purpose: both the service
 * and the provider need it, and a bean would force a dependency edge
 * between them (the service already depends on the provider for its
 * estimate — a second edge the other way would be a constructor cycle).</p>
 */
public final class ThresholdOverrideGuardrails {

    /** Guardrail interval: [0.5 × E, 2 × E] (spec §4 B4). */
    public static final BigDecimal LOW_FACTOR = new BigDecimal("0.5");
    public static final BigDecimal HIGH_FACTOR = BigDecimal.valueOf(2);
    /** Rounding tolerance ±0.01 m: the column stores two decimals. */
    static final BigDecimal ROUNDING_TOLERANCE = new BigDecimal("0.01");

    private ThresholdOverrideGuardrails() {
    }

    /**
     * Read/write predicate: {@code override} counts as valid while
     * {@code 0.5 × E − 0.01 ≤ override ≤ 2 × E + 0.01}. Comparison is
     * {@link BigDecimal#compareTo} so scale differences never matter.
     */
    public static boolean inGuardrail(BigDecimal override, BigDecimal eStatic) {
        BigDecimal low = eStatic.multiply(LOW_FACTOR).subtract(ROUNDING_TOLERANCE);
        BigDecimal high = eStatic.multiply(HIGH_FACTOR).add(ROUNDING_TOLERANCE);
        return override.compareTo(low) >= 0 && override.compareTo(high) <= 0;
    }

    /** Display lower bound 0.5 × E (two decimals, HALF_UP) for messages/UI. */
    public static BigDecimal lowerBound(BigDecimal eStatic) {
        return eStatic.multiply(LOW_FACTOR).setScale(2, RoundingMode.HALF_UP);
    }

    /** Display upper bound 2 × E (two decimals, HALF_UP) for messages/UI. */
    public static BigDecimal upperBound(BigDecimal eStatic) {
        return eStatic.multiply(HIGH_FACTOR).setScale(2, RoundingMode.HALF_UP);
    }
}
