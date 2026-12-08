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
