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
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Timestamp;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exit-alert grading §3.2: the EXIT_HELD upsert against a real PostgreSQL —
 * the widened chk_fla_source CHECK must accept the new source, a stale
 * FENCE_CREATE_INIT row must be refreshed in place (unique key), and the
 * created_at refresh is what restarts the engine's 7-day association window.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@Import(JpaFenceLivestockAssociationRepositoryImpl.class)
class FenceLivestockAssociationRepositoryTest {

    @Autowired
    private FenceLivestockAssociationRepository repository;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void upsertInsertsThenRefreshesInThe7DayWindow() {
        Long farmId = seedFarmId();
        Long fenceId = insertFence(farmId);
        Long livestockId = insertLivestock(farmId);

        repository.upsertExitHeld(farmId, fenceId, livestockId);
        entityManager.flush();
        entityManager.clear();
        Object[] first = row(fenceId, livestockId);
        assertThat(first).isNotNull();
        assertThat(first[0]).isEqualTo("EXIT_HELD");

        // A later held attempt refreshes created_at instead of inserting.
        java.time.Instant firstAt = (java.time.Instant) first[1];
        repository.upsertExitHeld(farmId, fenceId, livestockId);
        entityManager.flush();
        entityManager.clear();
        Object[] second = row(fenceId, livestockId);
        assertThat(second[0]).isEqualTo("EXIT_HELD");
        assertThat((java.time.Instant) second[1]).isAfterOrEqualTo(firstAt);
        assertThat(countRows(fenceId, livestockId)).isEqualTo(1);
    }

    @Test
    void upsertRefreshesAStaleFenceCreateInitRow() {
        Long farmId = seedFarmId();
        Long fenceId = insertFence(farmId);
        Long livestockId = insertLivestock(farmId);
        // A fence-creation row older than the 7-day association window.
        entityManager.createNativeQuery("""
                        INSERT INTO fence_livestock_associations
                            (farm_id, fence_id, livestock_id, source, created_at)
                        VALUES (:farm, :fence, :livestock, 'FENCE_CREATE_INIT', :stale)
                        """)
                .setParameter("farm", farmId)
                .setParameter("fence", fenceId)
                .setParameter("livestock", livestockId)
                .setParameter("stale", Timestamp.from(Instant.now().minusSeconds(10 * 24 * 3600)))
                .executeUpdate();

        repository.upsertExitHeld(farmId, fenceId, livestockId);
        entityManager.flush();
        entityManager.clear();

        Object[] row = row(fenceId, livestockId);
        assertThat(row[0]).isEqualTo("EXIT_HELD");
        assertThat((java.time.Instant) row[1])
                .isAfter(Instant.now().minusSeconds(60));
        assertThat(countRows(fenceId, livestockId)).isEqualTo(1);
    }

    private Object[] row(Long fenceId, Long livestockId) {
        return (Object[]) entityManager.createNativeQuery("""
                        SELECT source, created_at FROM fence_livestock_associations
                        WHERE fence_id = :fence AND livestock_id = :livestock
                        """)
                .setParameter("fence", fenceId)
                .setParameter("livestock", livestockId)
                .getSingleResult();
    }

    private int countRows(Long fenceId, Long livestockId) {
        return ((Number) entityManager.createNativeQuery("""
                        SELECT count(*) FROM fence_livestock_associations
                        WHERE fence_id = :fence AND livestock_id = :livestock
                        """)
                .setParameter("fence", fenceId)
                .setParameter("livestock", livestockId)
                .getSingleResult()).intValue();
    }

    private Long seedFarmId() {
        return ((Number) entityManager.createNativeQuery(
                "SELECT id FROM farms ORDER BY id LIMIT 1").getSingleResult()).longValue();
    }

    private Long insertFence(Long farmId) {
        Long siteId = ((Number) entityManager.createNativeQuery("""
                        INSERT INTO sites (farm_id, name, status)
                        VALUES (:farm, 'IT-FLA-SITE', 'ACTIVE') RETURNING id
                        """)
                .setParameter("farm", farmId)
                .getSingleResult()).longValue();
        return ((Number) entityManager.createNativeQuery("""
                        INSERT INTO fences (farm_id, site_id, name, vertices, color, status,
                                            fence_type, buffer_distance, alert_on_exit)
                        VALUES (:farm, :site, 'IT-fla', '[]'::jsonb, '#000000', 'ACTIVE',
                                'sub', 50, true)
                        RETURNING id
                        """)
                .setParameter("farm", farmId)
                .setParameter("site", siteId)
                .getSingleResult()).longValue();
    }

    private Long insertLivestock(Long farmId) {
        return ((Number) entityManager.createNativeQuery("""
                        INSERT INTO livestock (farm_id, livestock_code, health_status)
                        VALUES (:farm, 'IT-FLA-' || now()::text, 'HEALTHY')
                        RETURNING id
                        """)
                .setParameter("farm", farmId)
                .getSingleResult()).longValue();
    }
}
