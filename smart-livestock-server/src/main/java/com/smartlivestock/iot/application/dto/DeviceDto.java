package com.smartlivestock.iot.application.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo;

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
        Instant lastTelemetrySyncedAt,
        // A3 (lifecycle plan 2026-12-19 Task 7, spec §3.2 A3): four-state
        // calibration status + observability pair, filled by the device list
        // endpoint AND (R1.5-D1, walkthrough 2026-12-21) the single-device
        // detail endpoint via {@link #withCalibration}; every other
        // construction path leaves them null (binding pickers and the
        // calibration overview render them, Task 14/15).
        String calibrationStatus,
        Instant lastSessionAt,
        String eStaticSource,
        // TODO #30 (2026-12-21): true while the device owns an IN_PROGRESS
        // calibration session — rides the same A3 filler as the triple above
        // (CalibrationStatusInfo.hasActiveSession, same finder as the
        // session-create 409 gate). Non-A3 construction paths keep false.
        boolean hasActiveSession
) {
    /**
     * A3 list filler (lifecycle plan Task 7): returns this row with the
     * calibration triple from the ranch-side derivation
     * ({@link CalibrationStatusInfo} — session-table based, so it covers
     * unbound devices naturally). Null argument keeps the null triple.
     */
    public DeviceDto withCalibration(CalibrationStatusInfo calibration) {
        return new DeviceDto(
                id, tenantId, deviceCode, serialNo, deviceType, status,
                runtimeStatus, batteryLevel, firmwareVersion, devEui,
                lastOnlineAt, platformDeviceId, platformRegistered, rssi, snr,
                lastGateway, antiDisassemblyStatus, softwareVersion,
                hardwareVersion, workMode, lastTelemetrySyncedAt,
                calibration == null ? null : calibration.status().name(),
                calibration == null ? null : calibration.lastSessionAt(),
                calibration == null ? null : calibration.eStaticSource(),
                calibration != null && calibration.hasActiveSession());
    }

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
                device.getLastTelemetrySyncedAt(),
                null,
                null,
                null,
                false
        );
    }
}
