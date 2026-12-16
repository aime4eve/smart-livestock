package com.smartlivestock.ranch.interfaces.admin;

import com.smartlivestock.ranch.application.dto.DeviceAlertAdminRowDto;
import com.smartlivestock.ranch.application.service.DeviceAlertAdminQueryService;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.shared.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Platform-admin device-alert views (issue #126): cross-tenant listing with
 * status/tenant/farm/device filters plus the per-device history (archived
 * rows included). Deliberately not farm-scoped and not open to B2B admins —
 * aging state (NEEDS_ON_SITE / ARCHIVED) is platform-ops semantics.
 */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('PLATFORM_ADMIN')")
public class DeviceAlertAdminController {

    private final DeviceAlertAdminQueryService queryService;

    /**
     * GET /api/v1/admin/device-alerts
     * Cross-tenant device-alert listing. status = active / needs_on_site /
     * archived / all (default active — the ops to-do view).
     */
    @GetMapping("/device-alerts")
    public ResponseEntity<ApiResponse<Map<String, Object>>> list(
            @RequestParam(defaultValue = "active") String status,
            @RequestParam(required = false) Long deviceId,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long farmId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        requirePlatformAdmin();
        return ResponseEntity.ok(ApiResponse.ok(pageData(
                queryService.list(status, deviceId, tenantId, farmId, page, pageSize),
                page, pageSize)));
    }

    /**
     * GET /api/v1/admin/devices/{deviceId}/device-alerts
     * Full alert history of one device across its lifetime (any farm it was
     * installed on), archived rows included — status defaults to all here.
     */
    @GetMapping("/devices/{deviceId}/device-alerts")
    public ResponseEntity<ApiResponse<Map<String, Object>>> byDevice(
            @PathVariable Long deviceId,
            @RequestParam(defaultValue = "all") String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        requirePlatformAdmin();
        return ResponseEntity.ok(ApiResponse.ok(pageData(
                queryService.list(status, deviceId, null, null, page, pageSize),
                page, pageSize)));
    }

    private Map<String, Object> pageData(AlertRepository.AlertPage<DeviceAlertAdminRowDto> result,
                                         int page, int pageSize) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", result.items());
        data.put("page", page);
        data.put("pageSize", pageSize);
        data.put("total", result.total());
        return data;
    }

    /** Explicit in-body guard: standalone MockMvc does not enforce @PreAuthorize. */
    private static void requirePlatformAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getAuthorities().stream()
                .noneMatch(a -> a.getAuthority().equals("ROLE_PLATFORM_ADMIN"))) {
            throw new AccessDeniedException("platform admin only");
        }
    }
}
