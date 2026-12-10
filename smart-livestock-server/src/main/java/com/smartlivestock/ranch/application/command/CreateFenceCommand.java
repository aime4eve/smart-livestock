package com.smartlivestock.ranch.application.command;

import com.smartlivestock.ranch.domain.model.GpsCoordinate;

import java.util.List;
import java.util.Map;

/**
 * @param fenceType           fence ROLE: 'sub' (default) | 'boundary'
 * @param shape               persisted form shape (NIX-410):
 *                            polygon | circle | rectangle; null = 'polygon'
 * @param generationMetadata optional payload describing how the fence was
 *                           generated (e.g. DEVICE_TRACK); null for plain
 *                           manual creation
 * @param siteId             owning site (issue #78); null = the farm's default
 *                           active site, creating a fallback when none exists
 */
public record CreateFenceCommand(Long farmId, String name, List<GpsCoordinate> vertices, String color,
                                 String fenceType, String shape, Map<String, Object> generationMetadata,
                                 Long siteId, boolean alertOnExit) {

    /** Compatibility constructor for callers that do not set participation. */
    public CreateFenceCommand(Long farmId, String name, List<GpsCoordinate> vertices, String color,
                              String fenceType, String shape, Map<String, Object> generationMetadata,
                              Long siteId) {
        this(farmId, name, vertices, color, fenceType, shape, generationMetadata, siteId, false);
    }

    /** Compatibility constructor for callers that do not pick a site. */
    public CreateFenceCommand(Long farmId, String name, List<GpsCoordinate> vertices, String color,
                              String fenceType, String shape, Map<String, Object> generationMetadata) {
        this(farmId, name, vertices, color, fenceType, shape, generationMetadata, null, false);
    }
}
