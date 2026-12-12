package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.shared.common.ApiException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ZoneClipServiceTest {

    private final ZoneClipService service = new ZoneClipService();

    @Test
    void clipsACrossingZoneToTheBoundary() {
        List<GpsCoordinate> boundary = rect(28.0, 28.2, 112.0, 112.2);
        List<GpsCoordinate> zone = rect(28.1, 28.3, 112.1, 112.3);

        List<GpsCoordinate> clipped = service.clip(boundary, zone);

        assertThat(clipped).hasSizeGreaterThanOrEqualTo(3);
        assertThat(clipped)
                .allSatisfy(point -> {
                    assertThat(point.latitude()).isBetween(
                            BigDecimal.valueOf(28.0), BigDecimal.valueOf(28.2));
                    assertThat(point.longitude()).isBetween(
                            BigDecimal.valueOf(112.0), BigDecimal.valueOf(112.2));
                });
    }

    @Test
    void overlapPercentUsesJtsIntersection() {
        double percent = service.overlapPercent(
                rect(28.0, 28.2, 112.0, 112.2),
                rect(28.0, 28.2, 112.1, 112.3));
        assertThat(percent).isCloseTo(50.0, org.assertj.core.data.Offset.offset(0.1));
    }

    @Test
    void rejectsAnEmptyIntersection() {
        assertThatThrownBy(() -> service.clip(
                rect(28.0, 28.1, 112.0, 112.1),
                rect(30.0, 30.1, 120.0, 120.1)))
                .isInstanceOf(ApiException.class)
                .hasMessage("fenceZoneClipEmpty");
    }

    private static List<GpsCoordinate> rect(
            double latMin, double latMax, double lngMin, double lngMax) {
        return List.of(
                new GpsCoordinate(BigDecimal.valueOf(latMin), BigDecimal.valueOf(lngMin)),
                new GpsCoordinate(BigDecimal.valueOf(latMin), BigDecimal.valueOf(lngMax)),
                new GpsCoordinate(BigDecimal.valueOf(latMax), BigDecimal.valueOf(lngMax)),
                new GpsCoordinate(BigDecimal.valueOf(latMax), BigDecimal.valueOf(lngMin)));
    }
}
