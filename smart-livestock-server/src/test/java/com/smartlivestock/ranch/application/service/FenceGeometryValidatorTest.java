package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FenceGeometryValidatorTest {

    private final FenceGeometryValidator validator = new FenceGeometryValidator();

    private static GpsCoordinate p(String lat, String lng) {
        return new GpsCoordinate(lat, lng);
    }

    private static List<GpsCoordinate> square(String lat0, String lng0, String dLat, String dLng) {
        return List.of(
                p(lat0, lng0),
                p(lat0, new java.math.BigDecimal(lng0).add(new java.math.BigDecimal(dLng)).toPlainString()),
                p(new java.math.BigDecimal(lat0).add(new java.math.BigDecimal(dLat)).toPlainString(),
                        new java.math.BigDecimal(lng0).add(new java.math.BigDecimal(dLng)).toPlainString()),
                p(new java.math.BigDecimal(lat0).add(new java.math.BigDecimal(dLat)).toPlainString(), lng0));
    }

    @Test
    void validPolygonPasses() {
        assertThatCode(() -> validator.validateFence(square("37.0", "122.0", "0.001", "0.001")))
                .doesNotThrowAnyException();
    }

    @Test
    void fewerThanThreeVerticesUsesTooFewKey() {
        assertThatThrownBy(() -> validator.validateFence(List.of(p("37.0", "122.0"), p("37.1", "122.1"))))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void selfIntersectingPolygonIsRejected() {
        List<GpsCoordinate> bowTie = List.of(
                p("37.0", "122.0"), p("37.001", "122.001"),
                p("37.001", "122.0"), p("37.0", "122.001"));
        assertThatThrownBy(() -> validator.validateFence(bowTie))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void zoneInsideBoundaryPasses() {
        assertThatCode(() -> validator.requireZoneInsideBoundary(
                square("37.0", "122.0", "0.01", "0.01"),
                square("37.001", "122.001", "0.002", "0.002")))
                .doesNotThrowAnyException();
    }

    @Test
    void zoneEqualToBoundaryIsRejected() {
        List<GpsCoordinate> boundary = square("37.0", "122.0", "0.01", "0.01");
        assertThatThrownBy(() -> validator.requireZoneInsideBoundary(boundary, boundary))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void zoneOutsideBoundaryIsRejected() {
        assertThatThrownBy(() -> validator.requireZoneInsideBoundary(
                square("37.0", "122.0", "0.01", "0.01"),
                square("37.02", "122.02", "0.001", "0.001")))
                .isInstanceOf(ApiException.class);
    }
}
