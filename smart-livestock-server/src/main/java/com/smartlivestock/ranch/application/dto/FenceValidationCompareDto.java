package com.smartlivestock.ranch.application.dto;

import java.util.List;

/**
 * Cross-session comparison (spec §7.3): per-metric values of session A and B plus the
 * delta ({@code b - a}), the conclusion change and the comparability flags.
 */
public record FenceValidationCompareDto(
        Long sessionIdA,
        Long sessionIdB,
        String conclusionA,
        String conclusionB,
        boolean conclusionChanged,
        List<MetricComparison> metrics,
        Flags flags) {

    public record MetricComparison(String key, Double a, Double b, Double delta) {
    }

    public record Flags(boolean crossSite, boolean containsForced) {
    }
}
