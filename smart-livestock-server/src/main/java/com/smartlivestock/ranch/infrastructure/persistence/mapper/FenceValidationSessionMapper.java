package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.infrastructure.persistence.entity.FenceValidationSessionJpaEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Maps {@link FenceValidationSession} to/from its JPA mirror.
 *
 * <p>The entity stores {@code participant_livestock_ids} as JSONB text while
 * the domain model keeps a typed {@code List<Long>}. The Spring-managed
 * {@link ObjectMapper} is passed in by the repository implementation so this
 * mapper shares the application's Jackson configuration (in particular the
 * registered Java time modules) instead of constructing its own.</p>
 */
public final class FenceValidationSessionMapper {

    private FenceValidationSessionMapper() {
    }

    public static FenceValidationSessionJpaEntity toJpaEntity(
            FenceValidationSession session, ObjectMapper objectMapper) {
        FenceValidationSessionJpaEntity jpa = new FenceValidationSessionJpaEntity();
        jpa.setId(session.getId());
        applyFields(jpa, session, objectMapper);
        return jpa;
    }

    /** Full overwrite of the mutable columns (the domain model is authoritative). */
    public static void updateEntity(
            FenceValidationSessionJpaEntity jpa,
            FenceValidationSession session,
            ObjectMapper objectMapper) {
        applyFields(jpa, session, objectMapper);
    }

    private static void applyFields(
            FenceValidationSessionJpaEntity jpa,
            FenceValidationSession session,
            ObjectMapper objectMapper) {
        jpa.setFarmId(session.getFarmId());
        jpa.setSiteFenceId(session.getSiteFenceId());
        jpa.setSiteFenceName(session.getSiteFenceName());
        jpa.setSiteFenceOriginalId(session.getSiteFenceOriginalId());
        jpa.setSiteSource(session.getSiteSource());
        jpa.setStatus(session.getStatus());
        jpa.setAlertTimeoutSeconds(session.getAlertTimeoutSeconds());
        jpa.setMinDetectRate(session.getMinDetectRate());
        jpa.setMaxFalseAlarmRate(session.getMaxFalseAlarmRate());
        jpa.setMaxFalseAlarmsPerDay(session.getMaxFalseAlarmsPerDay());
        jpa.setMinControlledEvents(session.getMinControlledEvents());
        jpa.setObservationHours(session.getObservationHours());
        jpa.setMaxLatencySeconds(session.getMaxLatencySeconds());
        jpa.setParticipantLivestockIds(
                writeParticipantIds(session.getParticipantLivestockIds(), objectMapper));
        jpa.setReadinessSnapshot(session.getReadinessSnapshot());
        jpa.setStartedAt(session.getStartedAt());
        jpa.setControlledEndedAt(session.getControlledEndedAt());
        jpa.setNaturalStartedAt(session.getNaturalStartedAt());
        jpa.setCompletedAt(session.getCompletedAt());
        jpa.setAbortReason(session.getAbortReason());
        jpa.setConclusion(session.getConclusion());
        jpa.setConclusionSnapshot(session.getConclusionSnapshot());
        jpa.setCreatedBy(session.getCreatedBy());
        // created_at / updated_at are owned by the entity lifecycle callbacks.
        if (session.getVersion() != null) {
            jpa.setVersion(session.getVersion());
        }
    }

    public static FenceValidationSession toDomain(
            FenceValidationSessionJpaEntity jpa, ObjectMapper objectMapper) {
        FenceValidationSession session = new FenceValidationSession();
        session.setId(jpa.getId());
        session.setFarmId(jpa.getFarmId());
        session.setSiteFenceId(jpa.getSiteFenceId());
        session.setSiteFenceName(jpa.getSiteFenceName());
        session.setSiteFenceOriginalId(jpa.getSiteFenceOriginalId());
        session.setSiteSource(jpa.getSiteSource());
        session.setStatus(jpa.getStatus());
        session.setAlertTimeoutSeconds(jpa.getAlertTimeoutSeconds());
        session.setMinDetectRate(jpa.getMinDetectRate());
        session.setMaxFalseAlarmRate(jpa.getMaxFalseAlarmRate());
        session.setMaxFalseAlarmsPerDay(jpa.getMaxFalseAlarmsPerDay());
        session.setMinControlledEvents(jpa.getMinControlledEvents());
        session.setObservationHours(jpa.getObservationHours());
        session.setMaxLatencySeconds(jpa.getMaxLatencySeconds());
        session.setParticipantLivestockIds(
                readParticipantIds(jpa.getParticipantLivestockIds(), objectMapper));
        session.setReadinessSnapshot(jpa.getReadinessSnapshot());
        session.setStartedAt(jpa.getStartedAt());
        session.setControlledEndedAt(jpa.getControlledEndedAt());
        session.setNaturalStartedAt(jpa.getNaturalStartedAt());
        session.setCompletedAt(jpa.getCompletedAt());
        session.setAbortReason(jpa.getAbortReason());
        session.setConclusion(jpa.getConclusion());
        session.setConclusionSnapshot(jpa.getConclusionSnapshot());
        session.setCreatedBy(jpa.getCreatedBy());
        session.setCreatedAt(jpa.getCreatedAt());
        session.setUpdatedAt(jpa.getUpdatedAt());
        session.setVersion(jpa.getVersion());
        return session;
    }

    private static String writeParticipantIds(
            List<Long> participantIds, ObjectMapper objectMapper) {
        List<Long> ids = participantIds == null ? List.of() : participantIds;
        try {
            return objectMapper.writeValueAsString(ids);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize participantLivestockIds", e);
        }
    }

    private static List<Long> readParticipantIds(
            String json, ObjectMapper objectMapper) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Long>>() {});
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to deserialize participantLivestockIds", e);
        }
    }
}
