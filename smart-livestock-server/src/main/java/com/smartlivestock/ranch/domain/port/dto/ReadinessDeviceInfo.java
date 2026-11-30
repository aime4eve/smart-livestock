package com.smartlivestock.ranch.domain.port.dto;

import java.time.Instant;

/**
 * Device state used by the fence-validation readiness check.
 *
 * @param livestockId  livestock the device is bound to
 * @param deviceId     device id
 * @param deviceCode   device code (for diagnostics)
 * @param deviceStatus device lifecycle status, e.g. ACTIVE
 * @param runtimeStatus last known runtime status, online/offline
 * @param lastOnlineAt last heartbeat timestamp, may be null
 */
public record ReadinessDeviceInfo(
        Long livestockId,
        Long deviceId,
        String deviceCode,
        String deviceStatus,
        String runtimeStatus,
        Instant lastOnlineAt
) {
}
