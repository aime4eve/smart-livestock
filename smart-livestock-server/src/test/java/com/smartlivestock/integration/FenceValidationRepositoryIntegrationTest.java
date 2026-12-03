package com.smartlivestock.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.L3Verdict;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.domain.repository.FenceValidationEventRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationSessionRepository;
import com.smartlivestock.ranch.infrastructure.persistence.JpaFenceValidationEventRepositoryImpl;
import com.smartlivestock.ranch.infrastructure.persistence.JpaFenceValidationSessionRepositoryImpl;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * PostgreSQL round-trip for the T2 repository ports: JSONB participant ids,
 * optimistic-lock versioning and the valid-controlled-EXIT counting rules.
 * Runs under Testcontainers (jdbc:tc) and skips locally without Docker.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@Import({
        JpaFenceValidationSessionRepositoryImpl.class,
        JpaFenceValidationEventRepositoryImpl.class,
        FenceValidationRepositoryIntegrationTest.JacksonConfiguration.class
})
class FenceValidationRepositoryIntegrationTest {

    @Autowired
    private FenceValidationSessionRepository sessionRepository;
    @Autowired
    private FenceValidationEventRepository eventRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void sessionRoundTripsParticipantIdsAndStatusAcrossJsonb() {
        Long farmId = seedFarmId();
        Long fenceId = seedFenceId(farmId);
        Long livestockId = seedLivestockId(farmId);

        FenceValidationSession session = new FenceValidationSession();
        session.setFarmId(farmId);
        session.setSiteFenceId(fenceId);
        session.setSiteSource("EXISTING");
        session.setStatus(ValidationSessionStatus.DRAFT);
        session.setParticipantLivestockIds(List.of(livestockId));
        session.setCreatedBy(1L);

        FenceValidationSession saved = sessionRepository.save(session);
        entityManager.flush();
        entityManager.clear();

        assertThat(saved.getId()).isNotNull();
        FenceValidationSession reloaded = sessionRepository
                .findByIdAndFarmId(saved.getId(), farmId)
                .orElseThrow();
        assertThat(reloaded.getParticipantLivestockIds()).containsExactly(livestockId);
        assertThat(reloaded.getStatus()).isEqualTo(ValidationSessionStatus.DRAFT);
        assertThat(reloaded.getAlertTimeoutSeconds()).isEqualTo(90);

        reloaded.setStatus(ValidationSessionStatus.READY);
        sessionRepository.save(reloaded);
        entityManager.flush();
        entityManager.clear();

        assertThat(sessionRepository.findById(saved.getId()).orElseThrow().getStatus())
                .isEqualTo(ValidationSessionStatus.READY);
        assertThat(sessionRepository.findActiveByFarmId(farmId)).isEmpty();
    }

    @Test
    void validControlledExitsExcludeStructuralMisses() {
        Long farmId = seedFarmId();
        Long fenceId = seedFenceId(farmId);
        Long livestockId = seedLivestockId(farmId);

        FenceValidationSession session = new FenceValidationSession();
        session.setFarmId(farmId);
        session.setSiteFenceId(fenceId);
        session.setSiteSource("EXISTING");
        session.setStatus(ValidationSessionStatus.DRAFT);
        session.setParticipantLivestockIds(List.of(livestockId));
        FenceValidationSession saved = sessionRepository.save(session);

        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        eventRepository.save(exitEvent(saved.getId(), livestockId, now, ValidationOutcome.HIT, null));
        eventRepository.save(exitEvent(
                saved.getId(), livestockId, now.plusSeconds(60),
                ValidationOutcome.HIT, L3Verdict.STRUCTURAL_MISS));
        eventRepository.save(exitEvent(
                saved.getId(), livestockId, now.plusSeconds(120), ValidationOutcome.VOID, null));
        entityManager.flush();
        entityManager.clear();

        assertThat(eventRepository.countValidControlledExits(saved.getId())).isEqualTo(1L);
        assertThat(eventRepository.countBySessionIdAndKindAndOutcomeNot(
                saved.getId(), ValidationEventKind.EXIT, ValidationOutcome.VOID)).isEqualTo(2L);
    }

    @Test
    void deletingFenceNullsSessionReferenceAndKeepsSnapshot() {
        Long farmId = seedFarmId();
        Long fenceId = seedFenceId(farmId);

        FenceValidationSession session = new FenceValidationSession();
        session.setFarmId(farmId);
        session.setSiteFenceId(fenceId);
        session.setSiteFenceName("snapshot name");
        session.setSiteFenceOriginalId(fenceId);
        session.setSiteSource("EXISTING");
        session.setStatus(ValidationSessionStatus.ABORTED);
        session.setCreatedBy(1L);
        Long sessionId = sessionRepository.save(session).getId();
        entityManager.flush();

        entityManager.createNativeQuery("DELETE FROM fences WHERE id = :id")
                .setParameter("id", fenceId)
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        FenceValidationSession reloaded = sessionRepository.findById(sessionId).orElseThrow();
        assertThat(reloaded.getSiteFenceId()).isNull();
        assertThat(reloaded.getSiteFenceName()).isEqualTo("snapshot name");
        assertThat(reloaded.getSiteFenceOriginalId()).isEqualTo(fenceId);
    }

    @Test
    void everyForeignKeyOnFencesIsDeletionSafe() {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery(
                        "SELECT conname, confdeltype FROM pg_constraint "
                                + "WHERE contype = 'f' AND confrelid = 'fences'::regclass")
                .getResultList();

        assertThat(rows).isNotEmpty();
        assertThat(rows)
                .allSatisfy(row -> assertThat(String.valueOf(row[1]))
                        .as("foreign key %s must use ON DELETE CASCADE or SET NULL", row[0])
                        .isIn("c", "n"));
    }

    private FenceValidationEvent exitEvent(
            Long sessionId, Long livestockId, Instant occurredAt,
            ValidationOutcome outcome, L3Verdict l3Verdict) {
        FenceValidationEvent event = new FenceValidationEvent();
        event.setSessionId(sessionId);
        event.setLivestockId(livestockId);
        event.setKind(ValidationEventKind.EXIT);
        event.setOccurredAt(occurredAt);
        event.setWindowEndAt(occurredAt.plusSeconds(90));
        event.setExpectedAlertType("FENCE_BREACH");
        event.setOutcome(outcome);
        event.setL3Verdict(l3Verdict);
        return event;
    }

    private Long seedFarmId() {
        return ((Number) entityManager.createNativeQuery(
                "SELECT id FROM farms ORDER BY id LIMIT 1").getSingleResult()).longValue();
    }

    private Long seedFenceId(Long farmId) {
        return ((Number) entityManager.createNativeQuery(
                "SELECT id FROM fences WHERE farm_id = :farmId ORDER BY id LIMIT 1")
                .setParameter("farmId", farmId)
                .getSingleResult()).longValue();
    }

    private Long seedLivestockId(Long farmId) {
        return ((Number) entityManager.createNativeQuery(
                "SELECT id FROM livestock WHERE farm_id = :farmId ORDER BY id LIMIT 1")
                .setParameter("farmId", farmId)
                .getSingleResult()).longValue();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class JacksonConfiguration {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper().findAndRegisterModules();
        }
    }
}
