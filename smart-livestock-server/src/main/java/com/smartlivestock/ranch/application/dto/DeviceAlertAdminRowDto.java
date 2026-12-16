package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.port.IoTQueryPort.DeviceAlertInfo;

import java.time.Instant;

/**
 * One row of the platform device-alert listing (issue #126). Device context
 * comes from a LEFT-JOIN-shaped enrichment ({@link DeviceAlertInfo}), so
 * alerts of soft-deleted devices still carry deviceName/devEui/lastOnlineAt/
 * deletedAt. The frontend renders devEui's last 6 chars, never the full EUI.
 */
public record DeviceAlertAdminRowDto(
        Long alertId,
        Long deviceId,
        String deviceName,
        String devEui,
        Instant lastOnlineAt,
        Instant deletedAt,
        String type,
        String severity,
        String status,
        String resolvedType,
        Instant resolvedAt,
        Instant createdAt,
        Long farmId,
        Long livestockId
) {
    public static DeviceAlertAdminRowDto from(Alert alert, DeviceAlertInfo device) {
        return new DeviceAlertAdminRowDto(
                alert.getId(),
                alert.getDeviceId(),
                device == null ? null : device.deviceCode(),
                device == null ? null : device.devEui(),
                device == null ? null : device.lastOnlineAt(),
                device == null ? null : device.deletedAt(),
                alert.getType() == null ? null : alert.getType().name(),
                alert.getSeverity() == null ? null : alert.getSeverity().name(),
                alert.getStatus() == null ? null : alert.getStatus().name(),
                alert.getResolvedType(),
                alert.getResolvedAt(),
                alert.getCreatedAt(),
                alert.getFarmId(),
                alert.getLivestockId()
        );
    }
}
