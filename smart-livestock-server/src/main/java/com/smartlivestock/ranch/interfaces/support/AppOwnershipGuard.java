package com.smartlivestock.ranch.interfaces.support;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.Site;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * App-side resource-in-farm checks (GitLab #60 batch 1), the JWT-counterpart
 * of the Open API {@code OpenOwnershipGuard} (NIX-333): the farm-scope
 * interceptor only proves the path farm belongs to the tenant, so a second
 * resource id in the path can address another tenant's row. These guards
 * prove the addressed resource belongs to the path farm; cross-farm and
 * unknown ids both answer 404 so the response never reveals that the id
 * exists elsewhere.
 *
 * <p>Platform admins with a directly-issued token carry no tenant
 * ({@code TenantContext.getCurrentTenant() == null}) and are skipped by
 * design — the same semantics the controllers' {@code verifyFarmOwnership}
 * helpers already use. Switched-context tokens carry the target tenant and
 * are validated like any other user.</p>
 */
@Component
@RequiredArgsConstructor
public class AppOwnershipGuard {

    private final LivestockRepository livestockRepository;
    private final FenceRepository fenceRepository;
    private final AlertRepository alertRepository;
    private final SiteRepository siteRepository;

    /**
     * Proves {@code livestockId} belongs to {@code farmId}; 404 otherwise.
     * Skipped entirely when the current tenant is empty (platform admin).
     */
    public void requireLivestockInFarm(Long livestockId, Long farmId) {
        if (TenantContext.getCurrentTenant() == null) {
            return;
        }
        Livestock livestock = livestockRepository.findById(livestockId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "牲畜不存在: " + livestockId));
        if (!farmId.equals(livestock.getFarmId())) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                    "牲畜不存在: " + livestockId);
        }
    }

    /**
     * Proves {@code siteId} belongs to {@code farmId}; 404 otherwise.
     * Skipped entirely when the current tenant is empty (platform admin).
     */
    public void requireSiteInFarm(Long siteId, Long farmId) {
        if (TenantContext.getCurrentTenant() == null) {
            return;
        }
        Site site = siteRepository.findById(siteId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "围栏预警区域不存在: " + siteId));
        if (!farmId.equals(site.getFarmId())) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                    "围栏预警区域不存在: " + siteId);
        }
    }

    /**
     * Proves {@code fenceId} belongs to {@code farmId}; 404 otherwise.
     * Skipped entirely when the current tenant is empty (platform admin).
     */
    public void requireFenceInFarm(Long fenceId, Long farmId) {
        if (TenantContext.getCurrentTenant() == null) {
            return;
        }
        Fence fence = fenceRepository.findById(fenceId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "围栏不存在: " + fenceId));
        if (!farmId.equals(fence.getFarmId())) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                    "围栏不存在: " + fenceId);
        }
    }

    /**
     * Proves {@code alertId} belongs to {@code farmId}; 404 otherwise.
     * Skipped entirely when the current tenant is empty (platform admin).
     */
    public void requireAlertInFarm(Long alertId, Long farmId) {
        if (TenantContext.getCurrentTenant() == null) {
            return;
        }
        Alert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "告警不存在: " + alertId));
        if (!farmId.equals(alert.getFarmId())) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                    "告警不存在: " + alertId);
        }
    }
}
