package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.domain.model.ValidationEventKind;

import java.time.OffsetDateTime;

/**
 * Body for registering a controlled ground-truth event (spec §5.3).
 *
 * <p>{@code occurredAt} is the human-observed instant and may be omitted to
 * mean "now". The {@code note} field only exists in the spec's example; the
 * frozen migration has no column for it, so it is accepted for wire
 * compatibility and deliberately not persisted.</p>
 */
public record RegisterFenceValidationEventRequest(
        ValidationEventKind kind,
        Long livestockId,
        OffsetDateTime occurredAt,
        String note
) {
}
