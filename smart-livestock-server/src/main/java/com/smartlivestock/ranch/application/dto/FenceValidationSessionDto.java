package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.domain.model.FenceValidationSession;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

/** Fence-validation session view (spec §5.2 endpoints 1-5). */
public record FenceValidationSessionDto(
        Long id,
        Long farmId,
        Long siteFenceId,
        String siteFenceName,
        String siteSource,
        String status,
        Params params,
        List<Long> participantLivestockIds,
        ReadinessCheckDto readiness,
        long controlledRounds,
        long validControlledExits,
        OffsetDateTime startedAt,
        OffsetDateTime controlledEndedAt,
        OffsetDateTime naturalStartedAt,
        OffsetDateTime completedAt,
        String abortReason,
        String conclusion,
        Summary summary,
        Long createdBy,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    /** Tunable validation parameters persisted on the session row. */
    public record Params(
            Integer alertTimeoutSeconds,
            BigDecimal minDetectRate,
            BigDecimal maxFalseAlarmRate,
            BigDecimal maxFalseAlarmsPerDay,
            Integer minControlledEvents,
            Integer observationHours,
            Integer maxLatencySeconds
    ) {
    }

    /**
     * Headline metrics lifted from the frozen conclusion snapshot. The history
     * list needs three numbers per completed session; reading them from the
     * snapshot avoids one report request per row (N+1).
     */
    public record Summary(
            String conclusion,
            Double detectRate,
            Double p95LatencySeconds,
            Double falseAlarmRate
    ) {
    }

    public static FenceValidationSessionDto of(
            FenceValidationSession session,
            String siteFenceName,
            ReadinessCheckDto readiness,
            long controlledRounds,
            long validControlledExits) {
        return of(session, siteFenceName, readiness, controlledRounds, validControlledExits, null);
    }

    public static FenceValidationSessionDto of(
            FenceValidationSession session,
            String siteFenceName,
            ReadinessCheckDto readiness,
            long controlledRounds,
            long validControlledExits,
            Summary summary) {
        return new FenceValidationSessionDto(
                session.getId(),
                session.getFarmId(),
                session.getSiteFenceId(),
                siteFenceName,
                session.getSiteSource(),
                session.getStatus() != null ? session.getStatus().name() : null,
                new Params(
                        session.getAlertTimeoutSeconds(),
                        session.getMinDetectRate(),
                        session.getMaxFalseAlarmRate(),
                        session.getMaxFalseAlarmsPerDay(),
                        session.getMinControlledEvents(),
                        session.getObservationHours(),
                        session.getMaxLatencySeconds()),
                session.getParticipantLivestockIds() == null
                        ? List.of() : List.copyOf(session.getParticipantLivestockIds()),
                readiness,
                controlledRounds,
                validControlledExits,
                toOffset(session.getStartedAt()),
                toOffset(session.getControlledEndedAt()),
                toOffset(session.getNaturalStartedAt()),
                toOffset(session.getCompletedAt()),
                session.getAbortReason(),
                session.getConclusion(),
                summary,
                session.getCreatedBy(),
                toOffset(session.getCreatedAt()),
                toOffset(session.getUpdatedAt()));
    }

    private static OffsetDateTime toOffset(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
