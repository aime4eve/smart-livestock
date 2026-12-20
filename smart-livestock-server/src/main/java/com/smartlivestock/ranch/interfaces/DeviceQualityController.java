package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.iot.interfaces.support.AppResourceOwnershipGuard;
import com.smartlivestock.ranch.application.dto.DeviceQualityDto;
import com.smartlivestock.ranch.application.quality.CalibrationProperties;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Issue #78 P3-T4: read the persisted per-device GPS quality estimate. The
 * alert engine keeps computing live via {@code DeviceQualityProvider}; this
 * endpoint backs the quality page and feedback screens.
 *
 * <p>Lifecycle plan 2026-12-19 Task 7 (spec §3.2 A7): {@code
 * /devices/{deviceId}/gps-quality} now also serves unbound devices, so a
 * bind-before-calibrate flow can read its calibration outcome. The release
 * is narrow: the device must pass the explicit tenant guard
 * ({@link AppResourceOwnershipGuard#requireDeviceInTenant}, review S6/P1-1 —
 * the install filter below WAS the only tenant check on this endpoint, so
 * releasing it without a guard would expose cross-tenant reads), then prove
 * itself ACTIVE and of a locating-whitelist type. The farm listing endpoint
 * stays installed-only, and the nightly {@code recomputeAll()} keeps
 * covering installed devices only — unbound rows are written by the session
 * finish recompute and the admin A5/A6 paths.</p>
 *
 * <p>D-W1 (lifecycle walkthrough 2026-12-20): {@link DeviceQualityDto} now
 * also carries the static layer ({@code eStaticM}/{@code eStaticSource})
 * plus the minimal threshold-override caliber, so the device-detail quality
 * card renders the effective static error and its provenance badge. Both
 * release branches serve the same row, so both paths answer the new fields
 * unchanged.</p>
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class DeviceQualityController {

    private final DeviceGpsQualityRepository qualityRepository;
    private final DeviceSignalPort deviceSignalPort;
    private final IdentityQueryPort identityQueryPort;
    private final AppResourceOwnershipGuard appResourceOwnershipGuard;
    private final IoTQueryPort iotQueryPort;
    private final CalibrationProperties calibrationProperties;

    @GetMapping("/devices/{deviceId}/gps-quality")
    public ResponseEntity<ApiResponse<DeviceQualityDto>> deviceQuality(
            @PathVariable Long deviceId) {
        Optional<DeviceSignalPort.DeviceSignal> installed = installedSignals().stream()
                .filter(candidate -> deviceId.equals(candidate.deviceId()))
                .findFirst();
        if (installed.isPresent()) {
            // Bound device: legacy caliber unchanged (install filter + farm
            // ownership). The A7 release branch below never runs for these.
            verifyFarmOwnership(installed.get().farmId());
        } else {
            // Unbound release branch (spec §3.2 A7). Tenant guard FIRST —
            // foreign and unknown devices answer 404 exactly like "not
            // installed" (no existence leak), platform admins (empty tenant
            // context) are skipped by the guard by design.
            appResourceOwnershipGuard.requireDeviceInTenant(deviceId);
            requireUnboundLocatingDevice(deviceId);
        }
        DeviceGpsQuality quality = qualityRepository.findById(deviceId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "设备暂无定位质量数据: " + deviceId));
        return ResponseEntity.ok(ApiResponse.ok(DeviceQualityDto.from(quality)));
    }

    @GetMapping("/farms/{farmId}/gps-quality")
    public ResponseEntity<ApiResponse<Map<String, Object>>> farmQuality(
            @PathVariable Long farmId) {
        verifyFarmOwnership(farmId);
        Set<Long> deviceIds = installedSignals().stream()
                .filter(signal -> Objects.equals(farmId, signal.farmId()))
                .map(DeviceSignalPort.DeviceSignal::deviceId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<DeviceQualityDto> items = deviceIds.stream()
                .map(qualityRepository::findById)
                .flatMap(Optional::stream)
                .map(DeviceQualityDto::from)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "items", items,
                "total", items.size())));
    }

    private List<DeviceSignalPort.DeviceSignal> installedSignals() {
        return deviceSignalPort.findInstalledDeviceSignals();
    }

    /**
     * Unbound-release gate (spec §3.2 A7): the device must exist (already
     * proven by the tenant guard for tenant-bound callers; re-checked here
     * because platform admins skip that guard), be ACTIVE and belong to the
     * locating whitelist — the same configurable list the binding gate reads
     * ({@code smartlivestock.calibration.locating-device-types}). Anything
     * else keeps the legacy "not installed or missing" answer, so the release
     * never widens what INVENTORY / non-locating / unknown devices reveal.
     */
    private void requireUnboundLocatingDevice(Long deviceId) {
        IoTQueryPort.DeviceLifecycleInfo info = iotQueryPort.findDeviceLifecycleInfo(deviceId)
                .orElseThrow(() -> notInstalled(deviceId));
        boolean active = "ACTIVE".equals(info.status());
        boolean locating = calibrationProperties.getLocatingDeviceTypes().stream()
                .anyMatch(type -> type.name().equals(info.deviceType()));
        if (!active || !locating) {
            throw notInstalled(deviceId);
        }
    }

    private static ApiException notInstalled(Long deviceId) {
        return new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                "设备未安装或不存在: " + deviceId);
    }

    private void verifyFarmOwnership(Long farmId) {
        var farm = identityQueryPort.findFarmById(farmId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "牧场不存在: " + farmId));
        Long currentTenant = TenantContext.getCurrentTenant();
        if (currentTenant != null && !farm.tenantId().equals(currentTenant)) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权访问该牧场");
        }
    }
}
