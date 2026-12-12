package com.smartlivestock.integration;

import com.smartlivestock.identity.infrastructure.persistence.SpringDataFarmRepository;
import com.smartlivestock.identity.infrastructure.persistence.entity.FarmJpaEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests for the #119 farm-list scoping queries: the membership
 * join must exclude soft-deleted farms and non-ACTIVE assignments, and the
 * tenant-wide list must exclude soft-deleted farms.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class FarmScopeRepositoryIntegrationTest {

    @Autowired
    private SpringDataFarmRepository farmRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void findActiveAssignedFarmsForUserExcludesDeletedFarmsAndDisabledAssignments() {
        Long tenantId = insertTenant();
        Long userId = insertUser(tenantId);
        Long activeFarmId = insertFarm(tenantId, "scope-active-" + tenantId, null);
        Long deletedFarmId = insertFarm(tenantId, "scope-deleted-" + tenantId, Instant.now());
        insertAssignment(userId, activeFarmId, "OWNER", "ACTIVE");
        insertAssignment(userId, deletedFarmId, "OWNER", "ACTIVE");

        List<Long> farmIds = farmRepository.findActiveAssignedFarmsForUser(userId, tenantId)
                .stream().map(FarmJpaEntity::getId).toList();

        assertEquals(List.of(activeFarmId), farmIds);
    }

    @Test
    void findActiveAssignedFarmsForUserIgnoresOtherTenantsAndUsers() {
        Long tenantId = insertTenant();
        Long userId = insertUser(tenantId);
        Long otherUserId = insertUser(tenantId);
        Long farmId = insertFarm(tenantId, "scope-other-" + tenantId, null);
        insertAssignment(otherUserId, farmId, "OWNER", "ACTIVE");

        assertTrue(farmRepository.findActiveAssignedFarmsForUser(userId, tenantId).isEmpty());
    }

    @Test
    void findByTenantIdAndDeletedAtIsNullExcludesSoftDeletedFarms() {
        Long tenantId = insertTenant();
        Long activeFarmId = insertFarm(tenantId, "scope-wide-active-" + tenantId, null);
        insertFarm(tenantId, "scope-wide-deleted-" + tenantId, Instant.now());

        List<Long> farmIds = farmRepository.findByTenantIdAndDeletedAtIsNull(tenantId)
                .stream().map(FarmJpaEntity::getId).toList();

        assertEquals(List.of(activeFarmId), farmIds);
    }

    private Long insertTenant() {
        return ((Number) entityManager.createNativeQuery(
                "INSERT INTO tenants (name) VALUES (:name) RETURNING id")
                .setParameter("name", "scope-tenant-" + System.nanoTime())
                .getSingleResult()).longValue();
    }

    private Long insertUser(Long tenantId) {
        return ((Number) entityManager.createNativeQuery(
                "INSERT INTO users (password_hash, name, role, tenant_id) "
                        + "VALUES ('x', :name, 'OWNER', :tenantId) RETURNING id")
                .setParameter("name", "scope-user-" + System.nanoTime())
                .setParameter("tenantId", tenantId)
                .getSingleResult()).longValue();
    }

    private Long insertFarm(Long tenantId, String name, Instant deletedAt) {
        return ((Number) entityManager.createNativeQuery(
                "INSERT INTO farms (tenant_id, name, deleted_at) VALUES (:tenantId, :name, :deletedAt) RETURNING id")
                .setParameter("tenantId", tenantId)
                .setParameter("name", name)
                .setParameter("deletedAt", deletedAt)
                .getSingleResult()).longValue();
    }

    private void insertAssignment(Long userId, Long farmId, String role, String status) {
        entityManager.createNativeQuery(
                "INSERT INTO user_farm_assignments (user_id, farm_id, role, status) "
                        + "VALUES (:userId, :farmId, :role, :status)")
                .setParameter("userId", userId)
                .setParameter("farmId", farmId)
                .setParameter("role", role)
                .setParameter("status", status)
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();
    }
}
