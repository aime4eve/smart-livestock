package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.domain.service.FenceValidationMetricsCalculator;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Full validation report for one session (spec §5.2 #14): session summary, readiness
 * snapshot, the eight metrics with thresholds, the tri-state conclusion, the unmet
 * threshold list and the event detail in reverse chronological order.
 */
public record FenceValidationReportDto(
        FenceValidationSessionDto session,
        List<Participant> participants,
        boolean forced,
        boolean aborted,
        String conclusion,
        List<FenceValidationMetricsCalculator.MetricItem> metrics,
        List<FenceValidationMetricsCalculator.FailedItem> failed,
        List<String> insufficientReasons,
        Integer datagenExcluded,
        FenceValidationConclusionSnapshot.Window window,
        List<EventDetail> events,
        boolean fromSnapshot) {

    public record Participant(Long livestockId, String livestockCode) {
    }

    public record EventDetail(
            Long id,
            OffsetDateTime occurredAt,
            int round,
            Long livestockId,
            String kind,
            String outcome,
            Long matchedAlertId,
            String matchedAlertType,
            Integer latencySeconds,
            String l3Verdict,
            String reviewVerdict,
            String note) {
    }
}
