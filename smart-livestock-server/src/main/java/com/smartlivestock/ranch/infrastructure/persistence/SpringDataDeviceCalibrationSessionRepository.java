package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceCalibrationSessionJpaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Spring Data access to {@code device_calibration_sessions} (issue #141).
 * The CHECK constraints chk_dcs_status / chk_dcs_abort / chk_dcs_source
 * are enforced by PostgreSQL; callers translate violations into
 * application errors at the service layer (Task 7).
 */
public interface SpringDataDeviceCalibrationSessionRepository
        extends JpaRepository<DeviceCalibrationSessionJpaEntity, Long> {

    /** Most recent session of one device with the given status. */
    Optional<DeviceCalibrationSessionJpaEntity> findTopByDeviceIdAndStatusOrderByEndedAtDesc(
            Long deviceId, String status);

    /** Most recent session by started_at (IN_PROGRESS rows carry no ended_at). */
    Optional<DeviceCalibrationSessionJpaEntity> findTopByDeviceIdAndStatusOrderByStartedAtDesc(
            Long deviceId, String status);

    /** One device's session history; sort and page size come from the pageable. */
    Page<DeviceCalibrationSessionJpaEntity> findByDeviceId(Long deviceId, Pageable pageable);
}
