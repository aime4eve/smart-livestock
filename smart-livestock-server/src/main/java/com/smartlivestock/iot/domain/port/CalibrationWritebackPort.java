package com.smartlivestock.iot.domain.port;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * ACL write port for the admin static-check → calibration-session writeback
 * (issue #141, Task 9, spec §5.6). The iot module owns the admin GPS quality
 * checks but must not reach into ranch application services directly, so the
 * port is defined here and implemented on the ranch side
 * ({@code ranch/infrastructure/acl/CalibrationWritebackAdapter}).
 *
 * <p>Contract: called AFTER an admin STATIC check row was persisted, with the
 * RTK truth-point coordinates as the anchor. The implementor runs the whole
 * writeback pipeline — window frames (≤ {@code smartlivestock.gps-quality
 * .calibration-radius-m} from the point), the ≥ {@code static-min-frames}
 * gate, the nearest-rank spread P90 clamp [5, 50] — and writes one
 * {@code device_calibration_sessions} row ({@code source=ADMIN_SESSION},
 * {@code status=COMPLETED}, {@code anchor=basis=RTK point},
 * {@code ended_at} = the check's window end) followed by a synchronous
 * {@code recompute(deviceId)} so the resolver priority-1 value takes effect
 * immediately.</p>
 *
 * <p>An admin check that does not constitute a calibration (too few frames,
 * device uninstalled, no farm resolvable) is a normal outcome, not an error:
 * the implementor skips the write and only logs — the admin check itself
 * stays successful. Implementors must therefore never throw for expected
 * skip situations.</p>
 */
public interface CalibrationWritebackPort {

    /**
     * Writeback of one admin STATIC check as a COMPLETED calibration session.
     *
     * @param deviceId  device the check belongs to (gps_logs owner)
     * @param anchorLat RTK truth latitude (also the E basis — anchor-ruler
     *                  split does not apply: the surveyed point IS the ruler)
     * @param anchorLng RTK truth longitude
     * @param startedAt check window start
     * @param endedAt   check window end (becomes the session {@code ended_at}
     *                  the resolver freshness reads)
     */
    void writeAdminStaticSession(Long deviceId,
                                 BigDecimal anchorLat,
                                 BigDecimal anchorLng,
                                 Instant startedAt,
                                 Instant endedAt);
}
