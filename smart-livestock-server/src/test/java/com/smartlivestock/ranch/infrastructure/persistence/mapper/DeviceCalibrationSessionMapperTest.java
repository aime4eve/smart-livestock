package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceCalibrationSessionJpaEntity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Three-direction mapping checks for the calibration session mirror
 * (issue #141 Task 4). Mirrors DeviceGpsQualityMapperTest: NOT NULL
 * columns (status / frame_count / source) must never receive an explicit
 * NULL on the insert or update direction; the read direction must
 * round-trip every column including the nullable finish-time ones.
 */
class DeviceCalibrationSessionMapperTest {

    private DeviceCalibrationSession completedSession() {
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setId(42L);
        session.setDeviceId(7L);
        session.setFarmId(3L);
        session.setAnchorLat(new BigDecimal("30.1234567"));
        session.setAnchorLng(new BigDecimal("120.7654321"));
        session.setBasisLat(new BigDecimal("30.1235000"));
        session.setBasisLng(new BigDecimal("120.7654000"));
        session.setStartedAt(Instant.parse("2026-12-18T01:00:00Z"));
        session.setEndedAt(Instant.parse("2026-12-18T05:00:00Z"));
        session.setStatus("COMPLETED");
        session.setFrameCount(52);
        session.setEP90M(new BigDecimal("8.40"));
        session.setAbortReason(null);
        session.setSource("RANCHER_SESSION");
        session.setCreatedBy(11L);
        session.setCreatedAt(Instant.parse("2026-12-18T01:00:01Z"));
        return session;
    }

    @Test
    void insertDirectionCarriesEveryColumn() {
        DeviceCalibrationSessionJpaEntity jpa =
                DeviceCalibrationSessionMapper.toJpaEntity(completedSession());

        assertThat(jpa.getId()).isEqualTo(42L);
        assertThat(jpa.getDeviceId()).isEqualTo(7L);
        assertThat(jpa.getFarmId()).isEqualTo(3L);
        assertThat(jpa.getAnchorLat()).isEqualByComparingTo("30.1234567");
        assertThat(jpa.getAnchorLng()).isEqualByComparingTo("120.7654321");
        assertThat(jpa.getBasisLat()).isEqualByComparingTo("30.1235000");
        assertThat(jpa.getBasisLng()).isEqualByComparingTo("120.7654000");
        assertThat(jpa.getStartedAt()).isEqualTo(Instant.parse("2026-12-18T01:00:00Z"));
        assertThat(jpa.getEndedAt()).isEqualTo(Instant.parse("2026-12-18T05:00:00Z"));
        assertThat(jpa.getStatus()).isEqualTo("COMPLETED");
        assertThat(jpa.getFrameCount()).isEqualTo(52);
        assertThat(jpa.getEP90M()).isEqualByComparingTo("8.40");
        assertThat(jpa.getAbortReason()).isNull();
        assertThat(jpa.getSource()).isEqualTo("RANCHER_SESSION");
        assertThat(jpa.getCreatedBy()).isEqualTo(11L);
        assertThat(jpa.getCreatedAt()).isEqualTo(Instant.parse("2026-12-18T01:00:01Z"));
    }

    @Test
    void readDirectionRoundTripsCompletedSession() {
        DeviceCalibrationSessionJpaEntity jpa =
                DeviceCalibrationSessionMapper.toJpaEntity(completedSession());
        DeviceCalibrationSession read = DeviceCalibrationSessionMapper.toDomain(jpa);

        assertThat(read.getId()).isEqualTo(42L);
        assertThat(read.getDeviceId()).isEqualTo(7L);
        assertThat(read.getFarmId()).isEqualTo(3L);
        assertThat(read.getAnchorLat()).isEqualByComparingTo(jpa.getAnchorLat());
        assertThat(read.getAnchorLng()).isEqualByComparingTo(jpa.getAnchorLng());
        assertThat(read.getBasisLat()).isEqualByComparingTo(jpa.getBasisLat());
        assertThat(read.getBasisLng()).isEqualByComparingTo(jpa.getBasisLng());
        assertThat(read.getStartedAt()).isEqualTo(jpa.getStartedAt());
        assertThat(read.getEndedAt()).isEqualTo(jpa.getEndedAt());
        assertThat(read.getStatus()).isEqualTo("COMPLETED");
        assertThat(read.getFrameCount()).isEqualTo(52);
        assertThat(read.getEP90M()).isEqualByComparingTo("8.40");
        assertThat(read.getAbortReason()).isNull();
        assertThat(read.getSource()).isEqualTo("RANCHER_SESSION");
        assertThat(read.getCreatedBy()).isEqualTo(11L);
        assertThat(read.getCreatedAt()).isEqualTo(jpa.getCreatedAt());
    }

    @Test
    void inProgressSessionMapsBasisAndFinishFieldsAsNull() {
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setDeviceId(7L);
        session.setFarmId(3L);
        session.setAnchorLat(new BigDecimal("30.1234567"));
        session.setAnchorLng(new BigDecimal("120.7654321"));
        session.setStartedAt(Instant.parse("2026-12-18T01:00:00Z"));

        DeviceCalibrationSessionJpaEntity jpa = DeviceCalibrationSessionMapper.toJpaEntity(session);
        // In-progress row: basis + finish-time columns stay NULL (spec §3).
        assertThat(jpa.getBasisLat()).isNull();
        assertThat(jpa.getBasisLng()).isNull();
        assertThat(jpa.getEndedAt()).isNull();
        assertThat(jpa.getEP90M()).isNull();
        assertThat(jpa.getAbortReason()).isNull();

        DeviceCalibrationSession read = DeviceCalibrationSessionMapper.toDomain(jpa);
        assertThat(read.getBasisLat()).isNull();
        assertThat(read.getEP90M()).isNull();
        assertThat(read.getEndedAt()).isNull();
    }

    @Test
    void updateDirectionOverwritesMutableColumnsForFinishTransition() {
        DeviceCalibrationSessionJpaEntity existing =
                DeviceCalibrationSessionMapper.toJpaEntity(completedSession());
        existing.setStatus("IN_PROGRESS");
        existing.setBasisLat(null);
        existing.setBasisLng(null);
        existing.setEndedAt(null);
        existing.setEP90M(null);
        existing.setFrameCount(0);

        // finish endpoint writes basis / ended_at / e_p90 / status / frame_count.
        DeviceCalibrationSession finished = completedSession();
        DeviceCalibrationSessionMapper.updateEntity(existing, finished);

        assertThat(existing.getStatus()).isEqualTo("COMPLETED");
        assertThat(existing.getBasisLat()).isEqualByComparingTo("30.1235000");
        assertThat(existing.getBasisLng()).isEqualByComparingTo("120.7654000");
        assertThat(existing.getEndedAt()).isEqualTo(Instant.parse("2026-12-18T05:00:00Z"));
        assertThat(existing.getEP90M()).isEqualByComparingTo("8.40");
        assertThat(existing.getFrameCount()).isEqualTo(52);
    }

    @Test
    void nullNotNullColumnsNormalizeToDefaultsOnInsertAndUpdate() {
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setDeviceId(7L);
        session.setFarmId(3L);
        session.setAnchorLat(new BigDecimal("30.1234567"));
        session.setAnchorLng(new BigDecimal("120.7654321"));
        session.setStartedAt(Instant.parse("2026-12-18T01:00:00Z"));
        session.setStatus(null);
        session.setFrameCount(null);
        session.setSource(null);

        DeviceCalibrationSessionJpaEntity inserted =
                DeviceCalibrationSessionMapper.toJpaEntity(session);
        assertThat(inserted.getStatus()).isEqualTo("IN_PROGRESS");
        assertThat(inserted.getFrameCount()).isZero();
        assertThat(inserted.getSource()).isEqualTo("RANCHER_SESSION");

        DeviceCalibrationSessionJpaEntity existing = new DeviceCalibrationSessionJpaEntity();
        DeviceCalibrationSessionMapper.updateEntity(existing, session);
        assertThat(existing.getStatus()).isEqualTo("IN_PROGRESS");
        assertThat(existing.getFrameCount()).isZero();
        assertThat(existing.getSource()).isEqualTo("RANCHER_SESSION");
    }

    /**
     * Lifecycle spec §1.5 (Task 2, M2): the invalidation columns round-trip
     * in every mapping direction. Carrying them through the update direction
     * is safe (unlike device_gps_quality) because every save of an existing
     * session row goes load→mutate→save and the read direction restores the
     * values — a fresh in-progress session simply has them null.
     */
    @Test
    void invalidationColumnsRoundTripAllThreeDirections() {
        DeviceCalibrationSession session = completedSession();
        Instant invalidatedAt = Instant.parse("2026-12-20T08:00:00Z");
        session.setInvalidatedAt(invalidatedAt);
        session.setInvalidationReason("HARDWARE_SWAP");

        // Insert direction carries both columns.
        DeviceCalibrationSessionJpaEntity inserted =
                DeviceCalibrationSessionMapper.toJpaEntity(session);
        assertThat(inserted.getInvalidatedAt()).isEqualTo(invalidatedAt);
        assertThat(inserted.getInvalidationReason()).isEqualTo("HARDWARE_SWAP");

        // Read direction round-trips them (domain model exposes the state).
        DeviceCalibrationSession read = DeviceCalibrationSessionMapper.toDomain(inserted);
        assertThat(read.getInvalidatedAt()).isEqualTo(invalidatedAt);
        assertThat(read.getInvalidationReason()).isEqualTo("HARDWARE_SWAP");

        // Update direction preserves them on load→mutate→save cycles.
        DeviceCalibrationSessionJpaEntity existing =
                DeviceCalibrationSessionMapper.toJpaEntity(completedSession());
        existing.setInvalidatedAt(invalidatedAt);
        existing.setInvalidationReason("FIRMWARE_UPGRADE");
        DeviceCalibrationSessionMapper.updateEntity(existing, read);
        assertThat(existing.getInvalidatedAt()).isEqualTo(invalidatedAt);
        assertThat(existing.getInvalidationReason()).isEqualTo("HARDWARE_SWAP");

        // A fresh session keeps them null (grandfather semantics: NULL row
        // = still valid, lifecycle spec §4.1).
        DeviceCalibrationSession fresh = completedSession();
        assertThat(fresh.getInvalidatedAt()).isNull();
        assertThat(fresh.getInvalidationReason()).isNull();
    }
}
