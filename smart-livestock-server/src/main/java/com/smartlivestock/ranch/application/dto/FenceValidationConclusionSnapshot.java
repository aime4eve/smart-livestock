package com.smartlivestock.ranch.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.smartlivestock.ranch.domain.service.FenceValidationMetricsCalculator;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Frozen conclusion snapshot persisted in {@code fence_validation_sessions.conclusion_snapshot}
 * when the session completes (spec §7.2). Reports read this snapshot first so historical
 * sessions keep the metrics that were valid at completion time.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record FenceValidationConclusionSnapshot(
        String conclusion,
        List<FenceValidationMetricsCalculator.MetricItem> metrics,
        List<FenceValidationMetricsCalculator.FailedItem> failed,
        List<String> insufficientReasons,
        Integer datagenExcluded,
        Boolean forced,
        Integer observationHours,
        Window window,
        Counts counts) {

    public record Window(
            OffsetDateTime startedAt,
            OffsetDateTime controlledEndedAt,
            OffsetDateTime naturalStartedAt,
            OffsetDateTime completedAt) {
    }

    public record Counts(
            Long effectiveExits,
            Long hits,
            Long misses,
            Long structuralMisses,
            Long returns,
            Long reviewedNaturalAlerts,
            Long naturalAlerts,
            Double naturalReviewCoverage) {
    }
}
