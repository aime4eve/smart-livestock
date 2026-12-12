package com.smartlivestock.ranch.application.dto;

/** List-row projection for the P4 site management page. */
public record SiteSummaryDto(
        Long id,
        String name,
        String status,
        Double boundaryAreaHectares,
        int zoneCount,
        int participatingZoneCount,
        long livestockCount,
        long activeAlertCount,
        boolean hasAdjacency
) {
}
