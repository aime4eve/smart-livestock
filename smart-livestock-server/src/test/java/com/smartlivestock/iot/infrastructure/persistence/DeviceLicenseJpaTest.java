package com.smartlivestock.iot.infrastructure.persistence;

import com.smartlivestock.iot.domain.model.DeviceLicense;
import com.smartlivestock.iot.domain.model.LicenseStatus;
import com.smartlivestock.iot.domain.repository.DeviceLicenseRepository;
import com.smartlivestock.iot.infrastructure.persistence.entity.DeviceLicenseJpaEntity;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataTenantRepository;
import com.smartlivestock.identity.infrastructure.persistence.entity.TenantJpaEntity;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Issue #69 round-trip (REQUIRES DOCKER — 需远程): activating a license then
 * revoking it through the domain port must not write NULL over the NOT NULL
 * created_at column. Before the fix the mapper rebuilds the JPA entity
 * without createdAt, so the merge-based revoke UPDATE carried created_at=NULL
 * and hit the constraint. The domain model has no createdAt, so the column is
 * asserted through the Spring Data entity repository.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@Import(JpaDeviceLicenseRepositoryImpl.class)
class DeviceLicenseJpaTest {

    /** Deterministic marker name so repeat runs on a persistent testbed DB reuse the row. */
    private static final String TENANT_NAME = "device-license-jpa-test-#69";

    @Autowired
    private DeviceLicenseRepository licenseRepository;

    @Autowired
    private SpringDataDeviceLicenseRepository springDataLicenseRepository;

    @Autowired
    private SpringDataTenantRepository springDataTenantRepository;

    @Autowired
    private EntityManager entityManager;

    private Long tenantId;

    @BeforeEach
    void seedTenant() {
        // The license row carries tenant_id NOT NULL REFERENCES tenants(id).
        // The old hardcoded 7 only existed as residue in the persistent
        // testbed DB and broke on any fresh database (no tenant seeding for
        // id 7). Create the tenant here instead; find-or-create keeps the
        // row bounded on a persistent DB, and @DataJpaTest rollback removes
        // it on fresh ones.
        TenantJpaEntity tenant = springDataTenantRepository.findAll().stream()
                .filter(t -> TENANT_NAME.equals(t.getName()))
                .findFirst()
                .orElseGet(() -> {
                    TenantJpaEntity created = new TenantJpaEntity();
                    created.setName(TENANT_NAME);
                    // phase is CHECK-constrained to SAMPLE/BATCH.
                    created.setPhase("SAMPLE");
                    return springDataTenantRepository.save(created);
                });
        tenantId = tenant.getId();
    }

    @Test
    void activateThenRevokeKeepsCreatedAtAndEndsRevoked() {
        // The remote testbed DB persists across runs; purge any leftovers for
        // the fixed deviceId so the test is idempotent (issue #69).
        springDataLicenseRepository.deleteAll(
                springDataLicenseRepository.findByDeviceId(42L));
        springDataLicenseRepository.flush();

        Instant expiresAt = Instant.now().plus(365, ChronoUnit.DAYS);
        DeviceLicense license = new DeviceLicense(42L, tenantId, "license-key-#69", expiresAt);
        DeviceLicense saved = licenseRepository.save(license);
        assertThat(saved.getId()).isNotNull();

        // The column is read-only for Hibernate (insertable=false) and filled
        // by the DB DEFAULT NOW() on INSERT, so the stored value is only
        // visible through a DB round-trip — the in-memory @PrePersist value
        // is never written and can never equal the stored one.
        entityManager.flush();
        entityManager.clear();
        Instant storedCreatedAt = springDataLicenseRepository.findById(saved.getId())
                .orElseThrow().getCreatedAt();
        assertThat(storedCreatedAt).isNotNull();

        DeviceLicense reloaded = licenseRepository.findById(saved.getId()).orElseThrow();
        reloaded.revoke();
        licenseRepository.save(reloaded);

        // The merge-based revoke rebuilds the JPA entity without createdAt
        // (the domain model has no such field), which nulls the managed
        // copy's in-memory field; the read-only column itself stays intact.
        // Flush + clear forces the final read to round-trip to the DB — the
        // #69 regression (NULL over the NOT NULL column) is only visible
        // there, never through the wiped in-memory state.
        entityManager.flush();
        entityManager.clear();

        DeviceLicenseJpaEntity afterRevoke = springDataLicenseRepository
                .findById(saved.getId()).orElseThrow();
        assertThat(afterRevoke.getStatus()).isEqualTo(LicenseStatus.REVOKED.name());
        // created_at survives the merge-based revoke UPDATE unchanged
        assertThat(afterRevoke.getCreatedAt()).isEqualTo(storedCreatedAt);
    }
}
