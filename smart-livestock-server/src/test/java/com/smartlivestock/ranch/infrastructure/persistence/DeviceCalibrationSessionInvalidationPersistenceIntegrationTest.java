package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Real-DB proof of the session invalidation carrier (lifecycle spec §1.5,
 * review S1, Task 2): the {@code invalidated_at IS NULL} condition lives in
 * the repository query itself, so the newest invalidated session cannot
 * shadow an older still-valid one — the StaticErrorResolver priority-1
 * source and the Task 3 binding check are same-source by construction.
 *
 * <p>Booting this context runs the whole Flyway chain on a fresh
 * Testcontainers DB (including V20261220100000) plus Hibernate
 * {@code ddl-auto=validate} over the mapped invalidation columns. Local
 * machines without Docker cannot run it; the remote testbed covers it
 * (AGENTS §5b).</p>
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Import(JpaDeviceCalibrationSessionRepositoryImpl.class)
class DeviceCalibrationSessionInvalidationPersistenceIntegrationTest {

    /** V10 seed device / V9 seed farm — both FKs must resolve off the chain. */
    private static final Long DEVICE_ID = 1L;
    private static final Long FARM_ID = 1L;

    @Autowired
    private DeviceCalibrationSessionRepository sessionRepository;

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
        return sessionRepository.save(session);
    }

    @Test
    void invalidatedNewestSessionIsExcludedOlderValidOneIsReturned() {
        DeviceCalibrationSession older = completedSession(
                Instant.parse("2026-12-01T05:00:00Z"));
        DeviceCalibrationSession newest = completedSession(
                Instant.parse("2026-12-05T05:00:00Z"));

        // Before invalidation the newest COMPLETED session wins.
        assertThat(sessionRepository
                .findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                        DEVICE_ID, "COMPLETED"))
                .hasValueSatisfying(s -> assertThat(s.getId()).isEqualTo(newest.getId()));

        // Invalidate the newest (hardware swap, spec §1.5) through the
        // load→mutate→save path.
        DeviceCalibrationSession loaded = sessionRepository.findById(newest.getId())
                .orElseThrow();
        loaded.setInvalidatedAt(Instant.parse("2026-12-06T08:00:00Z"));
        loaded.setInvalidationReason("HARDWARE_SWAP");
        sessionRepository.save(loaded);

        // The invalidated newest no longer shadows the older valid session.
        assertThat(sessionRepository
                .findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                        DEVICE_ID, "COMPLETED"))
                .hasValueSatisfying(s -> assertThat(s.getId()).isEqualTo(older.getId()));

        // Invalidation is not deletion: the history still carries the row.
        List<DeviceCalibrationSession> history =
                sessionRepository.findByDeviceIdOrderByStartedAtDesc(DEVICE_ID, 10);
        assertThat(history).extracting(DeviceCalibrationSession::getId)
                .containsExactlyInAnyOrder(older.getId(), newest.getId());
    }

    @Test
    void allSessionsInvalidated_topQueryReturnsEmpty() {
        completedSession(Instant.parse("2026-12-03T05:00:00Z"));
        completedSession(Instant.parse("2026-12-04T05:00:00Z"));

        for (DeviceCalibrationSession session
                : sessionRepository.findByDeviceIdOrderByStartedAtDesc(DEVICE_ID, 10)) {
            session.setInvalidatedAt(Instant.parse("2026-12-06T08:00:00Z"));
            session.setInvalidationReason("FIRMWARE_UPGRADE");
            sessionRepository.save(session);
        }

        assertThat(sessionRepository
                .findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                        DEVICE_ID, "COMPLETED"))
                .isEmpty();
    }

    @Test
    void invalidationColumnsRoundTripThroughTheRepository() {
        DeviceCalibrationSession session = completedSession(
                Instant.parse("2026-12-05T05:00:00Z"));
        session.setInvalidatedAt(Instant.parse("2026-12-06T08:00:00Z"));
        session.setInvalidationReason("LOCATION_PARAM_CHANGE");
        DeviceCalibrationSession saved = sessionRepository.save(session);

        DeviceCalibrationSession read =
                sessionRepository.findById(saved.getId()).orElseThrow();
        assertThat(read.getInvalidatedAt())
                .isEqualTo(Instant.parse("2026-12-06T08:00:00Z"));
        assertThat(read.getInvalidationReason()).isEqualTo("LOCATION_PARAM_CHANGE");
    }
}
