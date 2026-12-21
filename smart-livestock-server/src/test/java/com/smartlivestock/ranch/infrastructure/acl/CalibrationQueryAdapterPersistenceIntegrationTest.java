package com.smartlivestock.ranch.infrastructure.acl;

import com.smartlivestock.iot.domain.port.CalibrationQueryPort;
import com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo;
import com.smartlivestock.ranch.application.quality.CalibrationProperties;
import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.ranch.infrastructure.persistence.JpaDeviceCalibrationSessionRepositoryImpl;
import com.smartlivestock.ranch.infrastructure.persistence.JpaDeviceGpsQualityRepositoryImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Real-DB proof of the ranch adapter behind {@code CalibrationQueryPort}
 * (lifecycle plan 2026-12-19 Task 3): the four-state calibrationStatus
 * derivation against real session rows, the markTrustStart clamp + "write
 * only while NULL" rebind semantics through the REAL targeted carrier, and
 * the Spring wiring of the new port/adapter beans themselves (the context
 * startup evidence of plan Task 3 — local machines without Docker skip this
 * class; the 123 testbed covers it, AGENTS §5b).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Import({CalibrationQueryAdapter.class,
        JpaDeviceCalibrationSessionRepositoryImpl.class,
        JpaDeviceGpsQualityRepositoryImpl.class,
        CalibrationProperties.class})
class CalibrationQueryAdapterPersistenceIntegrationTest {

    /** V10 seed device / V9 seed farm — FKs must resolve off the chain. */
    private static final Long DEVICE_ID = 1L;
    private static final Long FARM_ID = 1L;
    private static final Long DEVICE_2 = 2L;

    private static final Instant TRUST_START = Instant.parse("2026-12-19T10:00:00Z");

    @Autowired
    private CalibrationQueryPort adapter;

    @Autowired
    private DeviceCalibrationSessionRepository sessionRepository;

    @Autowired
    private DeviceGpsQualityRepository qualityRepository;

    private DeviceCalibrationSession completedSession(Instant endedAt) {
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setDeviceId(DEVICE_ID);
        session.setFarmId(FARM_ID);
        session.setAnchorLat(new BigDecimal("30.1234567"));
        session.setAnchorLng(new BigDecimal("120.7654321"));
        session.setBasisLat(new BigDecimal("30.1235000"));
        session.setBasisLng(new BigDecimal("120.7654000"));
        session.setStartedAt(endedAt.minusSeconds(3600));
        session.setEndedAt(endedAt);
        session.setStatus("COMPLETED");
        session.setFrameCount(52);
        session.setEP90M(new BigDecimal("8.40"));
        session.setSource("RANCHER_SESSION");
        session.setCreatedAt(Instant.now());
        return session;
    }

    @Test
    void freshCompletedSessionReadsValidThroughRealRows() {
        sessionRepository.save(completedSession(Instant.now().minusSeconds(3600)));
        // A quality row only exists after a recompute / targeted write; create
        // one so the eStaticSource observability field has a value to surface
        // (the minimal-row INSERT carries the MODEL_DEFAULT column default).
        qualityRepository.updateEffectiveSince(DEVICE_ID, TRUST_START);

        assertThat(adapter.hasValidCalibration(DEVICE_ID)).isTrue();

        CalibrationStatusInfo status = adapter.calibrationStatus(DEVICE_ID);
        assertThat(status.status()).isEqualTo(CalibrationStatusInfo.Status.VALID);
        assertThat(status.eStaticSource()).isEqualTo("MODEL_DEFAULT");
    }

    @Test
    void staleSessionReadsExpiredThroughRealRows() {
        sessionRepository.save(completedSession(Instant.now().minusSeconds(31L * 86400)));

        assertThat(adapter.hasValidCalibration(DEVICE_ID)).isFalse();
        assertThat(adapter.calibrationStatus(DEVICE_ID).status())
                .isEqualTo(CalibrationStatusInfo.Status.EXPIRED);
    }

