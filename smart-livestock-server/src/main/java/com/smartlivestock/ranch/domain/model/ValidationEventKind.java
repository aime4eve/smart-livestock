package com.smartlivestock.ranch.domain.model;

/**
 * Kind of controlled ground-truth event registered by an operator (L1 truth source).
 * Mirrors the {@code kind} CHECK constraint on {@code fence_validation_events}.
 */
public enum ValidationEventKind {
    /** Animal was driven out of the validation fence; expects a FENCE_BREACH alert. */
    EXIT,
    /** Animal was driven back in; no alert expected. */
    RETURN
}
