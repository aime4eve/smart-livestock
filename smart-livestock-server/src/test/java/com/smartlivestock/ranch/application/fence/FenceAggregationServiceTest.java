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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
        assertThat(decision.targetSiteId()).isNull();
    }

    @Test
    void outsideHomeInsideAdjacentSiteIsTransfer() {
        var decision = service.evaluate(1L, boundaries, adjacency, point(LAT + 0.0010, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.SITE_TRANSFER);
        assertThat(decision.phase()).isEqualTo(FenceState.JUST_LEFT);
        assertThat(decision.fenceId()).isEqualTo(home.getId());
        assertThat(decision.targetSiteId()).isEqualTo(2L);
        assertThat(decision.severity()).isEqualTo(Severity.WARNING);
        assertThat(decision.messageKey()).isEqualTo("alert.fence.siteTransfer");
        assertThat(decision.ambiguousSite()).isFalse();
    }

    @Test
    void outsideHomeInsideDistantSiteIsCrossSiteAnomaly() {
        var decision = service.evaluate(1L, boundaries, adjacency, point(LAT + 0.0034, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.CROSS_SITE_ANOMALY);
        assertThat(decision.phase()).isEqualTo(FenceState.FAR);
        assertThat(decision.targetSiteId()).isEqualTo(3L);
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
    void escapeKeepsJustLeftPhaseWhenCloselyOutside() {
        var decision = service.evaluate(1L, Map.of(1L, home), Set.of(),
                point(LAT + 0.0010, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.ESCAPE);
        assertThat(decision.phase()).isEqualTo(FenceState.JUST_LEFT);
        assertThat(decision.severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test
    void transferKeepsFarPhaseWhenBeyondBand() {
        var decision = service.evaluate(1L, boundaries, adjacency, point(LAT + 0.00138, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.SITE_TRANSFER);
        assertThat(decision.phase()).isEqualTo(FenceState.FAR);
    }

    @Test
    void unassignedInsideBoundaryIsStateOnly() {
        var decision = service.evaluate(null, boundaries, adjacency, point(LAT + 0.0004, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.UNASSIGNED_SITE);
        assertThat(decision.phase()).isNull();
        assertThat(decision.targetSiteId()).isNotNull();
    }

    @Test
    void unassignedOutsideIsWarningAttachedToNearestBoundary() {
        var decision = service.evaluate(null, boundaries, adjacency, point(LAT + 0.010, LNG + 0.010));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.UNASSIGNED_OUTSIDE);
        assertThat(decision.phase()).isEqualTo(FenceState.FAR);
        assertThat(decision.fenceId()).isEqualTo(distant.getId());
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

    @Test
    void invalidHomeBoundaryIsNoneNotEscape() {
        Fence badHome = new Fence();
        badHome.setId(9L);
        badHome.setFarmId(1L);
        badHome.setSiteId(1L);
        badHome.setFenceType("boundary");
        badHome.setVertices(List.of(point(LAT, LNG), point(LAT, LNG + 0.0001)));
        badHome.enable();

        var decision = service.evaluate(1L, Map.of(1L, badHome), adjacency,
                point(LAT + 0.0004, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.NONE);
    }

    @Test
    void disabledHomeBoundaryIsNone() {
        Fence disabled = squareFence(1L, 1L, LAT, LNG);
        disabled.disable();

        var decision = service.evaluate(1L, Map.of(1L, disabled), adjacency,
                point(LAT + 0.0004, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.NONE);
    }

    @Test
    void nullBoundaryValueIsSkipped() {
        Map<Long, Fence> withNull = new HashMap<>();
        withNull.put(1L, home);
        withNull.put(2L, null);

        var decision = service.evaluate(1L, withNull, adjacency,
                point(LAT + 0.0004, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.SAFE);
    }

    @Test
    void nullPositionIsRejected() {
        assertThatThrownBy(() -> service.evaluate(1L, boundaries, adjacency, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nullAdjacencyMeansNonAdjacent() {
        var decision = service.evaluate(1L, boundaries, null, point(LAT + 0.0010, LNG + 0.0004));

        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.CROSS_SITE_ANOMALY);
    }

    @Test
    void equalAreaOverlapIsDeterministicAndAmbiguous() {
        Fence identicalAdjacent = squareFence(2L, 2L, LAT + 0.0005, LNG);
        Fence identicalDistant = squareFence(3L, 3L, LAT + 0.0005, LNG);
        Map<Long, Fence> map = Map.of(1L, home, 2L, identicalAdjacent, 3L, identicalDistant);

        var decision = service.evaluate(1L, map, Set.of(2L),
                point(LAT + 0.0010, LNG + 0.0004));

        // Equal area and equal distance: lowest site id (2) wins.
        assertThat(decision.scenario()).isEqualTo(FenceAggregationService.Scenario.SITE_TRANSFER);
        assertThat(decision.targetSiteId()).isEqualTo(2L);
        assertThat(decision.ambiguousSite()).isTrue();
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
        fence.enable();
        return fence;
    }

    private static GpsCoordinate point(double lat, double lng) {
        return new GpsCoordinate(BigDecimal.valueOf(lat), BigDecimal.valueOf(lng));
    }
}
