package com.smartlivestock.iot.domain.port;

import com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo;

import java.time.Instant;

/**
 * ACL port for the calibration lifecycle (lifecycle plan 2026-12-19 Task 3,
 * spec §3.4): the iot install write paths (W1/W2/W3) must consult and mark
 * calibration state WITHOUT importing any ranch class — the port is defined
 * here and implemented on the ranch side
 * ({@code ranch/infrastructure/acl/CalibrationQueryAdapter}), mirroring the
 * {@link CalibrationWritebackPort} direction precedent.
 *
 * <p>The interface name says "query" for historical reasons: the read
 * operations are the original spec §3.4 surface; the write operation
 * {@link #markTrustStart} was added by review ISS-03 (spec §3.4 write
 * direction) so the bind-time trust start can be persisted from iot without
 * reaching into ranch tables. Admin-side trust-start writers (A5/A6) stay on
 * the ranch side and do NOT go through this port (spec §2.1).</p>
 */
public interface CalibrationQueryPort {

    /**
     * Existence check used by the binding gate (spec §1.3 rule 2): a device
     * has a valid calibration when its newest non-invalidated COMPLETED
     * session carries a non-null e_p90 and ended inside the configured
     * validity window ({@code smartlivestock.calibration.session-validity-days}).
     * This is an existence judgment only — it never recomputes E.
     */
    boolean hasValidCalibration(Long deviceId);

    /**
     * Four-state lifecycle status for list/preflight rendering (spec §3.2 A3):
     * VALID / EXPIRED / INVALIDATED / MISSING plus the last session time and
     * the effective e_static source for observability.
     */
    CalibrationStatusInfo calibrationStatus(Long deviceId);

    /**
     * Bind-time trust start (spec §2.1 writer 1, review ISS-03): called by
     * the three install paths AFTER the installation row is saved. The
     * implementor owns the bidirectional clamp (≥ 2026-12-18 12:00 UTC, the
     * hdop-column migration moment; ≤ now, review S4) and the "write only on
     * first bind" semantics (review ISS-05): an existing non-null
     * {@code effective_since} is kept untouched (rebind must not reset), so
     * calling this again for an already-trusted device is an idempotent
     * no-op.
     */
    void markTrustStart(Long deviceId, Instant trustStart);
}
