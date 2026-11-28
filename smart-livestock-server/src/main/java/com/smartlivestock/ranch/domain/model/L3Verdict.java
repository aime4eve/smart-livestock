package com.smartlivestock.ranch.domain.model;

/**
 * L3 trajectory-review verdict for a missed event (spec §6.5). Distinguishes
 * missing telemetry (DATA_GAP) from a genuine algorithm miss (ALGORITHM) and
 * from the known {@code insideAnyFence} short-circuit behaviour
 * (STRUCTURAL_MISS), which is listed separately in reports instead of being
 * counted against the detector. NONE is the default, meaning no review yet.
 * Mirrors the {@code l3_verdict} CHECK constraint on
 * {@code fence_validation_events}.
 */
public enum L3Verdict {
    NONE,
    DATA_GAP,
    ALGORITHM,
    STRUCTURAL_MISS
}
