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

    /**
     * Most recent session of one device with the given status that is NOT
     * invalidated (lifecycle spec §1.5, review S1): the exclusion lives in
     * the query signature itself so the StaticErrorResolver priority-1
     * source and the Task 3 binding check are same-source by construction —
     * an invalidated newest session can no longer shadow an older valid one.
     */
    Optional<DeviceCalibrationSessionJpaEntity>
            findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                    Long deviceId, String status);

    /** Most recent session by started_at (IN_PROGRESS rows carry no ended_at). */
    Optional<DeviceCalibrationSessionJpaEntity> findTopByDeviceIdAndStatusOrderByStartedAtDesc(
            Long deviceId, String status);

    /**
     * Whether at least one invalidated session exists for the device
     * (lifecycle spec §1.5) — the INVALIDATED branch of the Task 3
     * calibrationStatus matrix.
     */
    boolean existsByDeviceIdAndInvalidatedAtIsNotNull(Long deviceId);

    /** One device's session history; sort and page size come from the pageable. */
    Page<DeviceCalibrationSessionJpaEntity> findByDeviceId(Long deviceId, Pageable pageable);
}
