package com.smartlivestock.integration;

import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.infrastructure.persistence.JpaDeviceRepositoryImpl;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * PostgreSQL round-trip for the runtime-status reconciliation queries: the
 * ACTIVE paging query and the targeted status update (bulk JPQL + its
 * transaction). Unit tests mock the repository, so this is the only place the
 * JPQL itself is validated against the real schema.
 * Runs under Testcontainers (jdbc:tc) and skips locally without Docker.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
// @DataJpaTest only registers Spring Data interfaces; the hand-written
// @Repository implementation must be imported explicitly.
@Import(JpaDeviceRepositoryImpl.class)
class DeviceRuntimeStatusRepositoryIntegrationTest {

    @Autowired
    private DeviceRepository deviceRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private Long insertDevice(String code, String status, String runtimeStatus, Instant lastOnlineAt) {
        entityManager.createNativeQuery("""
                        INSERT INTO devices (tenant_id, device_code, device_type, status, runtime_status, last_online_at)
                        VALUES (1, :code, 'TRACKER', :status, :runtimeStatus, :lastOnlineAt)
                        """)
                .setParameter("code", code)
                .setParameter("status", status)
                .setParameter("runtimeStatus", runtimeStatus)
                .setParameter("lastOnlineAt", lastOnlineAt == null ? null : Timestamp.from(lastOnlineAt))
                .executeUpdate();
        entityManager.flush();
        return ((Number) entityManager.createNativeQuery(
                        "SELECT id FROM devices WHERE device_code = :code")
                .setParameter("code", code)
                .getSingleResult()).longValue();
    }

    @Test
    void activePagingReturnsOnlyActiveDevicesInIdOrder() {
        Long activeOne = insertDevice("IT-RT-ACTIVE-1", "ACTIVE", "online", Instant.now());
        Long activeTwo = insertDevice("IT-RT-ACTIVE-2", "ACTIVE", "offline", null);
        Long inventory = insertDevice("IT-RT-INVENTORY", "INVENTORY", "offline", null);
        entityManager.clear();

        List<Long> ids = deviceRepository.findActivePaged(0, 5000).stream()
                .map(Device::getId)
                .toList();

        assertThat(ids).contains(activeOne, activeTwo);
        assertThat(ids).doesNotContain(inventory);
        assertThat(ids).isSorted();
    }

    @Test
    void targetedUpdateChangesStatusWithoutTouchingIngestMarkers() {
        Instant lastSeen = Instant.parse("2026-12-01T00:00:00Z");
        Long id = insertDevice("IT-RT-UPDATE", "ACTIVE", "online", lastSeen);
        entityManager.clear();

        deviceRepository.updateRuntimeStatus(id, "offline");
        entityManager.flush();
        entityManager.clear();

        Object[] row = (Object[]) entityManager.createNativeQuery(
                        "SELECT runtime_status, last_online_at FROM devices WHERE id = :id")
                .setParameter("id", id)
                .getSingleResult();

        assertThat(row[0]).isEqualTo("offline");
        assertThat(((Timestamp) row[1]).toInstant()).isEqualTo(lastSeen);
    }
}
