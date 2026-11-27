package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.infrastructure.persistence.entity.FenceValidationEventJpaEntity;

/** Maps {@link FenceValidationEvent} to/from its JPA mirror (no JSONB columns). */
public final class FenceValidationEventMapper {

    private FenceValidationEventMapper() {
    }

    public static FenceValidationEventJpaEntity toJpaEntity(FenceValidationEvent event) {
        FenceValidationEventJpaEntity jpa = new FenceValidationEventJpaEntity();
        jpa.setId(event.getId());
        applyFields(jpa, event);
        return jpa;
    }

    public static void updateEntity(
            FenceValidationEventJpaEntity jpa, FenceValidationEvent event) {
        applyFields(jpa, event);
    }

    private static void applyFields(
            FenceValidationEventJpaEntity jpa, FenceValidationEvent event) {
        jpa.setSessionId(event.getSessionId());
        jpa.setLivestockId(event.getLivestockId());
        jpa.setKind(event.getKind());
        jpa.setOccurredAt(event.getOccurredAt());
        jpa.setWindowEndAt(event.getWindowEndAt());
        jpa.setExpectedAlertType(event.getExpectedAlertType());
        jpa.setExpectedFenceId(event.getExpectedFenceId());
        jpa.setOutcome(event.getOutcome());
        jpa.setVoidReason(event.getVoidReason());
        jpa.setMatchedAlertId(event.getMatchedAlertId());
        jpa.setMatchedAt(event.getMatchedAt());
        jpa.setLatencySeconds(event.getLatencySeconds());
        jpa.setL3Verdict(event.getL3Verdict());
        jpa.setL3Note(event.getL3Note());
        jpa.setCreatedBy(event.getCreatedBy());
    }

    public static FenceValidationEvent toDomain(FenceValidationEventJpaEntity jpa) {
        FenceValidationEvent event = new FenceValidationEvent();
        event.setId(jpa.getId());
        event.setSessionId(jpa.getSessionId());
        event.setLivestockId(jpa.getLivestockId());
        event.setKind(jpa.getKind());
        event.setOccurredAt(jpa.getOccurredAt());
        event.setWindowEndAt(jpa.getWindowEndAt());
        event.setExpectedAlertType(jpa.getExpectedAlertType());
        event.setExpectedFenceId(jpa.getExpectedFenceId());
        event.setOutcome(jpa.getOutcome());
        event.setVoidReason(jpa.getVoidReason());
        event.setMatchedAlertId(jpa.getMatchedAlertId());
        event.setMatchedAt(jpa.getMatchedAt());
        event.setLatencySeconds(jpa.getLatencySeconds());
        event.setL3Verdict(jpa.getL3Verdict());
        event.setL3Note(jpa.getL3Note());
        event.setCreatedBy(jpa.getCreatedBy());
        event.setCreatedAt(jpa.getCreatedAt());
        return event;
    }
}
