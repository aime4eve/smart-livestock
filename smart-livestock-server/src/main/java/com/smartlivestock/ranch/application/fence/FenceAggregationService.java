package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.service.FenceAreaCalculator;
import com.smartlivestock.ranch.domain.service.FenceStateClassifier;
import com.smartlivestock.ranch.domain.service.SignedDistanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * Issue #78 §4.5: site-level aggregation. Each boundary is an independent
 * safety envelope; the animal's home site decides "safe". A fix outside the
 * home boundary but inside an adjacent site is a transfer, inside a
 * non-adjacent site is an anomaly, and outside every boundary is an escape.
 *
 * <p>A home site without an active boundary (or a farm with no boundary) is
 * NONE: the zone three-level logic still runs, but no SITE_TRANSFER /
 * CROSS_SITE / ESCAPE / UNASSIGNED_* alert is raised (N2/R1).</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FenceAggregationService {

    public enum Scenario {
        NONE, SAFE, SITE_TRANSFER, CROSS_SITE_ANOMALY, ESCAPE,
        UNASSIGNED_SITE, UNASSIGNED_OUTSIDE
    }

    /**
     * @param phase      JUST_LEFT or FAR for aggregate alerts; null for
     *                   SAFE / NONE / UNASSIGNED_SITE
     * @param fenceId    home boundary (or the nearest boundary for
     *                   UNASSIGNED_OUTSIDE); null when no alert
     * @param severity   WARNING for SITE_TRANSFER / UNASSIGNED_OUTSIDE,
     *                   CRITICAL for CROSS_SITE_ANOMALY / ESCAPE
     * @param messageKey alert message key; null when no alert
     */
    public record AggregateDecision(Scenario scenario, FenceState phase, Long fenceId,
                                    Severity severity, String messageKey) {
        static AggregateDecision none() {
            return new AggregateDecision(Scenario.NONE, null, null, Severity.INFO, null);
        }

        static AggregateDecision safe() {
            return new AggregateDecision(Scenario.SAFE, null, null, Severity.INFO, null);
        }
    }

    private final SignedDistanceService signedDistanceService;
    private final FenceStateClassifier classifier;

    public AggregateDecision evaluate(Long homeSiteId,
                                      Map<Long, Fence> boundariesBySite,
                                      Set<Long> adjacentSiteIds,
                                      GpsCoordinate position) {
        if (boundariesBySite == null || boundariesBySite.isEmpty()) {
            return AggregateDecision.none();
        }

        if (homeSiteId != null) {
            Fence home = boundariesBySite.get(homeSiteId);
            if (home == null) {
                // Home site has no active boundary: zone-only (N2).
                return AggregateDecision.none();
            }
            SignedDistanceService.FenceDistance homeDistance =
                    signedDistanceService.evaluate(home, position);
            if (homeDistance.valid() && homeDistance.inside()) {
                return AggregateDecision.safe();
            }
            FenceState phase = phase(home, homeDistance);
            Containment current = containing(position, boundariesBySite, homeSiteId);
            if (current == null) {
                return new AggregateDecision(Scenario.ESCAPE, phase, home.getId(),
                        Severity.CRITICAL, "alert.fence.escape");
            }
            if (adjacentSiteIds != null && adjacentSiteIds.contains(current.siteId())) {
                return new AggregateDecision(Scenario.SITE_TRANSFER, phase, home.getId(),
                        Severity.WARNING, "alert.fence.siteTransfer");
            }
            return new AggregateDecision(Scenario.CROSS_SITE_ANOMALY, phase, home.getId(),
                    Severity.CRITICAL, "alert.fence.crossSite");
        }

        // Unassigned animal: state only when inside a boundary; a warning when
        // outside every boundary (only possible because the farm has one).
        if (containing(position, boundariesBySite, null) != null) {
            return new AggregateDecision(Scenario.UNASSIGNED_SITE, null, null,
                    Severity.INFO, null);
        }
        Nearest nearest = nearest(position, boundariesBySite);
        if (nearest == null) {
            return AggregateDecision.none();
        }
        return new AggregateDecision(Scenario.UNASSIGNED_OUTSIDE, FenceState.FAR,
                nearest.fence().getId(), Severity.WARNING, "alert.fence.unassignedOutside");
    }

    private FenceState phase(Fence home, SignedDistanceService.FenceDistance distance) {
        if (!distance.valid()) {
            return FenceState.FAR;
        }
        FenceState state = classifier.classify(distance.signedDistance(), home.getBufferDistance());
        return state == FenceState.SAFE ? FenceState.FAR : state;
    }

    /** Smallest containing boundary (most specific) excluding the home site. */
    private Containment containing(GpsCoordinate position, Map<Long, Fence> boundaries,
                                   Long excludeSiteId) {
        Containment best = null;
        for (Map.Entry<Long, Fence> entry : boundaries.entrySet()) {
            if (excludeSiteId != null && excludeSiteId.equals(entry.getKey())) {
                continue;
            }
            Fence fence = entry.getValue();
            SignedDistanceService.FenceDistance distance =
                    signedDistanceService.evaluate(fence, position);
            if (!distance.valid() || !distance.inside()) {
                continue;
            }
            double area = FenceAreaCalculator.areaM2(fence.getVertices());
            if (best == null || area < best.area()) {
                best = new Containment(entry.getKey(), fence, area);
            }
        }
        return best;
    }

    private Nearest nearest(GpsCoordinate position, Map<Long, Fence> boundaries) {
        Nearest best = null;
        for (Fence fence : boundaries.values()) {
            SignedDistanceService.FenceDistance distance =
                    signedDistanceService.evaluate(fence, position);
            if (!distance.valid()) {
                continue;
            }
            double absolute = Math.abs(distance.signedDistance());
            if (best == null || absolute < best.distance()) {
                best = new Nearest(fence, absolute);
            }
        }
        return best;
    }

    private record Containment(Long siteId, Fence fence, double area) {
    }

    private record Nearest(Fence fence, double distance) {
    }
}
