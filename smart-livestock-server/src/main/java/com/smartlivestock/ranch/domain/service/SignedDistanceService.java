package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Signed distance from a GPS point to a fence boundary (issue #78): negative
 * inside, positive outside, zero on the boundary. Inside and distance are
 * computed from the same {@link LocalMetricProjection} polygon (N15).
 *
 * <p>Malformed fences are reported as {@code valid=false}, never thrown: one
 * bad fence must not abort the whole fix's evaluation (P2 review M1).</p>
 */
@Slf4j
@Component
public class SignedDistanceService {

    /**
     * @param inside true for the interior and the boundary (s = 0 counts as
     *               inside, per spec §4.2)
     */
    public record FenceDistance(double signedDistance, boolean inside, boolean valid) {
        static FenceDistance invalid() {
            return new FenceDistance(0.0, false, false);
        }
    }

    public FenceDistance evaluate(Fence fence, GpsCoordinate point) {
        List<GpsCoordinate> vertices = fence.getVertices();
        if (vertices == null || vertices.size() < 3) {
            log.warn("Skipping invalid fence {}: vertices={}",
                    fence.getId(), vertices == null ? 0 : vertices.size());
            return FenceDistance.invalid();
        }
        LocalMetricProjection projection = new LocalMetricProjection(vertices);
        Polygon polygon = projection.polygon(vertices);
        if (polygon == null) {
            log.warn("Skipping invalid fence {}: polygon is invalid or self-intersecting",
                    fence.getId());
            return FenceDistance.invalid();
        }
        Point projected = projection.point(point);
        double distance = polygon.getBoundary().distance(projected);
        // A point on the boundary has distance 0 and JTS contains() false;
        // spec says s = 0 belongs to the inside.
        boolean inside = polygon.contains(projected) || distance <= 1e-9;
        return new FenceDistance(inside ? -distance : distance, inside, true);
    }
}
