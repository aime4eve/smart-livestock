package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.dto.SaveThresholdOverrideRequest;
import com.smartlivestock.ranch.application.dto.ThresholdOverrideStatus;
import com.smartlivestock.ranch.application.quality.ThresholdOverrideService;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rancher threshold-override API (issue #141, spec §4 B4, Task 8).
 * Farm-scoped route; writes are OWNER/B2B_ADMIN. PUT validates against the
 * guardrail [0.5 × E_static, 2 × E_static] server-side (400
 * {@code error.thresholdOutOfGuardrail} outside); DELETE clears back to pure
 * E_static. The read side (GET with {@code overrideValid}) ships with the
 * Task 10 quality endpoint and reuses {@link ThresholdOverrideService}.
 */
@RestController
@RequestMapping("/api/v1/farms/{farmId}/devices/{deviceId}/threshold-override")
@RequiredArgsConstructor
public class ThresholdOverrideController {

    private final ThresholdOverrideService thresholdOverrideService;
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

    private Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getPrincipal() == null) {
            throw new ApiException(ErrorCode.AUTH_INVALID_TOKEN, "未认证");
        }
        return (Long) authentication.getPrincipal();
    }

    @PutMapping
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<ThresholdOverrideStatus>> put(
            @PathVariable Long farmId,
            @PathVariable Long deviceId,
            @RequestBody SaveThresholdOverrideRequest request) {
        verifyFarmOwnership(farmId);
        if (request == null || request.meters() == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.thresholdFieldsRequired");
        }
        return ResponseEntity.ok(ApiResponse.ok(
                thresholdOverrideService.put(
                        farmId, deviceId, request.meters(), getCurrentUserId())));
    }

    @DeleteMapping
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<ThresholdOverrideStatus>> delete(
            @PathVariable Long farmId,
            @PathVariable Long deviceId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(
                thresholdOverrideService.delete(farmId, deviceId)));
    }
}
