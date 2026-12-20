package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Domain port for {@code device_calibration_sessions} persistence
 * (issue #141, spec v1.2 §3). Kept minimal for Task 4; the session API
 * lifecycle (Task 7) and three-layer quality endpoint (Task 10) extend
 * this port with what they consume — nothing speculative.
 */
public interface DeviceCalibrationSessionRepository {

    DeviceCalibrationSession save(DeviceCalibrationSession session);

    Optional<DeviceCalibrationSession> findById(Long id);

    /**
     * Most recent session of one device with the given status, latest
     * {@code ended_at} first, EXCLUDING invalidated sessions (lifecycle spec
     * §1.5, review S1: the {@code invalidated_at IS NULL} condition lives in
     * the repository query itself, so the StaticErrorResolver priority-1
     * source and the binding check are same-source by construction — an
     * invalidated session drops out of priority 1 immediately, falling the
     * chain through to CALIBRATION_POINT / P6 / MODEL_DEFAULT).
     */
    Optional<DeviceCalibrationSession>
            findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                    Long deviceId, String status);

    /**
     * Most recent session of one device with the given status, latest
     * {@code started_at} first — the in-progress uniqueness check of the
     * session create gate (Task 7). IN_PROGRESS rows carry no ended_at, so
     * the ended_at-ordered finder above cannot serve that lookup.
     */
    Optional<DeviceCalibrationSession> findTopByDeviceIdAndStatusOrderByStartedAtDesc(
            Long deviceId, String status);

    /**
     * One device's session history, newest first, at most {@code limit}
     * rows (session list in the quality endpoint, Task 10).
     */
    List<DeviceCalibrationSession> findByDeviceIdOrderByStartedAtDesc(Long deviceId, int limit);

    /**
     * Whether the device owns at least one invalidated session (lifecycle
     * spec §1.5). Carries the INVALIDATED lifecycle status when the
     * invalidated-excluded top-session finder above comes back empty: the
     * device WAS calibrated and every COMPLETED session has since been
     * invalidated (hardware swap / firmware upgrade / location parameter
     * change / manual ruling), which is a different state from never having
     * calibrated at all (Task 3 calibrationStatus four-state matrix).
     */
    boolean existsByDeviceIdAndInvalidatedAtIsNotNull(Long deviceId);

    /**
     * A5 admin invalidation carrier (lifecycle spec §3.2 A5, review S2,
     * plan Task 6): invalidates EVERY COMPLETED session of the device that
     * is not already invalidated and returns the number of rows touched —
     * the "all sessions, not just the newest" scope is the repository's
     * job, so no caller can reinstate the resurrect-by-fallthrough bug.
     * Invalidation is not deletion: rows stay for audit (spec §1.5).
     */
    int invalidateCompletedSessions(Long deviceId, Instant invalidatedAt, String reason);
}
