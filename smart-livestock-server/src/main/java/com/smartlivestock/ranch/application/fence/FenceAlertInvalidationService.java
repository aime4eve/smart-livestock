package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.application.service.AlertSuppressionService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceStateClassifier;
import com.smartlivestock.ranch.domain.service.SignedDistanceService;
import com.smartlivestock.ranch.domain.service.SmallFenceEvaluator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Issue #78 §4.9: a geometry change must recompute with the animal's current
 * credible position and resolve only the rows that no longer hold. Resolving
 * everything (the first implementation) left valid zone rows dead because the
 * stateless engine sees {@code from == to} on the next fix (P2 review H2).
 *
 * <p>Aggregate rows are always resolved here: {@code applyAggregate} runs on
 * every fix and re-creates the still-valid scenario as a new row.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FenceAlertInvalidationService {

    private final AlertRepository alertRepository;
    private final LivestockRepository livestockRepository;
    private final SignedDistanceService signedDistanceService;
    private final FenceStateClassifier classifier;
    private final FenceAlertLifecycleService lifecycleService;
    /** Task 4: the fence/livestock change also releases its suppressions. */
    private final AlertSuppressionService suppressionService;

    /** Resolves the ACTIVE rows of the fence that the new geometry invalidates. */
    @Transactional
    public int invalidateGeometry(Fence fence) {
        // Cleared at METHOD level on purpose: this service iterates ACTIVE rows
        // only, so a fully-dismissed fence would leave the loop empty and the
        // suppressions would never clear if this hung off the per-row resolve.
        suppressionService.clearFenceScopes(fence.getId(),
                AlertSuppressionService.REASON_FENCE_CHANGED);
        int resolved = 0;
        for (Alert alert : alertRepository.findByFenceIdAndStatus(
                fence.getId(), AlertStatus.ACTIVE)) {
            if (!stillHolds(fence, alert)) {
                lifecycleService.resolveWithReason(alert, "GEOMETRY_CHANGED");
                resolved++;
            }
        }
        if (resolved > 0) {
            log.info("Geometry change on fence [{}] resolved {} stale alert(s)",
                    fence.getId(), resolved);
        }
        return resolved;
    }

    /** P4: home-site change resolves the animal's ACTIVE fence rows as SITE_CHANGED. */
    @Transactional
    public int invalidateLivestockSiteChange(Long livestockId) {
        // Method-level clear (see invalidateGeometry): the row loop below may
        // be empty when every row was dismissed, the suppressions must go.
        suppressionService.clearLivestockFenceScopes(livestockId,
                AlertSuppressionService.REASON_LIVESTOCK_SITE_CHANGED);
        int resolved = 0;
        for (Alert alert : alertRepository.findActiveFenceAlerts(livestockId)) {
            lifecycleService.resolveWithReason(alert, "SITE_CHANGED");
            resolved++;
        }
        return resolved;
    }

    /** Resolves every ACTIVE row of the fence with an explicit reason. */
    @Transactional
    public int resolveAll(Long fenceId, String resolvedType) {
        suppressionService.clearFenceScopes(fenceId,
                AlertSuppressionService.REASON_FENCE_CHANGED);
        int resolved = 0;
        for (Alert alert : alertRepository.findByFenceIdAndStatus(fenceId, AlertStatus.ACTIVE)) {
            lifecycleService.resolveWithReason(alert, resolvedType);
            resolved++;
        }
        return resolved;
    }

    private boolean stillHolds(Fence fence, Alert alert) {
        // Only boundary fences carry aggregate keys; a zone FAR row shares
        // alert.fence.escape but is a zone episode and must be compared by
        // phase like any other zone row (incremental review N2).
        if (isBoundary(fence) && FenceAlertKeys.isAggregate(alert.getMessageKey())) {
            return false;
        }
        if (alert.getPhase() == null || alert.getLivestockId() == null) {
            return false;
        }
        Livestock livestock = livestockRepository.findById(alert.getLivestockId()).orElse(null);
        if (livestock == null || livestock.getLastLatitude() == null
                || livestock.getLastLongitude() == null) {
            return false;
        }
        FenceState current = stateAt(fence, new GpsCoordinate(
                livestock.getLastLatitude(), livestock.getLastLongitude()));
        return current != null && current != FenceState.SAFE
                && current.name().equals(alert.getPhase());
    }

    private static boolean isBoundary(Fence fence) {
        return "boundary".equals(fence.getFenceType());
    }

    private FenceState stateAt(Fence fence, GpsCoordinate point) {
        if (fence.getBufferDistance() <= 0) {
            return FenceState.SAFE;
        }
        SignedDistanceService.FenceDistance distance = signedDistanceService.evaluate(fence, point);
        if (!distance.valid()) {
            return null;
        }
        if (distance.inside() && SmallFenceEvaluator.evaluateStatic(fence).small()) {
            return FenceState.SAFE;
        }
        return classifier.classify(distance.signedDistance(), fence.getBufferDistance());
    }
}
