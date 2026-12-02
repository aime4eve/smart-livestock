package com.smartlivestock.identity.interfaces.admin;

import com.smartlivestock.identity.infrastructure.persistence.SpringDataFarmRepository;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataTenantRepository;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataUserRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Admin Dashboard — 1 endpoint.
 * Platform overview with summary + trends. Trends return empty array until Phase 2b.
 */
@RestController
@RequestMapping("/api/v1/admin/dashboard")
@RequiredArgsConstructor
@PreAuthorize("hasRole('PLATFORM_ADMIN')")
public class DashboardAdminController {

    private final SpringDataTenantRepository springDataTenantRepository;
    private final SpringDataFarmRepository springDataFarmRepository;
    private final SpringDataUserRepository springDataUserRepository;
    private final com.smartlivestock.iot.application.DeviceApplicationService deviceApplicationService;
    private final com.smartlivestock.ranch.application.AlertApplicationService alertApplicationService;

    /**
     * GET /api/v1/admin/dashboard
     * Platform overview with summary + trends.
     * Trends return empty array until Phase 2b.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDashboard() {

        long tenantCount = springDataTenantRepository.count();
        long farmCount = springDataFarmRepository.count();
        long userCount = springDataUserRepository.count();
        // NIX-202: real cross-context counts instead of hardcoded zeros —
        // deviceCount is the non-deleted fleet, activeAlertCount the
        // platform-wide ACTIVE alerts.
        long deviceCount = deviceApplicationService.countAll();
        long activeAlertCount = alertApplicationService.countByStatus(
                com.smartlivestock.ranch.domain.model.AlertStatus.ACTIVE);

        Map<String, Object> summary = Map.of(
                "tenantCount", tenantCount,
                "farmCount", farmCount,
                "userCount", userCount,
                "deviceCount", deviceCount,
                "activeAlertCount", activeAlertCount
        );

        // Trends: empty until Phase 2b (Health time-series data)
        List<Map<String, Object>> trends = List.of();

        Map<String, Object> data = Map.of(
                "summary", summary,
                "trends", trends
        );
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

}
