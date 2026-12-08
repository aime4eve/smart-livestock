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

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Issue #78 §4.5: site-level aggregation. Each boundary is an independent
 * safety envelope; the animal's home site decides "safe". A fix outside the
 * home boundary but inside an adjacent site is a transfer, inside a
 * non-adjacent site is an anomaly, and outside every boundary is an escape.
 *
 * <p><b>Input contract (T9):</b> {@code boundariesBySite} must contain only
 * ACTIVE boundary fences, keyed by {@code fence.siteId}, with non-null values;
 * {@code adjacentSiteIds} must contain ACTIVE adjacency pairs and null is
 * treated as empty. The service defensively filters disabled / non-boundary /
 * null entries. {@code position} must not be null.</p>
 *
 * <p><b>Output (T9):</b> {@code phase} is JUST_LEFT / FAR for aggregate alerts;
 * T9 maps phase to AlertType (JUST_LEFT -> FENCE_APPROACH, FAR ->
 * FENCE_BREACH). {@code targetSiteId} is the containing site for transfers /
 * anomalies / UNASSIGNED_SITE; {@code ambiguousSite} is true when several
 * boundaries contain the fix (spec §4.5.3).</p>
 *
 * <p>A home boundary that is invalid (bad ring / self-intersecting) returns
 * NONE and logs a warning: it must not turn into an ESCAPE CRITICAL storm
 * (T6 review H1). A home site without an active boundary is also NONE
 * (zone-only, spec §4.5.4 / N2 / R1).</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FenceAggregationService {

    public enum Scenario {
        NONE, SAFE, SITE_TRANSFER, CROSS_SITE_ANOMALY, ESCAPE,
        UNASSIGNED_SITE, UNASSIGNED_OUTSIDE
    }

    public record AggregateDecision(Scenario scenario,
                                    FenceState phase,
                                    Long fenceId,
                                    Long targetSiteId,
                                    Severity severity,
                                    String messageKey,
                                    boolean ambiguousSite) {
        static AggregateDecision none() {
            return new AggregateDecision(Scenario.NONE, null, null, null, Severity.INFO, null, false);
        }

        static AggregateDecision safe() {
            return new AggregateDecision(Scenario.SAFE, null, null, null, Severity.INFO, null, false);
        }
    }

    private final SignedDistanceService signedDistanceService;
    private final FenceStateClassifier classifier;

    public AggregateDecision evaluate(Long homeSiteId,
                                      Map<Long, Fence> boundariesBySite,
                                      Set<Long> adjacentSiteIds,
                                      GpsCoordinate position) {
        if (position == null) {
            throw new IllegalArgumentException("position must not be null");
        }
        Map<Long, Fence> active = activeBoundaries(boundariesBySite);
        if (active.isEmpty()) {
            return AggregateDecision.none();
        }

        if (homeSiteId != null) {
            Fence home = active.get(homeSiteId);
            if (home == null) {
                // Home site has no usable active boundary: zone-only (N2).
                return AggregateDecision.none();
            }
            SignedDistanceService.FenceDistance homeDistance =
                    signedDistanceService.evaluate(home, position);
            if (!homeDistance.valid()) {
                log.warn("Home boundary {} of site {} is invalid; zone-only",
                        home.getId(), homeSiteId);
                return AggregateDecision.none();
            }
            if (homeDistance.inside()) {
                return AggregateDecision.safe();
            }
            FenceState phase = classifier.classify(
                    homeDistance.signedDistance(), home.getBufferDistance());

            Containment current = containing(position, active, homeSiteId);
            if (current == null) {
                return new AggregateDecision(Scenario.ESCAPE, phase, home.getId(), null,
                        Severity.CRITICAL, "alert.fence.escape", false);
            }
            boolean adjacent = adjacentSiteIds != null && adjacentSiteIds.contains(current.siteId());
            return new AggregateDecision(
                    adjacent ? Scenario.SITE_TRANSFER : Scenario.CROSS_SITE_ANOMALY,
                    phase, home.getId(), current.siteId(),
                    adjacent ? Severity.WARNING : Severity.CRITICAL,
                    adjacent ? "alert.fence.siteTransfer" : "alert.fence.crossSite",
                    current.ambiguous());
        }

        Containment containing = containing(position, active, null);
        if (containing != null) {
            return new AggregateDecision(Scenario.UNASSIGNED_SITE, null, null,
                    containing.siteId(), Severity.INFO, null, containing.ambiguous());
        }
        Nearest nearest = nearest(position, active);
        if (nearest == null) {
            return AggregateDecision.none();
        }
        return new AggregateDecision(Scenario.UNASSIGNED_OUTSIDE, FenceState.FAR,
                nearest.fence().getId(), null, Severity.WARNING,
                "alert.fence.unassignedOutside", false);
    }

    /** Only ACTIVE boundary fences keyed by their own site id (T6 review M1). */
    private Map<Long, Fence> activeBoundaries(Map<Long, Fence> boundariesBySite) {
        if (boundariesBySite == null || boundariesBySite.isEmpty()) {
            return Map.of();
        }
        Map<Long, Fence> active = new HashMap<>();
        for (Map.Entry<Long, Fence> entry : boundariesBySite.entrySet()) {
            Long siteId = entry.getKey();
            Fence fence = entry.getValue();
            if (siteId == null) {
                log.warn("Skipping null site id in boundariesBySite");
                continue;
            }
            if (fence == null) {
                log.warn("Skipping null boundary for site {}", siteId);
                continue;
            }
            if (!fence.isActive() || !"boundary".equals(fence.getFenceType())) {
                continue;
            }
            if (!siteId.equals(fence.getSiteId())) {
                log.warn("Skipping boundary {} whose siteId {} does not match key {}",
                        fence.getId(), fence.getSiteId(), siteId);
                continue;
            }
            active.put(siteId, fence);
        }
        return active;
    }

    /**
     * Smallest containing boundary (most specific), then nearest boundary,
     * then lowest site id. Tracks whether more than one boundary contains
     * the fix (spec §4.5.3 ambiguousSite).
     */
    private Containment containing(GpsCoordinate position, Map<Long, Fence> boundaries,
                                   Long excludeSiteId) {
        Containment best = null;
        int count = 0;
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
            count++;
            Containment candidate = new Containment(
                    entry.getKey(), fence,
                    FenceAreaCalculator.areaM2(fence.getVertices()),
                    Math.abs(distance.signedDistance()), false);
            if (best == null || better(candidate, best)) {
                best = candidate;
            }
        }
        if (best == null) {
            return null;
        }
        return new Containment(best.siteId(), best.fence(), best.area(),
                best.distance(), count > 1);
    }

    private boolean better(Containment candidate, Containment current) {
        if (Math.abs(candidate.area() - current.area()) > 1e-6) {
            return candidate.area() < current.area();
        }
        if (Math.abs(candidate.distance() - current.distance()) > 1e-6) {
            return candidate.distance() < current.distance();
        }
        return candidate.siteId() < current.siteId();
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

    private record Containment(Long siteId, Fence fence, double area,
                               double distance, boolean ambiguous) {
    }

    private record Nearest(Fence fence, double distance) {
    }
}
