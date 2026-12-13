package com.smartlivestock.integration;

import com.smartlivestock.ranch.domain.repository.FenceLivestockAssociationRepository;
import com.smartlivestock.ranch.infrastructure.persistence.JpaFenceLivestockAssociationRepositoryImpl;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Issue #53: real-PostgreSQL guards for the fence-livestock initialization
 * associations — fixture values mirror the migration CHECK constraints
 * (chk_fla_source allows FENCE_CREATE_INIT only) and the unique
 * (fence_id, livestock_id) rule.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
// @DataJpaTest only registers Spring Data interfaces; the hand-written
// @Repository implementation must be imported explicitly.
@Import(JpaFenceLivestockAssociationRepositoryImpl.class)
class FenceLivestockAssociationRepositoryIntegrationTest {

    @Autowired
    private FenceLivestockAssociationRepository repository;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void replaceForFenceWritesOnlyInsideAnimalsAndIsIdempotent() {
        Long farmId = seedFarmId();
        Long fenceId = seedFence(farmId);
        Long cowA = seedLivestock(farmId);
        Long cowB = seedLivestock(farmId);
        Long cowC = seedLivestock(farmId);

        repository.replaceForFence(farmId, fenceId, List.of(cowA, cowB), "FENCE_CREATE_INIT");
        repository.replaceForFence(farmId, fenceId, List.of(cowB, cowC), "FENCE_CREATE_INIT");
        entityManager.flush();
        entityManager.clear();

        // First write is replaced wholesale: 10L dropped, 12L added, 11L kept.
        assertThat(repository.findFenceIdsByLivestockSince(cowB, Instant.EPOCH))
                .containsExactly(fenceId);
        assertThat(repository.findFenceIdsByLivestockSince(cowA, Instant.EPOCH)).isEmpty();
        assertThat(repository.findFenceIdsByLivestockSince(cowC, Instant.EPOCH))
                .containsExactly(fenceId);
    }

    @Test
    void unknownSourceViolatesMigrationCheckConstraint() {
        Long farmId = seedFarmId();
        Long fenceId = seedFence(farmId);
        Long cow = seedLivestock(farmId);

        assertThatThrownBy(() -> {
            repository.replaceForFence(farmId, fenceId, List.of(cow), "FENCE_ASSOCIATE");
            entityManager.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deleteByFenceIdRemovesAllRowsOfTheFence() {
        Long farmId = seedFarmId();
        Long fenceId = seedFence(farmId);
        Long cowA = seedLivestock(farmId);
        Long cowB = seedLivestock(farmId);
        repository.replaceForFence(farmId, fenceId, List.of(cowA, cowB), "FENCE_CREATE_INIT");
        entityManager.flush();

        assertThat(repository.deleteByFenceId(fenceId)).isEqualTo(2);
        assertThat(repository.findFenceIdsByLivestockSince(cowA, Instant.EPOCH)).isEmpty();
    }

    @Test
    void findSinceRespectsTheWindow() {
        Long farmId = seedFarmId();
        Long fenceId = seedFence(farmId);
        Long cow = seedLivestock(farmId);
        entityManager.createNativeQuery("""
                INSERT INTO fence_livestock_associations
                    (farm_id, fence_id, livestock_id, source, created_at)
                VALUES (?1, ?2, ?3, 'FENCE_CREATE_INIT', now() - interval '8 days')
                """)
                .setParameter(1, farmId)
                .setParameter(2, fenceId)
                .setParameter(3, cow)
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        // Older than the engine's 7-day association window: not returned.
        assertThat(repository.findFenceIdsByLivestockSince(cow, Instant.now()
                .minus(java.time.Duration.ofDays(7)))).isEmpty();
        assertThat(repository.findFenceIdsByLivestockSince(cow, Instant.EPOCH))
                .containsExactly(fenceId);
    }

    private Long seedFarmId() {
        return ((Number) entityManager.createNativeQuery(
                "SELECT id FROM farms ORDER BY id LIMIT 1").getSingleResult()).longValue();
    }

    private Long seedFence(Long farmId) {
        Long siteId = seedSite(farmId);
        return ((Number) entityManager.createNativeQuery("""
                INSERT INTO fences (farm_id, site_id, name, vertices, status)
                VALUES (?1, ?3, ?2,
                        '[{"latitude":"28.24","longitude":"112.84"}]'::jsonb, 'ACTIVE')
                RETURNING id
                """)
                .setParameter(1, farmId)
                .setParameter(2, "FlaTest-" + System.nanoTime())
                .setParameter(3, siteId)
                .getSingleResult()).longValue();
    }

    private Long seedSite(Long farmId) {
        return ((Number) entityManager.createNativeQuery("""
                INSERT INTO sites (farm_id, name, status)
                VALUES (?1, ?2, 'ACTIVE')
                RETURNING id
                """)
                .setParameter(1, farmId)
                .setParameter(2, "FlaSite-" + System.nanoTime())
                .getSingleResult()).longValue();
    }

    private Long seedLivestock(Long farmId) {
        return ((Number) entityManager.createNativeQuery("""
                INSERT INTO livestock (farm_id, livestock_code)
                VALUES (?1, ?2)
                RETURNING id
                """)
                .setParameter(1, farmId)
                .setParameter(2, "FLA-" + System.nanoTime())
                .getSingleResult()).longValue();
    }
}
