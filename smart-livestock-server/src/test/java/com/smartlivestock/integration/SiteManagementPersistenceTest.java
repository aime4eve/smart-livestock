package com.smartlivestock.integration;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Site;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
import com.smartlivestock.ranch.infrastructure.persistence.JpaFenceRepositoryImpl;
import com.smartlivestock.ranch.infrastructure.persistence.JpaSiteRepositoryImpl;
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

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Real-PostgreSQL guards for the two P4 uniqueness rules: active site names
 * per farm and one active boundary per site.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@Import({JpaSiteRepositoryImpl.class, JpaFenceRepositoryImpl.class})
class SiteManagementPersistenceTest {

    @Autowired
    private SiteRepository siteRepository;

    @Autowired
    private FenceRepository fenceRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void duplicateActiveSiteNameInOneFarmIsRejected() {
        Long farmId = seedFarmId();
        String name = "Paddock-" + System.nanoTime();

        siteRepository.save(new Site(farmId, name));
        entityManager.flush();

        assertThatThrownBy(() -> {
            siteRepository.save(new Site(farmId, name));
            entityManager.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void duplicateActiveBoundaryInOneSiteIsRejected() {
        Long farmId = seedFarmId();
        Site site = siteRepository.save(new Site(farmId, "Site-" + System.nanoTime()));
        entityManager.flush();

        assertThatThrownBy(() -> {
            fenceRepository.save(boundary(farmId, site.getId(), "B1"));
            fenceRepository.save(boundary(farmId, site.getId(), "B2"));
            entityManager.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    private Fence boundary(Long farmId, Long siteId, String name) {
        Fence fence = new Fence(farmId, name, List.of(
                new GpsCoordinate(new BigDecimal("28.0"), new BigDecimal("112.0")),
                new GpsCoordinate(new BigDecimal("28.0"), new BigDecimal("112.2")),
                new GpsCoordinate(new BigDecimal("28.2"), new BigDecimal("112.2")),
                new GpsCoordinate(new BigDecimal("28.2"), new BigDecimal("112.0"))), "#000000");
        fence.setSiteId(siteId);
        fence.setFenceType("boundary");
        return fence;
    }

    private Long seedFarmId() {
        return ((Number) entityManager.createNativeQuery(
                "SELECT id FROM farms ORDER BY id LIMIT 1").getSingleResult()).longValue();
    }
}
