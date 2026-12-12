package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.StationaryFeedbackService;
import com.smartlivestock.ranch.application.dto.StationaryCandidateDto;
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
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

/** P5: stationary confirmation candidates and feedback. */
@RestController
@RequestMapping("/api/v1/farms/{farmId}/quality")
@RequiredArgsConstructor
public class QualityFeedbackController {

    private final StationaryFeedbackService stationaryFeedbackService;
    private final IdentityQueryPort identityQueryPort;

    @GetMapping("/stationary-candidates")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<List<StationaryCandidateDto>>> candidates(
            @PathVariable Long farmId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(
                stationaryFeedbackService.candidates(farmId)));
    }

    @PostMapping("/stationary-feedback")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> submit(
            @PathVariable Long farmId,
            @RequestBody Map<String, Object> body) {
        verifyFarmOwnership(farmId);
        Instant start = parseInstant(body.get("windowStart"));
        Instant end = parseInstant(body.get("windowEnd"));
        Long deviceId = body.get("deviceId") instanceof Number n ? n.longValue() : null;
        var feedback = stationaryFeedbackService.submit(
                farmId,
                currentUserId(),
                deviceId,
                start,
                end,
                body.get("verdict") instanceof String s ? s : null,
                body.get("note") instanceof String s ? s : null);
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "id", feedback.getId(),
                "deviceId", feedback.getDeviceId(),
                "verdict", feedback.getVerdict())));
    }

    private Instant parseInstant(Object raw) {
        if (!(raw instanceof String value) || value.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.stationary.feedbackInvalid");
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.stationary.feedbackInvalid");
        }
    }

    private Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getPrincipal() == null) {
            throw new ApiException(ErrorCode.AUTH_INVALID_TOKEN, "auth.unauthenticated");
        }
        return (Long) authentication.getPrincipal();
    }

    private void verifyFarmOwnership(Long farmId) {
        var farm = identityQueryPort.findFarmById(farmId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "error.farm.notFound"));
        Long currentTenant = TenantContext.getCurrentTenant();
        if (currentTenant != null && !farm.tenantId().equals(currentTenant)) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "error.accessDenied");
        }
    }
}
