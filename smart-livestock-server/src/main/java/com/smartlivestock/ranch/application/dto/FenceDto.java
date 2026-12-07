package com.smartlivestock.ranch.application.dto;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.service.FenceAreaCalculator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

public record FenceDto(
        Long id,
        Long farmId,
        String name,
        List<GpsCoordinate> vertices,
        String color,
        boolean active,
        int version,
        String fenceType,
        String shape,
        double areaHectares,
        int livestockCount,
        Map<String, Object> generationMetadata,
        Long siteId,
        String siteName,
        boolean alertOnExit,
        boolean smallFence,
        boolean approachUsable
) {
    private static final Logger log = LoggerFactory.getLogger(FenceDto.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    public static FenceDto from(Fence fence) {
        return from(fence, 0);
    }

    /**
     * @param livestockCount livestock with a GPS fix currently inside the fence
     *                       (computed by the caller for list endpoints; 0 for
     *                       single-fence mutations)
     */
    public static FenceDto from(Fence fence, int livestockCount) {
        boolean small = isSmallFence(fence);
        return new FenceDto(
                fence.getId(),
                fence.getFarmId(),
                fence.getName(),
                fence.getVertices(),
                fence.getColor(),
                fence.isActive(),
                fence.getVersion(),
                fence.getFenceType(),
                fence.getShape(),
                // NIX-200: the read surfaces used to show a hardcoded 0.0 —
                // the only real computation lived client-side in the editor.
                FenceAreaCalculator.areaHectares(fence.getVertices()),
                livestockCount,
                parseGenerationMetadata(fence.getId(), fence.getGenerationMetadata()),
                fence.getSiteId(),
                null,
                fence.isAlertOnExit(),
                small,
                !small
        );
    }

    /**
     * {@code D >= R} with {@code R = 2A/P}: the whole fence sits inside the
     * approach band, so APPROACHING cannot be computed (issue #78 D2).
     */
    private static boolean isSmallFence(Fence fence) {
        List<GpsCoordinate> vertices = fence.getVertices();
        if (vertices == null || vertices.size() < 3) {
            return true;
        }
        double areaM2 = FenceAreaCalculator.areaM2(vertices);
        double perimeter = 0;
        for (int i = 0; i < vertices.size(); i++) {
            GpsCoordinate a = vertices.get(i);
            GpsCoordinate b = vertices.get((i + 1) % vertices.size());
            perimeter += com.smartlivestock.shared.domain.MovementPhysics.haversineMeters(
                    a.latitude().doubleValue(), a.longitude().doubleValue(),
                    b.latitude().doubleValue(), b.longitude().doubleValue());
        }
        if (perimeter <= 0) {
            return true;
        }
        double r = 2 * areaM2 / perimeter;
        return fence.getBufferDistance() >= r;
    }

    /**
     * Echo the stored JSON metadata as a Map; degrade to null (never throw)
     * when the payload is absent or malformed so reads stay safe.
     */
    private static Map<String, Object> parseGenerationMetadata(Long fenceId, String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return OBJECT_MAPPER.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (JsonProcessingException e) {
            log.warn("Failed to deserialize generation metadata for fence {}: {}", fenceId, e.getMessage());
            return null;
        }
    }
}
