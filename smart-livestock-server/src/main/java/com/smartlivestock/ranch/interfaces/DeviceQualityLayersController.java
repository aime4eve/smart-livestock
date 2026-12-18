package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.dto.QualityLayersDto;
import com.smartlivestock.ranch.application.quality.QualityLayersService;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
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

/**
 * Three-layer quality display API (issue #141, spec §4, Task 10).
 * Farm-scoped route; reads carry no role restriction (same GET style as
 * the Task 7 session detail). Deliberately a standalone controller — the
 * existing {@code DeviceQualityController} endpoints
 * ({@code /devices/{id}/gps-quality}, {@code /farms/{id}/gps-quality})
 * serve different surfaces and are not merged or refactored here.
 */
@RestController
@RequestMapping("/api/v1/farms/{farmId}/devices")
@RequiredArgsConstructor
public class DeviceQualityLayersController {

    private final QualityLayersService qualityLayersService;
    private final IdentityQueryPort identityQueryPort;

    private void verifyFarmOwnership(Long farmId) {
        var farm = identityQueryPort.findFarmById(farmId)
                .orElseThrow(() -> new ApiException(
                        ErrorCode.RESOURCE_NOT_FOUND, "error.farm.notFound"));
        Long currentTenant = TenantContext.getCurrentTenant();
        if (currentTenant != null && !farm.tenantId().equals(currentTenant)) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权访问该牧场");
        }
    }

    @GetMapping("/{deviceId}/quality")
    public ResponseEntity<ApiResponse<QualityLayersDto>> quality(
            @PathVariable Long farmId,
            @PathVariable Long deviceId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(qualityLayersService.get(farmId, deviceId)));
    }
}
