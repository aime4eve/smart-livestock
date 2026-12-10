package com.smartlivestock.ranch.application.dto;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.service.FenceAreaCalculator;
import com.smartlivestock.ranch.domain.service.SmallFenceEvaluator;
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
        boolean approachUsable,
        /**
         * Live signed distance of the caller-supplied livestock position to
         * this fence (negative inside); null when no position was supplied
         * (issue #78 §10.2). Never persisted.
         */
        Double realtimeSignedDistanceM,
        /** P4 participation projection: ALERTS | STATUS_ONLY | OFF. */
        String mode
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
        return from(fence, livestockCount, null);
    }

    /**
     * @param realtimeSignedDistanceM live signed distance of a caller-supplied
     *                                livestock position (negative inside); null
     *                                when the endpoint has no animal context
     */
    public static FenceDto from(Fence fence, int livestockCount, Double realtimeSignedDistanceM) {
        boolean small = SmallFenceEvaluator.evaluateStatic(fence).small();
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
                !small,
                realtimeSignedDistanceM,
                mode(fence)
        );
    }


    private static String mode(Fence fence) {
        if (!fence.isActive()) {
            return "OFF";
        }
        return fence.isAlertOnExit() ? "ALERTS" : "STATUS_ONLY";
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
