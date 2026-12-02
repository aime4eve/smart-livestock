package com.smartlivestock.ranch.domain.port.dto;

/**
 * NIX-202 farm-scoped device stats. {@code onlineDevices} follows the
 * runtimeStatus online caliber; {@code totalDevices} counts distinct devices
 * behind the farm's active installations.
 */
public record FarmDeviceStatsInfo(long totalDevices, long onlineDevices) {
}
