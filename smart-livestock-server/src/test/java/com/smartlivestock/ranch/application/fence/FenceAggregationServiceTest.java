package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.service.FenceStateClassifier;
import com.smartlivestock.ranch.domain.service.LocalMetricProjection;
import com.smartlivestock.ranch.domain.service.SignedDistanceService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class FenceAggregationServiceTest {

    private static final double LAT = 28.240;
    private static final double LNG = 112.840;
    private static final double SIZE_M = 100;

    private final FenceAggregationService service =
            new FenceAggregationService(new SignedDistanceService(), new FenceStateClassifier());

    // A = home site 1; B = adjacent site 2 (overlaps A); C = distant site 3.
    private final Fence home = squareFence(1L, 1L, LAT, LNG);
    private final Fence adjacent = squareFence(2L, 2L, LAT + 0.0005, LNG);
    private final Fence distant = squareFence(3L, 3L, LAT + 0.0030, LNG);
    private final Map<Long, Fence> boundaries = Map.of(1L, home, 2L, adjacent, 3L, distant);
    private final Set<Long> adjacency = Set.of(2L);

    @Test
    void insideHomeBoundaryIsSafe() {
        var decision = service.evaluate(1L, boundaries, adjacency, point(LAT + 0.0004, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.SAFE);
        assertThat(decision.phase()).isNull();
    }

    @Test
    void outsideHomeInsideAdjacentSiteIsTransfer() {
        var decision = service.evaluate(1L, boundaries, adjacency, point(LAT + 0.0010, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.SITE_TRANSFER);
        assertThat(decision.phase()).isEqualTo(FenceState.JUST_LEFT);
        assertThat(decision.fenceId()).isEqualTo(home.getId());
        assertThat(decision.severity()).isEqualTo(Severity.WARNING);
        assertThat(decision.messageKey()).isEqualTo("alert.fence.siteTransfer");
    }

    @Test
    void outsideHomeInsideDistantSiteIsCrossSiteAnomaly() {
        var decision = service.evaluate(1L, boundaries, adjacency, point(LAT + 0.0034, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.CROSS_SITE_ANOMALY);
        assertThat(decision.phase()).isEqualTo(FenceState.FAR);
        assertThat(decision.severity()).isEqualTo(Severity.CRITICAL);
        assertThat(decision.messageKey()).isEqualTo("alert.fence.crossSite");
    }

    @Test
    void outsideEveryBoundaryIsEscape() {
        var decision = service.evaluate(1L, boundaries, adjacency, point(LAT + 0.010, LNG + 0.010));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.ESCAPE);
        assertThat(decision.phase()).isEqualTo(FenceState.FAR);
        assertThat(decision.severity()).isEqualTo(Severity.CRITICAL);
        assertThat(decision.messageKey()).isEqualTo("alert.fence.escape");
    }

    @Test
    void unassignedInsideBoundaryIsStateOnly() {
        var decision = service.evaluate(null, boundaries, adjacency, point(LAT + 0.0004, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.UNASSIGNED_SITE);
        assertThat(decision.phase()).isNull();
    }

    @Test
    void unassignedOutsideIsWarningAttachedToNearestBoundary() {
        var decision = service.evaluate(null, boundaries, adjacency, point(LAT + 0.010, LNG + 0.010));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.UNASSIGNED_OUTSIDE);
        assertThat(decision.phase()).isEqualTo(FenceState.FAR);
        assertThat(decision.fenceId()).isNotNull();
        assertThat(decision.severity()).isEqualTo(Severity.WARNING);
        assertThat(decision.messageKey()).isEqualTo("alert.fence.unassignedOutside");
    }

    @Test
    void noBoundariesMeansNoAggregate() {
        var decision = service.evaluate(1L, Map.of(), Set.of(), point(LAT + 0.0004, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.NONE);
    }

    @Test
    void homeSiteWithoutBoundaryIsNoAggregate() {
        var decision = service.evaluate(99L, boundaries, adjacency, point(LAT + 0.0004, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.NONE);
    }

    private static Fence squareFence(long id, long siteId, double lat, double lng) {
        double dLat = SIZE_M / LocalMetricProjection.METERS_PER_DEGREE_LAT;
        double dLng = SIZE_M / (LocalMetricProjection.METERS_PER_DEGREE_LAT
                * Math.cos(Math.toRadians(lat)));
        Fence fence = new Fence();
        fence.setId(id);
        fence.setFarmId(1L);
        fence.setSiteId(siteId);
        fence.setFenceType("boundary");
        fence.setVertices(List.of(
                point(lat, lng),
                point(lat, lng + dLng),
                point(lat + dLat, lng + dLng),
                point(lat + dLat, lng)));
        fence.setBufferDistance(50);
        return fence;
    }

    private static GpsCoordinate point(double lat, double lng) {
        return new GpsCoordinate(BigDecimal.valueOf(lat), BigDecimal.valueOf(lng));
    }
}
