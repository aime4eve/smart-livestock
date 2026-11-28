package com.smartlivestock.ranch.domain.model;

/**
 * Operator verdict for one real alert during the natural-observation window
 * (L2 review). UNSURE is counted separately and is not folded into either
 * TRUE or FALSE. Mirrors the {@code verdict} CHECK constraint on
 * {@code fence_validation_alert_reviews}.
 */
public enum ReviewVerdict {
    TRUE,
    FALSE,
    UNSURE
}
