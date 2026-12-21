package com.smartlivestock.iot.domain.port.dto;

import java.time.Instant;

/**
 * Four-state calibration lifecycle status of one device (lifecycle spec
 * §3.2 A3) plus the observability fields the device list renders next to
 * it. Derived from the calibration session table on the ranch side, so it
 * naturally covers unbound (not-yet-installed) devices too.
 *
 * @param status        lifecycle state (see {@link Status})
 * @param lastSessionAt ended_at of the newest usable COMPLETED session for
 *                      VALID/EXPIRED; started_at of the most recent session
 *                      of any kind for INVALIDATED; {@code null} for MISSING
 * @param eStaticSource current {@code device_gps_quality.e_static_source}
 *                      (CALIBRATION_SESSION / CALIBRATION_POINT /
 *                      REPORTED_ACCURACY / MODEL_DEFAULT); {@code null} when
 *                      no quality row exists yet
 * @param hasActiveSession whether the device owns an IN_PROGRESS session
 *                      right now — same finder as the session-create 409
 *                      gate (TODO #30, 2026-12-21). MISSING deliberately
 *                      stays unsplit: this flag is how a never-calibrated
 *                      device with a running session distinguishes itself
 *                      from a plain never-calibrated one (picker badge),
 *                      without a fifth lifecycle state.
 */
public record CalibrationStatusInfo(Long deviceId, Status status,
                                    Instant lastSessionAt, String eStaticSource,
                                    boolean hasActiveSession) {

    public enum Status {
        /** Newest non-invalidated COMPLETED session is fresh and carries e_p90. */
        VALID,
        /** A COMPLETED session exists but is outside the validity window (or degenerate). */
        EXPIRED,
        /** No usable COMPLETED session, but an invalidated session exists (spec §1.5). */
        INVALIDATED,
        /** No calibration sessions at all. */
        MISSING
    }
}
