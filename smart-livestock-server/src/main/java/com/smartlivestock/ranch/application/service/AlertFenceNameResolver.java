package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Issue #154: resolves the fence display name shown in the alert detail
 * sheet ("所在围栏"). Resolution order:
 * <ol>
 *   <li>the alert's own fence, by id;</li>
 *   <li>else the safety-boundary fence of the site the alert's livestock
 *       belongs to (same farm, fenceType "boundary", siteId matching the
 *       livestock's site);</li>
 *   <li>else null — the alert is not inside any fence (e.g. pure device
 *       alerts) and the client shows "-".</li>
 * </ol>
 */
@Component
@RequiredArgsConstructor
public class AlertFenceNameResolver {

    /** Safety-boundary fences of a site carry this fenceType. */
    private static final String BOUNDARY_FENCE_TYPE = "boundary";

    private final FenceRepository fenceRepository;
    private final LivestockRepository livestockRepository;

    /** Returns the fence display name for the alert, or null when unresolvable. */
    public String resolve(Alert alert) {
        if (alert == null) {
            return null;
        }
        if (alert.getFenceId() != null) {
            String directName = fenceRepository.findById(alert.getFenceId())
                    .map(Fence::getName)
                    .orElse(null);
            if (directName != null) {
                return directName;
            }
            // Fence row missing (deleted / dangling id): fall through to the
            // livestock's site boundary instead of returning "-".
        }
        return siteBoundaryName(alert);
    }

    /** Step 2: boundary fence of the livestock's site, farm-scoped lookup. */
    private String siteBoundaryName(Alert alert) {
        if (alert.getLivestockId() == null || alert.getFarmId() == null) {
            return null;
        }
        Long siteId = livestockRepository.findById(alert.getLivestockId())
                .map(Livestock::getSiteId)
                .orElse(null);
        if (siteId == null) {
            return null;
        }
        return fenceRepository.findByFarmId(alert.getFarmId()).stream()
                .filter(fence -> BOUNDARY_FENCE_TYPE.equals(fence.getFenceType()))
                .filter(fence -> siteId.equals(fence.getSiteId()))
                .map(Fence::getName)
                .findFirst()
                .orElse(null);
    }
}
