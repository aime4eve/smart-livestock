package com.smartlivestock.ranch.domain.model;

/**
 * Pairing outcome of a controlled ground-truth event. VOID marks an
 * operator-voided mis-registration and is excluded from every metric
 * denominator. Mirrors the {@code outcome} CHECK constraint on
 * {@code fence_validation_events}.
 */
public enum ValidationOutcome {
    PENDING,
    HIT,
    MISS,
    VOID
}
