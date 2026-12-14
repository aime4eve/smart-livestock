package com.smartlivestock.ranch.domain.port.dto;

import java.math.BigDecimal;

/**
 * Per-frame motion evidence used by the static-drift gate. Values come from
 * device_telemetry_logs, not from gps_logs: step count and acceleration are
 * the only signals that can tell "device did not move" from "GPS drifted".
 *
 * @param stepNumber           firmware counter carried by the current frame
 * @param accelMagnitudeG      acceleration magnitude including gravity; rest ≈ 1 g
 * @param restFrameCount       how many of the sampled recent frames look at rest
 * @param sampledFrameCount    how many frames the count is based on
 */
public record MotionEvidence(
        Integer stepNumber,
        BigDecimal accelMagnitudeG,
        int restFrameCount,
        int sampledFrameCount
) {
}
