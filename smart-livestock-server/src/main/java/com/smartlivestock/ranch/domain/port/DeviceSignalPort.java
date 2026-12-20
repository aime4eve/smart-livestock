package com.smartlivestock.ranch.domain.port;

import java.time.Instant;
import java.util.List;

/** Read model for runtime device signals that can raise ranch alerts. */
public interface DeviceSignalPort {

    List<DeviceSignal> findInstalledDeviceSignals();

    /**
     * Rest-classified telemetry frames with a valid fix in {@code [from, to)}
     * and motion at or below {@code maxMotion} — the historical GPS-quality
     * estimator input (issue #78 D5-1).
     */
    List<RestFrame> findRestFrames(Long deviceId, Instant from, Instant to,
                                   java.math.BigDecimal maxMotion);

    /**
     * GNSS-only flavor of {@link #findRestFrames} (lifecycle spec §2.4, plan
     * Task 11): additionally requires hdop presence — resolved for GNSS-tier
     * devices only, LEGACY devices and the switch-off state keep the
     * unfiltered query (fleet-degradation path never interrupts).
     */
    List<RestFrame> findRestFramesGnssOnly(Long deviceId, Instant from, Instant to,
                                           java.math.BigDecimal maxMotion);

    /**
     * Telemetry frames with hdop present inside {@code [from, to)} — the
     * positive GNSS-link evidence count behind the device-tier verdict
     * (lifecycle spec §2.4, plan Task 11). Presence only, no numeric gate.
     */
    long countHdopFrames(Long deviceId, Instant from, Instant to);

    record RestFrame(
            Instant reportTime,
            java.math.BigDecimal latitude,
            java.math.BigDecimal longitude,
            Integer stepNumber
    ) {}

    record DeviceSignal(
            Long deviceId,
            Long farmId,
            Long livestockId,
            String deviceCode,
            String runtimeStatus,
            Instant lastSeenAt
    ) {}
}
