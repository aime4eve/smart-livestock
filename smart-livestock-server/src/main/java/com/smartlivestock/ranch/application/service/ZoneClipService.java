package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Polygon;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** P4 zone clipping: real JTS intersection, not a client-side approximation. */
@Component
public class ZoneClipService {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory();

    public List<GpsCoordinate> clip(List<GpsCoordinate> boundary, List<GpsCoordinate> zone) {
        Polygon boundaryPolygon = polygon(boundary);
        Polygon zonePolygon = polygon(zone);
        if (!boundaryPolygon.isValid() || !zonePolygon.isValid()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fence.invalidGeometry");
        }
        Geometry intersection = boundaryPolygon.intersection(zonePolygon);
        if (intersection.isEmpty() || intersection.getArea() <= 0) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "fenceZoneClipEmpty");
        }
        Polygon largest = largestPolygon(intersection);
        if (largest == null || largest.getArea() <= 0) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "fenceZoneClipEmpty");
        }
        Coordinate[] coordinates = largest.getExteriorRing().getCoordinates();
        List<GpsCoordinate> result = new ArrayList<>();
        // JTS repeats the first coordinate at the end; API vertices are open.
        for (int i = 0; i < coordinates.length - 1; i++) {
            result.add(new GpsCoordinate(
                    java.math.BigDecimal.valueOf(coordinates[i].y),
                    java.math.BigDecimal.valueOf(coordinates[i].x)));
        }
        if (result.size() < 3) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "fenceZoneClipEmpty");
        }
        return result;
    }

    public double overlapPercent(List<GpsCoordinate> a, List<GpsCoordinate> b) {
        Polygon pa = polygon(a);
        Polygon pb = polygon(b);
        if (!pa.isValid() || !pb.isValid()) {
            return 0;
        }
        double base = Math.min(pa.getArea(), pb.getArea());
        if (base <= 0) return 0;
        double overlap = pa.intersection(pb).getArea();
        return Math.max(0, Math.min(100, overlap / base * 100));
    }

    private Polygon largestPolygon(Geometry geometry) {
        if (geometry instanceof Polygon polygon) {
            return polygon;
        }
        Polygon largest = null;
        for (int i = 0; i < geometry.getNumGeometries(); i++) {
            Geometry part = geometry.getGeometryN(i);
            if (part instanceof Polygon polygon
                    && (largest == null || polygon.getArea() > largest.getArea())) {
                largest = polygon;
            }
        }
        return largest;
    }

    private Polygon polygon(List<GpsCoordinate> vertices) {
        Coordinate[] coordinates = new Coordinate[vertices.size() + 1];
        for (int i = 0; i < vertices.size(); i++) {
            GpsCoordinate point = vertices.get(i);
            coordinates[i] = new Coordinate(
                    point.longitude().doubleValue(), point.latitude().doubleValue());
        }
        coordinates[vertices.size()] = coordinates[0];
        return GEOMETRY_FACTORY.createPolygon(GEOMETRY_FACTORY.createLinearRing(coordinates));
    }
}
