package com.smartlivestock.iot.interfaces.admin;

import com.smartlivestock.identity.domain.model.AuditLog;
import com.smartlivestock.identity.domain.repository.AuditLogRepository;
import com.smartlivestock.iot.application.InstallationApplicationService;
import com.smartlivestock.iot.application.command.InstallDeviceCommand;
import com.smartlivestock.iot.application.dto.InstallationDto;
import com.smartlivestock.iot.interfaces.support.AppResourceOwnershipGuard;
import com.smartlivestock.ranch.interfaces.support.AppOwnershipGuard;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * OQ8 admin force-bind channel (lifecycle plan 2026-12-19 Task 6, review
 * ISS-01, spec §1.7): reuses the W1 install path with ONLY the calibration
 * gate skipped — device existence, ACTIVE state, no-active-install and
 * same-type conflict checks all still run (the T2 review pinned this
 * reading of "仅豁免标定项"). A forced bind does not fabricate a valid
 * calibration (calibrationStatus stays MISSING/EXPIRED); the trust start
 * lands as with any bind (spec §2.1 writer 1).
 *
 * <p>Guard and audit per review P2-4 + S7: class-level
 * {@code @PreAuthorize("hasRole('PLATFORM_ADMIN')")} (NOT B2B_ADMIN) plus
 * the in-body re-check so standalone MockMvc can assert 403; operator and
 * reason are mandatory audit fields (missing either = 400) and every force
 * is written to the audit log. The ownership guards run too — under a
 * directly-issued platform-admin token (no tenant context) they are
 * skipped by design, under a switched-context token they still verify
 * device-in-tenant / livestock-in-farm. No tenant-level grants today; if
 * granted later, the in-body ownership validation must stop being
 * skippable.</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin/farms/{farmId}/installations")
@RequiredArgsConstructor
@PreAuthorize("hasRole('PLATFORM_ADMIN')")
public class InstallationAdminController {

    private final InstallationApplicationService installationApplicationService;
    private final AppResourceOwnershipGuard appResourceOwnershipGuard;
    private final AppOwnershipGuard appOwnershipGuard;
    private final AuditLogRepository auditLogRepository;

    /**
     * POST /api/v1/admin/farms/{farmId}/installations/force
     * body: {"deviceId": ..., "livestockId": ..., "operator": "...",
     *        "reason": "..."}
     * Forces the bind past the calibration gate only; 201 with the
     * installation like the regular W1 endpoint.
     */
    @PostMapping("/force")
    public ResponseEntity<ApiResponse<InstallationDto>> forceInstall(
            @PathVariable Long farmId,
            @RequestBody Map<String, Object> body) {
        requirePlatformAdmin();
        Long deviceId = toLong(body.get("deviceId"));
        Long livestockId = toLong(body.get("livestockId"));
        String operator = text(body.get("operator"));
        String reason = text(body.get("reason"));
        // Review S7: operator AND reason are mandatory audit fields (400).
        if (deviceId == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "deviceId 不能为空");
        }
        if (livestockId == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "livestockId 不能为空");
        }
        if (operator == null || operator.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.operatorRequired");
        }
        if (reason == null || reason.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.reasonRequired");
        }
        // Same ownership guards as W1 (device in tenant / livestock in path
        // farm); platform admins without tenant context skip them by design.
        appResourceOwnershipGuard.requireDeviceInTenant(deviceId);
        appOwnershipGuard.requireLivestockInFarm(livestockId, farmId);

        Long operatorId = currentUserId();
        InstallationDto installation = installationApplicationService.install(
                new InstallDeviceCommand(deviceId, livestockId, operatorId), true);
        auditForce(farmId, deviceId, livestockId, installation.id(), operator, reason, operatorId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(installation));
    }

    /** Review S7 audit trail; failure is logged, never propagated. */
    private void auditForce(Long farmId, Long deviceId, Long livestockId, Long installationId,
                            String operator, String reason, Long operatorId) {
        try {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("farmId", farmId);
            details.put("deviceId", deviceId);
            details.put("livestockId", livestockId);
            details.put("installationId", installationId);
            details.put("operator", operator);
            details.put("reason", reason);
            auditLogRepository.save(new AuditLog(
                    UUID.randomUUID().toString(),
                    "INSTALLATION_FORCED",
                    null,
                    operatorId,
                    "INSTALLATION_FORCED",
                    details,
                    Instant.now(),
                    farmId,
                    "PLATFORM_ADMIN"));
        } catch (Exception e) {
            log.error("Failed to audit forced installation (farm {}, device {}, livestock {})",
                    farmId, deviceId, livestockId, e);
        }
    }

    /** Explicit in-body guard: standalone MockMvc does not enforce @PreAuthorize. */
    private static void requirePlatformAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getAuthorities().stream()
                .noneMatch(a -> a.getAuthority().equals("ROLE_PLATFORM_ADMIN"))) {
            throw new AccessDeniedException("platform admin only");
        }
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Long userId) {
            return userId;
        }
        return null;
    }

    private static String text(Object raw) {
        return raw == null ? null : raw.toString();
    }

    private Long toLong(Object value) {
        if (value == null) return null;
        if (value instanceof Long l) return l;
        if (value instanceof Number n) return n.longValue();
        return Long.valueOf(value.toString());
    }
}
