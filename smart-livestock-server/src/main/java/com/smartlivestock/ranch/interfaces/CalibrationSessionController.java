package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.dto.CalibrationSessionDto;
import com.smartlivestock.ranch.application.dto.CreateCalibrationSessionRequest;
import com.smartlivestock.ranch.application.quality.CalibrationSessionService;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.domain.MovementPhysics;
import com.smartlivestock.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Self-service static calibration session API (issue #141, spec §5, Task 7).
 * Farm-scoped route; writes are OWNER/B2B_ADMIN (the anchor is taken on the
 * rancher's phone next to the device). Frame statistics are computed lazily
 * from gps_logs on every read — the consumer pipeline is untouched.
 */
@RestController
@RequestMapping("/api/v1/farms/{farmId}/calibration/sessions")
@RequiredArgsConstructor
public class CalibrationSessionController {

    private final CalibrationSessionService calibrationSessionService;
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

    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<CalibrationSessionDto>> create(
            @PathVariable Long farmId,
            @RequestBody CreateCalibrationSessionRequest request) {
        verifyFarmOwnership(farmId);
        if (request == null || request.deviceId() == null
                || !MovementPhysics.isValidCoordinate(request.anchorLat(), request.anchorLng())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.calibrationSessionFieldsRequired");
        }
        CalibrationSessionDto session = calibrationSessionService.create(
                farmId, request.deviceId(), request.anchorLat(), request.anchorLng(),
                getCurrentUserId());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(session));
    }

    @GetMapping("/{sessionId}")
    public ResponseEntity<ApiResponse<CalibrationSessionDto>> getDetail(
            @PathVariable Long farmId,
            @PathVariable Long sessionId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(
                calibrationSessionService.getDetail(farmId, sessionId)));
    }

    @PostMapping("/{sessionId}/finish")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<CalibrationSessionDto>> finish(
            @PathVariable Long farmId,
            @PathVariable Long sessionId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(
                calibrationSessionService.finish(farmId, sessionId)));
    }

    @PostMapping("/{sessionId}/abandon")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<CalibrationSessionDto>> abandon(
            @PathVariable Long farmId,
            @PathVariable Long sessionId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(
                calibrationSessionService.abandon(farmId, sessionId)));
    }
}
