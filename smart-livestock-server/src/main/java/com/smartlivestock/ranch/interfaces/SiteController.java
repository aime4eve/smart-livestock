package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.SiteApplicationService;
import com.smartlivestock.ranch.application.dto.SiteDetailDto;
import com.smartlivestock.ranch.application.dto.SiteSummaryDto;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.interfaces.support.AppOwnershipGuard;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** P4 site (fence alert area) management endpoints. */
@RestController
@RequestMapping("/api/v1/farms/{farmId}/sites")
@RequiredArgsConstructor
public class SiteController {

    private final SiteApplicationService siteApplicationService;
    private final IdentityQueryPort identityQueryPort;
    private final AppOwnershipGuard appOwnershipGuard;

    private void verifyFarmOwnership(Long farmId) {
        var farm = identityQueryPort.findFarmById(farmId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "牧场不存在: " + farmId));
        Long currentTenant = TenantContext.getCurrentTenant();
        if (currentTenant != null && !farm.tenantId().equals(currentTenant)) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权访问该牧场");
        }
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<List<SiteSummaryDto>>> listSites(@PathVariable Long farmId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(siteApplicationService.listSites(farmId)));
    }

    @GetMapping("/{siteId}")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<SiteDetailDto>> getSite(@PathVariable Long farmId,
                                                              @PathVariable Long siteId) {
        verifyFarmOwnership(farmId);
        appOwnershipGuard.requireSiteInFarm(siteId, farmId);
        return ResponseEntity.ok(ApiResponse.ok(siteApplicationService.getSite(farmId, siteId)));
    }

    @PutMapping("/{siteId}")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<SiteDetailDto>> renameSite(@PathVariable Long farmId,
                                                                 @PathVariable Long siteId,
                                                                 @RequestBody Map<String, Object> body) {
        verifyFarmOwnership(farmId);
        appOwnershipGuard.requireSiteInFarm(siteId, farmId);
        String name = body.get("name") instanceof String s ? s : null;
        return ResponseEntity.ok(ApiResponse.ok(
                siteApplicationService.renameSite(farmId, siteId, name)));
    }
}
