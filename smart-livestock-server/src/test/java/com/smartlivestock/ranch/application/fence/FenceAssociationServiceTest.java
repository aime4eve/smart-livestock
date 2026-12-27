package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.service.FenceStateClassifier;
import com.smartlivestock.ranch.domain.service.LocalMetricProjection;
import com.smartlivestock.ranch.domain.service.SignedDistanceService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class FenceAssociationServiceTest {

    private static final double LAT = 28.240;
    private static final double LNG = 112.840;
    private static final double D = 50;

    private final FenceAssociationService service =
            new FenceAssociationService(new SignedDistanceService(), new FenceStateClassifier());
    private final Fence fence = squareFence();

    @Test
    void firstFixNearEdgeIsAssociated() {
        assertThat(service.associate(null, nearInside(), List.of(fence), Set.of()))
                .containsExactly(1L);
    }

    @Test
    void firstFixDeepInsideIsAssociated() {
        assertThat(service.associate(null, center(), List.of(fence), Set.of()))
                .containsExactly(1L);
    }

    @Test
    void firstFixFarOutsideIsNotAssociated() {
        assertThat(service.associate(null, farOutside(), List.of(fence), Set.of()))
                .isEmpty();
    }

    @Test
    void previousInsideCurrentOutsideIsAssociated() {
        assertThat(service.associate(center(), justOutside(), List.of(fence), Set.of()))
                .containsExactly(1L);
    }

    @Test
    void alertedFenceIsAssociatedEvenWhenFarAway() {
        assertThat(service.associate(null, farOutside(), List.of(fence), Set.of(1L)))
                .containsExactly(1L);
    }

    @Test
    void farOutsideWithoutAlertOrAssociationIsNotAssociated() {
        assertThat(service.associate(farOutside(), farOutside(), List.of(fence), Set.of()))
                .isEmpty();
    }

    @Test
    void malformedFencesDoNotAbortTheAssociation() {
        Fence tooFew = new Fence();
        tooFew.setId(2L);
        tooFew.setVertices(List.of(point(LAT, LNG), point(LAT, LNG + dLng())));

        Fence zeroBuffer = squareFence();
        zeroBuffer.setId(3L);
        zeroBuffer.setBufferDistance(0);

        Fence bowtie = new Fence();
        bowtie.setId(4L);
        bowtie.setVertices(List.of(
                point(LAT, LNG),
                point(LAT + dLat(), LNG + dLng()),
                point(LAT, LNG + dLng()),
                point(LAT + dLat(), LNG)));

        assertThat(service.associate(null, nearInside(),
                List.of(fence, tooFew, zeroBuffer, bowtie), Set.of()))
                .containsExactly(1L);
    }

    @Test
    void filterInsideLivestockReturnsOnlyAnimalsInsideOrApproaching() {
        java.util.Map<Long, GpsCoordinate> positions = new java.util.HashMap<>();
        positions.put(10L, center());     // deep inside
        positions.put(11L, nearInside()); // approach band, still inside
        positions.put(12L, farOutside()); // never inside
        positions.put(13L, null);         // malformed position is skipped
        assertThat(service.filterInsideLivestock(fence, positions))
                .containsExactly(10L, 11L);
    }

    @Test
    void filterInsideLivestockWithMalformedFenceReturnsNothing() {
        Fence zeroBuffer = squareFence();
        zeroBuffer.setBufferDistance(0);
        assertThat(service.filterInsideLivestock(zeroBuffer,
                java.util.Map.of(10L, center()))).isEmpty();
    }

    // ── isInsideOrApproaching (issue #140) ──────────────────────────────

    @Test
    void isInsideOrApproachingInsidePolygon() {
        assertThat(service.isInsideOrApproaching(fence, center())).isTrue();
    }

    @Test
    void isInsideOrApproachingInsideBufferBand() {
        // Inside the polygon but within the approach band (APPROACHING).
        assertThat(service.isInsideOrApproaching(fence, nearInside())).isTrue();
    }

    @Test
    void isInsideOrApproachingOutsideBufferBand() {
        assertThat(service.isInsideOrApproaching(fence, farOutside())).isFalse();
    }

    @Test
    void isInsideOrApproachingWithInvalidGeometry() {
        Fence tooFew = new Fence();
        tooFew.setId(2L);
        tooFew.setVertices(List.of(point(LAT, LNG), point(LAT, LNG + dLng())));
        assertThat(service.isInsideOrApproaching(tooFew, center())).isFalse();
    }

    // ── geometry ─────────────────────────────────────────────────────────

    private static Fence squareFence() {
        double dLat = 100 / LocalMetricProjection.METERS_PER_DEGREE_LAT;
        double dLng = 100 / metersPerDegreeLng();
        Fence fence = new Fence();
        fence.setId(1L);
        fence.setFarmId(1L);
        fence.setVertices(List.of(
                point(LAT, LNG),
                point(LAT, LNG + dLng),
                point(LAT + dLat, LNG + dLng),
                point(LAT + dLat, LNG)));
        fence.setBufferDistance((int) D);
        return fence;
    }

    private static GpsCoordinate center() {
        return point(LAT + dLat() / 2, LNG + dLng() / 2);
    }

    private static GpsCoordinate nearInside() {
        return point(LAT + dLat() / 2, LNG + dLng() - 10 / metersPerDegreeLng());
    }

    private static GpsCoordinate justOutside() {
        return point(LAT + dLat() / 2, LNG + dLng() + 10 / metersPerDegreeLng());
    }

    private static GpsCoordinate farOutside() {
        return point(LAT + dLat() / 2, LNG + dLng() + 60 / metersPerDegreeLng());
    }

    private static double dLat() {
        return 100 / LocalMetricProjection.METERS_PER_DEGREE_LAT;
    }

    private static double dLng() {
        return 100 / metersPerDegreeLng();
    }

    private static double metersPerDegreeLng() {
        return LocalMetricProjection.METERS_PER_DEGREE_LAT * Math.cos(Math.toRadians(LAT));
    }

    private static GpsCoordinate point(double lat, double lng) {
        return new GpsCoordinate(BigDecimal.valueOf(lat), BigDecimal.valueOf(lng));
    }
}
