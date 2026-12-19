package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceGpsQualityJpaEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Real-DB integration for the ZCode #141 O1 finding: the targeted override
 * update is a bulk JPQL statement that bypasses the persistence context, so
 * a same-transaction {@code findById} re-read (the shape of
 * {@code ThresholdOverrideService.put} → {@code status}) must not serve the
 * stale pre-update snapshot. The flush/clear flags on
 * {@link SpringDataDeviceGpsQualityRepository#updateThresholdOverride} are
 * what makes the PUT response echo the persisted value; the Mockito unit
 * test cannot see this JPA semantics, hence this real-EntityManager test.
 * Local machines without Docker cannot run it — the remote integration
 * testbed covers it (AGENTS §5b).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=validate")
class ThresholdOverridePersistenceIntegrationTest {

    // A V10 seed device — the quality table carries an FK to devices, so
    // the row must reference an id that survives the full migration chain.
    private static final Long DEVICE_ID = 1L;

    @Autowired
    private SpringDataDeviceGpsQualityRepository repository;

    /** Minimal row matching the service's insert path (nulls untouched). */
    private DeviceGpsQualityJpaEntity qualityRow() {
        DeviceGpsQualityJpaEntity row = new DeviceGpsQualityJpaEntity();
        row.setDeviceId(DEVICE_ID);
        row.setEStaticM(new BigDecimal("5.87"));
        row.setEStaticSource("CALIBRATION_SESSION");
        row.setConfidence("HIGH");
        row.setSource("HISTORICAL_REST");
        row.setSampleCount(29);
        row.setRestSampleCount(12);
        row.setWindowStart(Instant.parse("2026-12-18T16:00:00Z"));
        row.setWindowEnd(Instant.parse("2026-12-19T01:00:00Z"));
        row.setDetails("{\"origin\":\"TEST\"}");
        return row;
    }

    @Test
    void targetedUpdate_sameTransactionReReadSeesTheNewOverride() {
        repository.saveAndFlush(qualityRow());

        // The PUT sequence: findById first (primes the persistence context
        // with override=null), then the targeted bulk update.
        assertThat(repository.findById(DEVICE_ID)).isPresent();
        repository.updateThresholdOverride(DEVICE_ID, new BigDecimal("8.00"));

        // status() re-reads in the same transaction — it must observe the
        // persisted 8.00, not the primed null snapshot (O1 regression).
        DeviceGpsQualityJpaEntity reread = repository.findById(DEVICE_ID).orElseThrow();
        assertThat(reread.getThresholdOverrideM())
                .isEqualByComparingTo("8.00");
    }

    @Test
    void targetedUpdate_clearingToNullIsVisibleOnSameTransactionReRead() {
        DeviceGpsQualityJpaEntity seeded = qualityRow();
        seeded.setThresholdOverrideM(new BigDecimal("8.00"));
        repository.saveAndFlush(seeded);

        assertThat(repository.findById(DEVICE_ID)).isPresent();
        repository.updateThresholdOverride(DEVICE_ID, null);

        // DELETE path: the cleared column is observed in-transaction too.
        DeviceGpsQualityJpaEntity reread = repository.findById(DEVICE_ID).orElseThrow();
        assertThat(reread.getThresholdOverrideM()).isNull();
        // Audit row kept (spec: clearing never deletes the row).
        assertThat(reread.getEStaticM()).isEqualByComparingTo("5.87");
    }
}
