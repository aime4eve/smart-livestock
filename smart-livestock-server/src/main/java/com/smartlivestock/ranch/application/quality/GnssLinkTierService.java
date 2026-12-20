package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Device-level GNSS link tiering behind the GNSS-only window filter
 * (lifecycle spec §2.4, plan Task 11, review ISS-06 three-element rule).
 *
 * <p>A device is <em>GNSS tier</em> when its observation window holds at
 * least {@code smartlivestock.gps-quality.gnss-tier-min-frames} frames with
 * hdop present (default 1 — pure presence semantics: one frame of new-link
 * evidence is proof enough). Zero such frames degrade the device to
 * <em>LEGACY</em>: the filter never touches it, so an old-firmware device
 * (or a GNSS-tier device whose firmware regressed into stopping hdop)
 * calibrates and estimates exactly as before — the fleet-degradation path
 * never interrupts. Presence only: no numeric HDOP gate (the 511@
 * {@code 1264f9} counter-example — HDOP 0.93 with a 283 m bad fix — rules
 * the numeric tier out; that belongs to P2/C2).</p>
 *
 * <p>The three ISS-06 elements as implemented:</p>
 * <ul>
 *   <li><strong>Observation window</strong> — the CALLER's own window, so
 *       the tier always rides the window the filter would act on: the E
 *       estimation path passes its fetch span (rolling 30-day rolling window
 *       ∩ trust start; sliding mode the same fetch span, which fully
 *       contains the §2.2 sliding set — a superset judgment can only enable
 *       the filter when new-link evidence exists inside the span, and a
 *       GNSS-link device's hdop-less qualified windows are precisely the
 *       frames §2.4 exists to exclude); the session paths pass the session
 *       window itself ([started_at, now] / the admin check window); the P6
 *       source passes its 7-day ∩ effective_since sample window.</li>
 *   <li><strong>Re-judged on every call</strong> — runtime judgment, no
 *       persisted column (review ISS-06 / plan T2 ruling: M4 materialization
 *       is deferred to C2): each recompute rolls the window and re-counts,
 *       so the tier follows the data automatically (upgrade on first hdop
 *       frame, degrade when the firmware stops sending them).</li>
 *   <li><strong>Filter never breaks LEGACY</strong> — the master switch
 *       {@code gnss-only-filter=off} short-circuits here WITHOUT any count
 *       query, and a LEGACY verdict returns false, leaving every query
 *       byte-for-byte as before.</li>
 * </ul>
 *
 * <p>The count window mirrors the query it gates exactly: telemetry frames
 * count {@code [from, to)} matching {@code findRestFrames}; gps_logs frames
 * count {@code [from, to]} matching the BETWEEN-window queries (liveStats /
 * admin writeback / P6 accuracies). hdop did not exist before the P0 moment
 * ({@code V20261219100000}), so windows reaching further back simply count
 * nothing there — no extra clamp needed. A threshold configured below 1
 * disables the filter entirely: with presence semantics a non-positive
 * minimum would flag every device GNSS — including pure-LEGACY fleets —
 * which is exactly the protection this tiering exists to provide.</p>
 */
@Component
@RequiredArgsConstructor
public class GnssLinkTierService {

    private final DeviceSignalPort deviceSignalPort;
    private final GpsLogRepository gpsLogRepository;
    private final GpsQualityProperties properties;

    /**
     * Whether the GNSS-only filter applies to this device over
     * {@code [from, to)} — the telemetry-frame flavor (rest-frame sliding
     * window of the E estimation path).
     */
    public boolean filterAppliesOverTelemetry(Long deviceId, Instant from, Instant to) {
        return filterApplies(deviceId, from, to, false);
    }

    /**
     * Whether the GNSS-only filter applies to this device over
     * {@code [from, to]} — the gps_logs flavor (session liveStats, admin
     * writeback window, P6 accuracy sampling).
     */
    public boolean filterAppliesOverGpsLogs(Long deviceId, Instant from, Instant to) {
        return filterApplies(deviceId, from, to, true);
    }

    /** Switch-off short-circuit + presence-threshold verdict (see class doc). */
    private boolean filterApplies(Long deviceId, Instant from, Instant to,
                                  boolean gpsLogsWindow) {
        if (deviceId == null || from == null || to == null
                || !properties.isGnssOnlyFilter()) {
            return false;
        }
        int minFrames = properties.getGnssTierMinFrames();
        if (minFrames < 1) {
            // Guardrail: presence semantics need at least one-frame evidence;
            // a misconfigured 0 would tier every device GNSS — including
            // pure-LEGACY fleets the tiering exists to protect.
            return false;
        }
        long hdopFrames = gpsLogsWindow
                ? gpsLogRepository.countHdopFrames(deviceId, from, to)
                : deviceSignalPort.countHdopFrames(deviceId, from, to);
        return hdopFrames >= minFrames;
    }
}
