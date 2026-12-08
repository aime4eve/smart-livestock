package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** P2-T1: signed distance and the NIX-412 rendering-band invariant. */
class SignedDistanceServiceTest {

    private static final double LAT = 28.240;
    private static final double LNG = 112.840;
    private static final double SIZE_M = 100;
    private static final double D = 50;

    private final SignedDistanceService service = new SignedDistanceService();

    @Test
    void signedDistanceIsNegativeInsideAndPositiveOutside() {
        Fence fence = squareFence();

        var center = service.evaluate(fence, point(LAT + dLat() / 2, LNG + dLng() / 2));
        assertThat(center.inside()).isTrue();
        assertThat(center.signedDistance()).isCloseTo(-50.0, within(2.0));

        var near = service.evaluate(fence,
                point(LAT + dLat() / 2, LNG + dLng() + 10 / metersPerDegreeLng()));
        assertThat(near.inside()).isFalse();
        assertThat(near.signedDistance()).isCloseTo(10.0, within(2.0));

        var far = service.evaluate(fence,
                point(LAT + dLat() / 2, LNG + dLng() + 60 / metersPerDegreeLng()));
        assertThat(far.inside()).isFalse();
        assertThat(far.signedDistance()).isCloseTo(60.0, within(2.0));
    }

    @Test
    void boundaryCountsAsInside() {
        Fence fence = squareFence();
        var onBoundary = service.evaluate(fence,
                point(LAT + dLat() / 2, LNG + dLng()));

        assertThat(onBoundary.valid()).isTrue();
        assertThat(onBoundary.inside()).isTrue();
        assertThat(onBoundary.signedDistance()).isCloseTo(0.0, within(1e-6));
    }

    @Test
    void renderedBufferBandMatchesSignedDistanceBand() {
        Fence fence = squareFence();
        List<GpsCoordinate> samples = List.of(
                point(LAT + dLat() / 2, LNG + dLng() / 2),
                point(LAT + dLat() / 2, LNG + dLng() + 10 / metersPerDegreeLng()),
                point(LAT + dLat() / 2, LNG + dLng() + 60 / metersPerDegreeLng()));

        for (GpsCoordinate sample : samples) {
            boolean rendered = fence.containsBuffer(sample);
            boolean alertBand = service.evaluate(fence, sample).signedDistance() < D;
            assertThat(rendered).as("NIX-412 at %s", sample).isEqualTo(alertBand);
        }
    }

    @Test
    void cornerRoundingStaysWithinQuarterMetreTolerance() {
        Fence fence = squareFence();
        // The JTS buffer ring approximates the corner arc with segments; its
        // worst-case deviation is R*(1-cos(pi/32)) ~= 0.24 m, so the band edge
        // stays within 0.3 m of the true signed distance.
        for (double d : new double[]{49.8, 49.9, 50.1}) {
            double offset = d / Math.sqrt(2);
            GpsCoordinate corner = point(
                    LAT + dLat() + offset / LocalMetricProjection.METERS_PER_DEGREE_LAT,
                    LNG + dLng() + offset / metersPerDegreeLng());
            double s = service.evaluate(fence, corner).signedDistance();
            assertThat(Math.abs(s - D)).isLessThanOrEqualTo(0.3);
        }
    }

    @Test
    void invalidFencesAreReportedAsInvalidNotThrown() {
        Fence tooFew = new Fence();
        tooFew.setId(3L);
        tooFew.setVertices(List.of(point(LAT, LNG), point(LAT, LNG + dLng())));
        assertThat(service.evaluate(tooFew, point(LAT, LNG)).valid()).isFalse();

        Fence bowtie = new Fence();
        bowtie.setId(4L);
        bowtie.setVertices(List.of(
                point(LAT, LNG),
                point(LAT + dLat(), LNG + dLng()),
                point(LAT, LNG + dLng()),
                point(LAT + dLat(), LNG)));
        assertThat(service.evaluate(bowtie,
                point(LAT + dLat() / 2, LNG + dLng() / 2)).valid()).isFalse();
    }

    @Test
    void concavePolygonIsHandledByJts() {
        // L-shape: the missing south-east quadrant is outside.
        Fence fence = new Fence();
        fence.setId(2L);
        fence.setFarmId(1L);
        fence.setVertices(List.of(
                point(LAT, LNG),
                point(LAT, LNG + dLng()),
                point(LAT + dLat() / 2, LNG + dLng()),
                point(LAT + dLat() / 2, LNG + dLng() / 2),
                point(LAT + dLat(), LNG + dLng() / 2),
                point(LAT + dLat(), LNG)));
        fence.setBufferDistance(50);

        var missingQuadrant = service.evaluate(fence,
                point(LAT + dLat() * 0.75, LNG + dLng() * 0.75));
        assertThat(missingQuadrant.inside()).isFalse();
        assertThat(missingQuadrant.signedDistance()).isPositive();
    }

    private static Fence squareFence() {
        Fence fence = new Fence();
        fence.setId(1L);
        fence.setFarmId(1L);
        fence.setVertices(List.of(
                point(LAT, LNG),
                point(LAT, LNG + dLng()),
                point(LAT + dLat(), LNG + dLng()),
                point(LAT + dLat(), LNG)));
        fence.setBufferDistance(50);
        fence.setBufferPolygon(new BufferPolygonCalculator().computeBuffer(
                fence.getVertices(), 50, BigDecimal.valueOf(LAT)));
        return fence;
    }

    private static double dLat() {
        return SIZE_M / LocalMetricProjection.METERS_PER_DEGREE_LAT;
    }

    private static double dLng() {
        return SIZE_M / metersPerDegreeLng();
    }

    private static double metersPerDegreeLng() {
        return LocalMetricProjection.METERS_PER_DEGREE_LAT * Math.cos(Math.toRadians(LAT));
    }

    private static GpsCoordinate point(double lat, double lng) {
        return new GpsCoordinate(BigDecimal.valueOf(lat), BigDecimal.valueOf(lng));
    }
}
