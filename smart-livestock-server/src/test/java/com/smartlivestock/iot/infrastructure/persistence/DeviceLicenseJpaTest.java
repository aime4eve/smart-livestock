package com.smartlivestock.iot.infrastructure.persistence;

import com.smartlivestock.iot.domain.model.DeviceLicense;
import com.smartlivestock.iot.domain.model.LicenseStatus;
import com.smartlivestock.iot.domain.repository.DeviceLicenseRepository;
import com.smartlivestock.iot.infrastructure.persistence.entity.DeviceLicenseJpaEntity;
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

    @Autowired
    private DeviceLicenseRepository licenseRepository;

    @Autowired
    private SpringDataDeviceLicenseRepository springDataLicenseRepository;

    @Test
    void activateThenRevokeKeepsCreatedAtAndEndsRevoked() {
        // The remote testbed DB persists across runs; purge any leftovers for
        // the fixed deviceId so the test is idempotent (issue #69).
        springDataLicenseRepository.deleteAll(
                springDataLicenseRepository.findByDeviceId(42L));
        springDataLicenseRepository.flush();

        Instant expiresAt = Instant.now().plus(365, ChronoUnit.DAYS);
        DeviceLicense license = new DeviceLicense(42L, 7L, "license-key-#69", expiresAt);
        DeviceLicense saved = licenseRepository.save(license);
        assertThat(saved.getId()).isNotNull();

        Instant createdAt = springDataLicenseRepository.findById(saved.getId())
                .orElseThrow().getCreatedAt();
        assertThat(createdAt).isNotNull();

        DeviceLicense reloaded = licenseRepository.findById(saved.getId()).orElseThrow();
        reloaded.revoke();
        licenseRepository.save(reloaded);

        DeviceLicenseJpaEntity afterRevoke = springDataLicenseRepository
                .findById(saved.getId()).orElseThrow();
        assertThat(afterRevoke.getStatus()).isEqualTo(LicenseStatus.REVOKED.name());
        // created_at survives the merge-based revoke UPDATE unchanged
        assertThat(afterRevoke.getCreatedAt()).isEqualTo(createdAt);
    }
}
