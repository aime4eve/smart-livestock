package com.smartlivestock.integration;

import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.infrastructure.persistence.JpaLivestockRepositoryImpl;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * P4 rules that only a real PostgreSQL can prove: soft-deleted livestock must
 * not be assignable, and clearing site_id must cover soft-deleted rows so a
 * physical site delete cannot trip fk_livestock_site_farm.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@Import(JpaLivestockRepositoryImpl.class)
class LivestockRepositoryTest {

    @Autowired
    private LivestockRepository livestockRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    /**
     * The GPS consumer relies on this lock to serialize fixes of one animal:
     * a second transaction must not read the same previous position while the
     * first is still deciding where the credible position moves.
     */
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void findByIdForUpdateBlocksUntilTheOtherTransactionCommits() throws Exception {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        Long farmId = tx.execute(status -> seedFarmId());
        Long livestockId = tx.execute(status ->
                insertLivestock(farmId, "LOCK-" + System.nanoTime(), null, null));

        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<Throwable> holderFailure = new AtomicReference<>();

        Thread holder = new Thread(() -> {
            try {
                tx.executeWithoutResult(status -> {
                    livestockRepository.findByIdForUpdate(livestockId).orElseThrow();
                    locked.countDown();
                    await(release);
                });
            } catch (Throwable t) {
                holderFailure.set(t);
            }
        }, "gps-fix-holder");
        holder.start();

        try {
            assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();
            long startedAt = System.nanoTime();
            Optional<Livestock> lockedRow = tx.execute(status ->
                    livestockRepository.findByIdForUpdate(livestockId));
            long waitedMs = (System.nanoTime() - startedAt) / 1_000_000;

            assertThat(lockedRow).isPresent();
            assertThat(waitedMs)
                    .as("second transaction must wait for the first row lock")
                    .isGreaterThanOrEqualTo(300);
        } finally {
            release.countDown();
            holder.join(5_000);
        }
        assertThat(holderFailure.get()).isNull();
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Test
    void findAllByIdInExcludesSoftDeletedRows() {
        Long farmId = seedFarmId();
        Long activeId = insertLivestock(farmId, "ACTIVE-" + System.nanoTime(), null, null);
        Long deletedId = insertLivestock(farmId, "DELETED-" + System.nanoTime(),
                Instant.now(), null);
        entityManager.flush();
        entityManager.clear();

        List<Livestock> found = livestockRepository.findAllByIdIn(List.of(activeId, deletedId));

        assertThat(found).extracting(Livestock::getId).containsExactly(activeId);
    }

    @Test
    void clearSiteIdCoversSoftDeletedRowsSoSiteDeleteSucceeds() {
        Long farmId = seedFarmId();
        Long siteId = insertSite(farmId, "S-" + System.nanoTime());
        Long activeId = insertLivestock(farmId, "A-" + System.nanoTime(), null, siteId);
        Long deletedId = insertLivestock(farmId, "D-" + System.nanoTime(), Instant.now(), siteId);
        entityManager.flush();
        entityManager.clear();

        livestockRepository.clearSiteId(siteId);
        entityManager.flush();
        entityManager.clear();

        assertThat(siteIdOf(activeId)).isNull();
        assertThat(siteIdOf(deletedId)).isNull();
        assertThatCode(() -> entityManager.createNativeQuery("DELETE FROM sites WHERE id = :id")
                .setParameter("id", siteId)
                .executeUpdate()).doesNotThrowAnyException();
    }

    private Long seedFarmId() {
        return ((Number) entityManager.createNativeQuery(
                "SELECT id FROM farms ORDER BY id LIMIT 1").getSingleResult()).longValue();
    }

    private Long insertSite(Long farmId, String name) {
        return ((Number) entityManager.createNativeQuery(
                "INSERT INTO sites (farm_id, name, status) VALUES (:farm, :name, 'ACTIVE') RETURNING id")
                .setParameter("farm", farmId)
                .setParameter("name", name)
                .getSingleResult()).longValue();
    }

    private Long insertLivestock(Long farmId, String code, Instant deletedAt, Long siteId) {
        return ((Number) entityManager.createNativeQuery(
                "INSERT INTO livestock (farm_id, livestock_code, health_status, deleted_at, site_id) "
                        + "VALUES (:farm, :code, 'HEALTHY', :deleted, :site) RETURNING id")
                .setParameter("farm", farmId)
                .setParameter("code", code)
                .setParameter("deleted", deletedAt == null ? null : Timestamp.from(deletedAt))
                .setParameter("site", siteId)
                .getSingleResult()).longValue();
    }

    private Long siteIdOf(Long livestockId) {
        Object value = entityManager.createNativeQuery(
                "SELECT site_id FROM livestock WHERE id = :id")
                .setParameter("id", livestockId)
                .getSingleResult();
        return value == null ? null : ((Number) value).longValue();
    }
}
