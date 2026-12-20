package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceCalibrationSessionJpaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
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

    /**
     * Targeted bulk invalidation (lifecycle spec §1.5 / §3.2 A5, review S2):
     * marks EVERY COMPLETED session of the device that is not already
     * invalidated — not just the newest. Invalidating only the newest would
     * let the second-newest session fall back into the resolver priority-1
     * slot (and into the binding check), silently resurrecting the old
     * hardware's measurement after a swap. IN_PROGRESS / ABANDONED /
     * INSUFFICIENT rows are dead ends anyway (no e_p90, resolver ignores
     * them), so the COMPLETED restriction both bounds the blast radius and
     * keeps the write idempotent (re-registration re-touches 0 rows).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update DeviceCalibrationSessionJpaEntity s set s.invalidatedAt = :invalidatedAt, "
            + "s.invalidationReason = :reason "
            + "where s.deviceId = :deviceId and s.status = 'COMPLETED' "
            + "and s.invalidatedAt is null")
    int invalidateCompletedSessions(@Param("deviceId") Long deviceId,
                                    @Param("invalidatedAt") Instant invalidatedAt,
                                    @Param("reason") String reason);
}
