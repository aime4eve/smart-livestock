package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SmallFenceEvaluatorTest {

    private static final double LAT = 28.240;
    private static final double LNG = 112.840;

    private final SmallFenceEvaluator evaluator = new SmallFenceEvaluator();

    @Test
    void fortyByThirtySevenIsSmallAtD50() {
        SmallFenceEvaluator.Result result = evaluator.evaluate(fence(43, 37, 50));
        assertThat(result.small()).isTrue();
        assertThat(result.radiusMeters()).isLessThan(50);
    }

    @Test
    void largePaddockIsNotSmallAtD50() {
        SmallFenceEvaluator.Result result = evaluator.evaluate(fence(171, 230, 50));
        assertThat(result.small()).isFalse();
        assertThat(result.radiusMeters()).isGreaterThan(50);
    }

    @Test
    void narrowFenceWithNoSafeInteriorIsSmall() {
        // 20 x 200 m at D=15: R ~= 18.2 (> D), but the inward buffer by 15 m
        // has no area, so the whole fence is inside the approach band.
        SmallFenceEvaluator.Result result = evaluator.evaluate(fence(20, 200, 15));
        assertThat(result.small()).isTrue();
    }

    private static Fence fence(double widthM, double heightM, int bufferDistance) {
        double dLat = heightM / LocalMetricProjection.METERS_PER_DEGREE_LAT;
        double dLng = widthM / (LocalMetricProjection.METERS_PER_DEGREE_LAT
                * Math.cos(Math.toRadians(LAT)));
        Fence fence = new Fence();
        fence.setId(1L);
        fence.setFarmId(1L);
        fence.setVertices(List.of(
                point(LAT, LNG),
                point(LAT, LNG + dLng),
                point(LAT + dLat, LNG + dLng),
                point(LAT + dLat, LNG)));
        fence.setBufferDistance(bufferDistance);
        return fence;
    }

    private static GpsCoordinate point(double lat, double lng) {
        return new GpsCoordinate(BigDecimal.valueOf(lat), BigDecimal.valueOf(lng));
    }
}
