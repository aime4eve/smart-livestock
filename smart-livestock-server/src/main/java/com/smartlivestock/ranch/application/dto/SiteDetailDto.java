package com.smartlivestock.ranch.application.dto;

import java.util.List;

/** Detail projection: one boundary, its zones, livestock and adjacency state. */
public record SiteDetailDto(
        Long id,
        String name,
        String status,
        FenceDto boundary,
        List<FenceDto> zones,
        long livestockCount,
        long activeAlertCount,
        boolean hasAdjacency,
        List<DeviceQualityItem> deviceQuality,
        Double boundaryOverlapPercent,
        String boundaryOverlapSite
) {
}
