package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.domain.model.FenceValidationEvent;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** API view of a controlled event (spec §5.1: instants as ISO-8601 UTC). */
public record FenceValidationEventDto(
        Long id,
        Long sessionId,
        Long livestockId,
        String kind,
        String outcome,
        OffsetDateTime occurredAt,
        OffsetDateTime windowEndAt,
        String expectedAlertType,
        Long matchedAlertId,
        Integer latencySeconds,
        String l3Verdict,
        String l3Note,
        String voidReason,
        OffsetDateTime createdAt
) {

    public static FenceValidationEventDto of(FenceValidationEvent event) {
        return new FenceValidationEventDto(
                event.getId(),
                event.getSessionId(),
                event.getLivestockId(),
                event.getKind() != null ? event.getKind().name() : null,
                event.getOutcome() != null ? event.getOutcome().name() : null,
                toOffset(event.getOccurredAt()),
                toOffset(event.getWindowEndAt()),
                event.getExpectedAlertType(),
                event.getMatchedAlertId(),
                event.getLatencySeconds(),
                event.getL3Verdict() != null ? event.getL3Verdict().name() : null,
                event.getL3Note(),
                event.getVoidReason(),
                toOffset(event.getCreatedAt()));
    }

    private static OffsetDateTime toOffset(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
