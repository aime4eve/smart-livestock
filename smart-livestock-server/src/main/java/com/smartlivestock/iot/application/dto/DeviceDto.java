package com.smartlivestock.iot.application.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.smartlivestock.iot.domain.model.Device;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.Duration;

public record DeviceDto(
        Long id,
        Long tenantId,
        String deviceCode,
        String serialNo,
        String deviceType,
        String status,
        String runtimeStatus,
        Integer batteryLevel,
        String firmwareVersion,
        String devEui,
        Instant lastOnlineAt,
        @JsonSerialize(using = ToStringSerializer.class)
        Long platformDeviceId,
        // Issue #67 / H1: tells the caller whether the add-device flow actually
        // completed platform registration. false + status INVENTORY means the
        // platform call failed transiently and the device can be re-registered
        // later; the two facts can no longer diverge silently.
        boolean platformRegistered,
        Integer rssi,
        BigDecimal snr,
        String lastGateway,
        Integer antiDisassemblyStatus,
        String softwareVersion,
        String hardwareVersion,
        String workMode,
        Instant lastTelemetrySyncedAt
) {
    public static DeviceDto from(Device device) {
        String runtimeStatus = device.getRuntimeStatus();
        if (runtimeStatus == null) {
            Instant lastOnlineAt = device.getLastOnlineAt();
            if (lastOnlineAt != null && Duration.between(lastOnlineAt, Instant.now()).toHours() < 2) {
                runtimeStatus = "online";
            } else {
                runtimeStatus = "offline";
            }
        }
        return new DeviceDto(
                device.getId(),
                device.getTenantId(),
                device.getDeviceCode(),
                device.getSerialNo(),
                device.getDeviceType().name(),
                device.getStatus().name(),
                runtimeStatus,
                device.getBatteryLevel(),
                device.getFirmwareVersion(),
                device.getDevEui(),
                device.getLastOnlineAt(),
                device.getPlatformDeviceId(),
                device.getPlatformDeviceId() != null,
                device.getRssi(),
                device.getSnr(),
                device.getLastGateway(),
                device.getAntiDisassemblyStatus(),
                device.getSoftwareVersion(),
                device.getHardwareVersion(),
                device.getWorkMode(),
                device.getLastTelemetrySyncedAt()
        );
    }
}
