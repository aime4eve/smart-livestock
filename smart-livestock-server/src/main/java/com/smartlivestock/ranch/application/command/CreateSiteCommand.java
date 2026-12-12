package com.smartlivestock.ranch.application.command;

import java.util.List;

/**
 * Create-site input. Boundary and zones are optional in the wizard; the
 * atomic creation path lives in {@code SiteApplicationService}.
 */
public record CreateSiteCommand(Long farmId, String name, String notes,
                                BoundaryInput boundary, List<ZoneInput> zones) {

    public record BoundaryInput(List<com.smartlivestock.ranch.domain.model.GpsCoordinate> vertices,
                                String source) {
    }

    public record ZoneInput(String name,
                            List<com.smartlivestock.ranch.domain.model.GpsCoordinate> vertices,
                            String source, String mode) {
    }
}
