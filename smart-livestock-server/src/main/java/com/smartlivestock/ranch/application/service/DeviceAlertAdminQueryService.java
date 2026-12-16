package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.application.dto.DeviceAlertAdminRowDto;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort.DeviceAlertInfo;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cross-tenant device-alert read model for the platform admin backend
 * (issue #126). PLATFORM_ADMIN has no TenantContext / activeFarmId
 * constraints — the farm scope is resolved explicitly here: a farmId filter
 * pins the scope, a tenantId filter maps to that tenant's farm ids, and the
 * unfiltered case enumerates every farm id so the JPQL always binds a real
 * id list (Postgres type-inference safe).
 *
 * <p>Only device-level alert types are listed (the #125/#126 caliber);
 * animal-facing types stay in the farm alert views.
 */
@Service
@RequiredArgsConstructor
public class DeviceAlertAdminQueryService {

    private final AlertRepository alertRepository;
    private final IoTQueryPort ioTQueryPort;
    private final IdentityQueryPort identityQueryPort;

    /**
     * @param status   active / needs_on_site / archived / all (case-insensitive,
     *                 null or blank = all)
     * @param deviceId nullable device pin (per-device history view)
     * @param tenantId nullable tenant filter (resolved to farm ids)
     * @param farmId   nullable farm filter (wins over tenantId when both given)
     * @param page     1-based page index
     * @param pageSize page size (clamped to >= 1)
     */
    @Transactional(readOnly = true)
    public AlertRepository.AlertPage<DeviceAlertAdminRowDto> list(
            String status, Long deviceId, Long tenantId, Long farmId, int page, int pageSize) {
        List<AlertStatus> statuses = resolveStatuses(status);
        List<Long> farmIds = resolveFarmScope(tenantId, farmId);
        if (farmIds.isEmpty()) {
            return new AlertRepository.AlertPage<>(List.of(), 0);
        }

        AlertRepository.AlertPage<Alert> result = alertRepository.findPlatformDeviceAlertPage(
                statuses,
                DeviceAlertLifecycleService.DEVICE_ALERT_TYPES.stream()
                        .map(Enum::name).toList(),
                farmIds, deviceId, page, pageSize);

        List<Long> deviceIds = result.items().stream()
                .map(Alert::getDeviceId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, DeviceAlertInfo> devices = deviceIds.isEmpty()
                ? Map.of()
                : ioTQueryPort.findDeviceAlertInfosByIds(deviceIds).stream()
                        .collect(Collectors.toMap(DeviceAlertInfo::deviceId, Function.identity(),
                                (a, b) -> a));

        List<DeviceAlertAdminRowDto> rows = result.items().stream()
                .map(alert -> DeviceAlertAdminRowDto.from(alert,
                        alert.getDeviceId() == null ? null : devices.get(alert.getDeviceId())))
                .toList();
        return new AlertRepository.AlertPage<>(rows, result.total());
    }

    private List<AlertStatus> resolveStatuses(String status) {
        if (status == null || status.isBlank() || "all".equalsIgnoreCase(status)) {
            return List.of(AlertStatus.values());
        }
        return switch (status.toLowerCase()) {
            case "active" -> List.of(AlertStatus.ACTIVE);
            case "needs_on_site" -> List.of(AlertStatus.NEEDS_ON_SITE);
            case "archived" -> List.of(AlertStatus.ARCHIVED);
            default -> throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "alerts.admin.invalidStatus", new Object[]{status});
        };
    }

    private List<Long> resolveFarmScope(Long tenantId, Long farmId) {
        if (farmId != null) {
            return List.of(farmId);
        }
        if (tenantId != null) {
            return identityQueryPort.findFarmIdsByTenantId(tenantId);
        }
        return identityQueryPort.findAllFarmIds();
    }
}
