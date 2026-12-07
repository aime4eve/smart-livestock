package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Signed distance from a GPS point to a fence boundary (issue #78): negative
 * inside, positive outside, zero on the boundary. Inside and distance are
 * computed from the same {@link LocalMetricProjection} polygon (N15).
 */
@Component
public class SignedDistanceService {

    public record FenceDistance(double signedDistance, boolean inside) {
    }

    public FenceDistance evaluate(Fence fence, GpsCoordinate point) {
        List<GpsCoordinate> vertices = fence.getVertices();
        if (vertices == null || vertices.size() < 3) {
            throw new IllegalArgumentException("fence has no polygon: " + fence.getId());
        }
        LocalMetricProjection projection = new LocalMetricProjection(vertices);
        Polygon polygon = projection.polygon(vertices);
        if (polygon == null) {
            throw new IllegalArgumentException("fence polygon is invalid: " + fence.getId());
        }
        Point projected = projection.point(point);
        boolean inside = polygon.contains(projected);
        double distance = polygon.getBoundary().distance(projected);
        return new FenceDistance(inside ? -distance : distance, inside);
    }
}
