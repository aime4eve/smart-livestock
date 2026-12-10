package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.dto.DeviceQualityDto;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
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
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class DeviceQualityController {

    private final DeviceGpsQualityRepository qualityRepository;
    private final DeviceSignalPort deviceSignalPort;
    private final IdentityQueryPort identityQueryPort;

    @GetMapping("/devices/{deviceId}/gps-quality")
    public ResponseEntity<ApiResponse<DeviceQualityDto>> deviceQuality(
            @PathVariable Long deviceId) {
        DeviceSignalPort.DeviceSignal signal = installedSignals().stream()
                .filter(candidate -> deviceId.equals(candidate.deviceId()))
                .findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "设备未安装或不存在: " + deviceId));
        verifyFarmOwnership(signal.farmId());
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
