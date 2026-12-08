package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.PrecisionModel;

import java.util.List;

/**
 * Local equirectangular projection anchored at a fence's first vertex
 * (issue #78 P2-T1). All coordinates are in metres. Absolute areas are not
 * meaningful, but containment and relative area ordering are consistent.
 *
 * <p>Shared by the fence-validation readiness check and the three-level alert
 * engine so both compute geometry the same way (NIX-412 / N15).</p>
 */
@Slf4j
public final class LocalMetricProjection {

    public static final double METERS_PER_DEGREE_LAT = 111_320.0;

    private final double originLat;
    private final double originLng;
    private final double metersPerDegreeLng;
    private final GeometryFactory factory = new GeometryFactory(new PrecisionModel(), 0);

    public LocalMetricProjection(List<GpsCoordinate> ring) {
        this.originLat = ring.get(0).latitude().doubleValue();
        this.originLng = ring.get(0).longitude().doubleValue();
        this.metersPerDegreeLng = METERS_PER_DEGREE_LAT * Math.cos(Math.toRadians(originLat));
    }

    public Coordinate coordinate(GpsCoordinate p) {
        return new Coordinate(
                (p.longitude().doubleValue() - originLng) * metersPerDegreeLng,
                (p.latitude().doubleValue() - originLat) * METERS_PER_DEGREE_LAT);
    }

    public Point point(GpsCoordinate p) {
        return factory.createPoint(coordinate(p));
    }

    /** Null when the ring cannot form a polygon. */
    public Polygon polygon(List<GpsCoordinate> ring) {
        if (ring == null || ring.size() < 3) {
            return null;
        }
        List<GpsCoordinate> effective = ring;
        if (ring.size() > 3 && sameCoordinate(ring.get(0), ring.get(ring.size() - 1))) {
            effective = ring.subList(0, ring.size() - 1);
        }
        if (effective.size() < 3) {
            return null;
        }
        Coordinate[] coords = new Coordinate[effective.size() + 1];
        for (int i = 0; i < effective.size(); i++) {
            coords[i] = coordinate(effective.get(i));
        }
        coords[effective.size()] = coords[0];
        try {
            Polygon polygon = factory.createPolygon(factory.createLinearRing(coords));
            return polygon.isValid() ? polygon : null;
        } catch (RuntimeException e) {
            log.debug("Skipping invalid fence ring: {}", e.getMessage());
            return null;
        }
    }

    public static boolean sameCoordinate(GpsCoordinate a, GpsCoordinate b) {
        if (a == null || b == null || a.latitude() == null || b.latitude() == null
                || a.longitude() == null || b.longitude() == null) {
            return false;
        }
        return a.latitude().compareTo(b.latitude()) == 0
                && a.longitude().compareTo(b.longitude()) == 0;
    }
}
