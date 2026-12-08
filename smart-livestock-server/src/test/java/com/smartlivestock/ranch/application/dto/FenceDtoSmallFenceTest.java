package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.service.LocalMetricProjection;
import com.smartlivestock.ranch.domain.service.SmallFenceEvaluator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** P2 review M2: the DTO and the engine must agree on "small fence". */
class FenceDtoSmallFenceTest {

    private static final double LAT = 28.240;
    private static final double LNG = 112.840;

    @Test
    void dtoAndEvaluatorAgreeOnNarrowFence() {
        Fence fence = fence(20, 200, 15);
        boolean evaluator = SmallFenceEvaluator.evaluateStatic(fence).small();
        FenceDto dto = FenceDto.from(fence);

        assertThat(evaluator).isTrue();
        assertThat(dto.smallFence()).isEqualTo(evaluator);
        assertThat(dto.approachUsable()).isFalse();
    }

    @Test
    void dtoAndEvaluatorAgreeOnLargeFence() {
        Fence fence = fence(171, 230, 50);
        boolean evaluator = SmallFenceEvaluator.evaluateStatic(fence).small();
        FenceDto dto = FenceDto.from(fence);

        assertThat(evaluator).isFalse();
        assertThat(dto.smallFence()).isEqualTo(evaluator);
        assertThat(dto.approachUsable()).isTrue();
    }

    private static Fence fence(double widthM, double heightM, int bufferDistance) {
        double dLat = heightM / LocalMetricProjection.METERS_PER_DEGREE_LAT;
        double dLng = widthM / metersPerDegreeLng();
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

    private static double metersPerDegreeLng() {
        return LocalMetricProjection.METERS_PER_DEGREE_LAT * Math.cos(Math.toRadians(LAT));
    }

    private static GpsCoordinate point(double lat, double lng) {
        return new GpsCoordinate(BigDecimal.valueOf(lat), BigDecimal.valueOf(lng));
    }
}
