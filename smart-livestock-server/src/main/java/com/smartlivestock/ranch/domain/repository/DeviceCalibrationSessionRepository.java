package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;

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
     * {@code ended_at} first. The StaticErrorResolver (Task 5) uses it with
     * status=COMPLETED as its priority-1 source (ended_at within rolling
     * 30 days).
     */
    Optional<DeviceCalibrationSession> findTopByDeviceIdAndStatusOrderByEndedAtDesc(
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
}
