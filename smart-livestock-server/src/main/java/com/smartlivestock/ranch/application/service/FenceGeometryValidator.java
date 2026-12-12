package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Polygon;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * P4 geometry gate. The UI blocks containment problems, but direct API calls
 * must be rejected too: invalid polygons, zones not fully inside a boundary,
 * and zones identical to the boundary (which would duplicate site aggregation).
 */
@Component
public class FenceGeometryValidator {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory();

    public void validateFence(List<GpsCoordinate> vertices) {
        if (vertices == null || vertices.size() < 3) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceTooFewVertices");
        }
        Polygon polygon = polygon(vertices);
        if (!polygon.isValid() || polygon.getArea() <= 0.0) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fence.invalidGeometry");
        }
    }

    public void requireZonesInsideBoundary(List<GpsCoordinate> boundaryVertices,
                                           List<List<GpsCoordinate>> zones) {
        if (boundaryVertices == null || boundaryVertices.size() < 3) {
            return;
        }
        Polygon boundary = polygon(boundaryVertices);
        for (List<GpsCoordinate> zone : zones) {
            if (!boundary.covers(polygon(zone))) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.boundary.zonesOutside");
            }
        }
    }

    public void requireZoneInsideBoundary(List<GpsCoordinate> boundaryVertices,
                                          List<GpsCoordinate> zoneVertices) {
        if (boundaryVertices == null || boundaryVertices.size() < 3) {
            return;
        }
        Polygon boundary = polygon(boundaryVertices);
        Polygon zone = polygon(zoneVertices);
        if (boundary.equalsTopo(zone)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.zone.identicalBoundary");
        }
        if (!boundary.covers(zone)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.zone.outsideBoundary");
        }
    }

    private Polygon polygon(List<GpsCoordinate> vertices) {
        Coordinate[] coordinates = new Coordinate[vertices.size() + 1];
        for (int i = 0; i < vertices.size(); i++) {
            GpsCoordinate point = vertices.get(i);
            coordinates[i] = new Coordinate(point.longitude().doubleValue(), point.latitude().doubleValue());
        }
        coordinates[vertices.size()] = coordinates[0];
        LinearRing ring = GEOMETRY_FACTORY.createLinearRing(coordinates);
        return GEOMETRY_FACTORY.createPolygon(ring);
    }
}
