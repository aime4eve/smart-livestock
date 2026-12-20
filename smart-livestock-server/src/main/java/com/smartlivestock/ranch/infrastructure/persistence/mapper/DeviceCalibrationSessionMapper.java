package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceCalibrationSessionJpaEntity;

/**
 * Maps {@link DeviceCalibrationSession} to/from its JPA mirror
 * (issue #141). NOT NULL columns (status / frame_count / source) get the
 * same null-normalizing guards as {@code DeviceGpsQualityMapper}: a null
 * must never reach an explicit INSERT/UPDATE against a NOT NULL column.
 */
public final class DeviceCalibrationSessionMapper {

    private DeviceCalibrationSessionMapper() {
    }

    private static String statusOr(String value) {
        return value == null || value.isEmpty() ? "IN_PROGRESS" : value;
    }

    private static String sourceOr(String value) {
        return value == null || value.isEmpty() ? "RANCHER_SESSION" : value;
    }

    private static Integer frameCountOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    public static DeviceCalibrationSessionJpaEntity toJpaEntity(DeviceCalibrationSession session) {
        DeviceCalibrationSessionJpaEntity jpa = new DeviceCalibrationSessionJpaEntity();
        jpa.setId(session.getId());
        applyFields(jpa, session);
        return jpa;
    }

    /** Full overwrite of the mutable columns (the domain model is authoritative). */
    public static void updateEntity(DeviceCalibrationSessionJpaEntity existing,
                                    DeviceCalibrationSession session) {
        applyFields(existing, session);
    }

    private static void applyFields(DeviceCalibrationSessionJpaEntity jpa,
                                    DeviceCalibrationSession session) {
        jpa.setDeviceId(session.getDeviceId());
        jpa.setFarmId(session.getFarmId());
        jpa.setAnchorLat(session.getAnchorLat());
        jpa.setAnchorLng(session.getAnchorLng());
        jpa.setBasisLat(session.getBasisLat());
        jpa.setBasisLng(session.getBasisLng());
        jpa.setStartedAt(session.getStartedAt());
        jpa.setEndedAt(session.getEndedAt());
        jpa.setStatus(statusOr(session.getStatus()));
        jpa.setFrameCount(frameCountOrZero(session.getFrameCount()));
        jpa.setEP90M(session.getEP90M());
        jpa.setAbortReason(session.getAbortReason());
        jpa.setSource(sourceOr(session.getSource()));
        jpa.setInvalidatedAt(session.getInvalidatedAt());
        jpa.setInvalidationReason(session.getInvalidationReason());
        jpa.setCreatedBy(session.getCreatedBy());
        jpa.setCreatedAt(session.getCreatedAt());
    }

    public static DeviceCalibrationSession toDomain(DeviceCalibrationSessionJpaEntity jpa) {
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setId(jpa.getId());
        session.setDeviceId(jpa.getDeviceId());
        session.setFarmId(jpa.getFarmId());
        session.setAnchorLat(jpa.getAnchorLat());
        session.setAnchorLng(jpa.getAnchorLng());
        session.setBasisLat(jpa.getBasisLat());
        session.setBasisLng(jpa.getBasisLng());
        session.setStartedAt(jpa.getStartedAt());
        session.setEndedAt(jpa.getEndedAt());
        session.setStatus(jpa.getStatus());
        session.setFrameCount(jpa.getFrameCount());
        session.setEP90M(jpa.getEP90M());
        session.setAbortReason(jpa.getAbortReason());
        session.setSource(jpa.getSource());
        session.setInvalidatedAt(jpa.getInvalidatedAt());
        session.setInvalidationReason(jpa.getInvalidationReason());
        session.setCreatedBy(jpa.getCreatedBy());
        session.setCreatedAt(jpa.getCreatedAt());
        return session;
    }
}