    @Test
    void invalidatedSessionDropsToInvalidatedThroughRealRows() {
        DeviceCalibrationSession invalidated = completedSession(Instant.now().minusSeconds(3600));
        invalidated.setInvalidatedAt(Instant.now());
        invalidated.setInvalidationReason("FIRMWARE_UPGRADE");
        sessionRepository.save(invalidated);

        assertThat(adapter.hasValidCalibration(DEVICE_ID)).isFalse();
        CalibrationStatusInfo status = adapter.calibrationStatus(DEVICE_ID);
        assertThat(status.status()).isEqualTo(CalibrationStatusInfo.Status.INVALIDATED);
        assertThat(status.lastSessionAt()).isEqualTo(invalidated.getStartedAt());
    }

    @Test
    void noSessionsReadMissingThroughRealRows() {
        assertThat(adapter.hasValidCalibration(DEVICE_2)).isFalse();
        CalibrationStatusInfo status = adapter.calibrationStatus(DEVICE_2);
        assertThat(status.status()).isEqualTo(CalibrationStatusInfo.Status.MISSING);
        // No quality row was ever written for this device: the observability
        // field stays null (never a fabricated default).
        assertThat(status.eStaticSource()).isNull();
    }

    /**
     * TODO #30 (2026-12-21) on real rows: a session row left IN_PROGRESS
     * surfaces as the hasActiveSession flag while the lifecycle state itself
     * stays MISSING — the un-split-MISSING design, read back through the
     * same finder the create gate 409s on.
     */
    @Test
    void inProgressSessionFlagsActiveWithoutLeavingMissing() {
        DeviceCalibrationSession running = new DeviceCalibrationSession();
        running.setDeviceId(DEVICE_2);
        running.setFarmId(FARM_ID);
        running.setAnchorLat(new BigDecimal("30.1234567"));
        running.setAnchorLng(new BigDecimal("120.7654321"));
        running.setStartedAt(Instant.now().minusSeconds(600));
        running.setStatus("IN_PROGRESS");
        running.setFrameCount(0);
        running.setSource("RANCHER_SESSION");
        running.setCreatedAt(Instant.now());
        sessionRepository.save(running);

        CalibrationStatusInfo status = adapter.calibrationStatus(DEVICE_2);

        assertThat(status.status()).isEqualTo(CalibrationStatusInfo.Status.MISSING);
        assertThat(status.hasActiveSession()).isTrue();
    }

    @Test
    void markTrustStartOnFreshDeviceCreatesTheMinimalRowWithClampedInstant() {
        assertThat(qualityRepository.findById(DEVICE_2)).isEmpty();

        // Requested before the hdop-migration floor → clamped to it.
        adapter.markTrustStart(DEVICE_2, Instant.parse("2026-12-01T00:00:00Z"));

        DeviceGpsQuality row = qualityRepository.findById(DEVICE_2).orElseThrow();
        assertThat(row.getEffectiveSince())
                .isEqualTo(CalibrationQueryAdapter.TRUST_START_LOWER_BOUND);
        assertThat(row.getConfidence()).isEqualTo("UNCALIBRATED");
    }

    /** Review ISS-05 on a real row: rebinding keeps the original trust start. */
    @Test
    void markTrustStartTwiceKeepsTheFirstValue() {
        adapter.markTrustStart(DEVICE_2, TRUST_START);

        adapter.markTrustStart(DEVICE_2, TRUST_START.plusSeconds(3600));

        assertThat(qualityRepository.findById(DEVICE_2).orElseThrow()
                .getEffectiveSince()).isEqualTo(TRUST_START);
    }

    @Test
    void markTrustStartInsideBoundsWritesTheRequestedInstant() {
        adapter.markTrustStart(DEVICE_2, TRUST_START);

        assertThat(qualityRepository.findById(DEVICE_2).orElseThrow()
                .getEffectiveSince()).isEqualTo(TRUST_START);
    }
}
