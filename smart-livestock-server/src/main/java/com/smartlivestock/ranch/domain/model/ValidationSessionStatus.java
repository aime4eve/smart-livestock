package com.smartlivestock.ranch.domain.model;

/**
 * Lifecycle of a fence validation session (spec §6.1):
 * DRAFT -> READY -> RUNNING -> NATURAL -> COMPLETED, plus ABORTED from any
 * non-terminal state. The value domain mirrors the {@code status} CHECK
 * constraint on {@code fence_validation_sessions}.
 */
public enum ValidationSessionStatus {
    DRAFT,
    READY,
    RUNNING,
    NATURAL,
    COMPLETED,
    ABORTED
}
