package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.shared.domain.MovementPhysics;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Polygon;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Issue #78 D2 / N14: {@code R = 2A/P}; a fence is "small" when
 * {@code D >= R} (the whole fence sits inside the approach band) or when the
 * inward buffer by D has no area (a narrow fence with no safe interior).
 */
@Component
public class SmallFenceEvaluator {

    public record Result(boolean small, double radiusMeters) {
    }

    public Result evaluate(Fence fence) {
        return evaluateStatic(fence);
    }

    /** Stateless form used by {@code FenceDto} so the DTO and the engine agree (P2 review M2). */
    public static Result evaluateStatic(Fence fence) {
        List<GpsCoordinate> vertices = fence.getVertices();
        if (vertices == null || vertices.size() < 3) {
            return new Result(true, 0);
        }
        int bufferDistance = fence.getBufferDistance();
        double areaM2 = FenceAreaCalculator.areaM2(vertices);
        double perimeter = 0;
        for (int i = 0; i < vertices.size(); i++) {
            GpsCoordinate a = vertices.get(i);
            GpsCoordinate b = vertices.get((i + 1) % vertices.size());
            perimeter += MovementPhysics.haversineMeters(
                    a.latitude().doubleValue(), a.longitude().doubleValue(),
                    b.latitude().doubleValue(), b.longitude().doubleValue());
        }
        if (perimeter <= 0) {
            return new Result(true, 0);
        }
        double radius = 2 * areaM2 / perimeter;
        if (bufferDistance >= radius) {
            return new Result(true, radius);
        }
        LocalMetricProjection projection = new LocalMetricProjection(vertices);
        Polygon polygon = projection.polygon(vertices);
        if (polygon != null) {
            Geometry inward = polygon.buffer(-bufferDistance);
            if (inward.isEmpty() || inward.getArea() <= 0) {
                return new Result(true, radius);
            }
        }
        return new Result(false, radius);
    }
}
