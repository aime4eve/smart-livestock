package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.SiteApplicationService;
import com.smartlivestock.ranch.application.service.ZoneClipService;
import com.smartlivestock.ranch.application.command.CreateSiteCommand;
import com.smartlivestock.ranch.application.dto.SiteDetailDto;
import com.smartlivestock.ranch.application.dto.SiteQuotaDto;
import com.smartlivestock.ranch.application.dto.SiteSummaryDto;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.interfaces.support.AppOwnershipGuard;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** P4 site (fence alert area) management endpoints. */
@RestController
@RequestMapping("/api/v1/farms/{farmId}/sites")
@RequiredArgsConstructor
public class SiteController {

    private final SiteApplicationService siteApplicationService;
    private final ZoneClipService zoneClipService;
    private final IdentityQueryPort identityQueryPort;
    private final AppOwnershipGuard appOwnershipGuard;

    private void verifyFarmOwnership(Long farmId) {
        var farm = identityQueryPort.findFarmById(farmId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "牧场不存在: " + farmId));
        Long currentTenant = TenantContext.getCurrentTenant();
        if (currentTenant != null && !farm.tenantId().equals(currentTenant)) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权访问该牧场");
        }
    }

    @GetMapping
    // WORKER reads site monitoring (#124): the fence tab shows the site cards
    // and zone rows read-only for workers. Writes stay owner/b2b.
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN', 'WORKER')")
    public ResponseEntity<ApiResponse<List<SiteSummaryDto>>> listSites(@PathVariable Long farmId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(siteApplicationService.listSites(farmId)));
    }

    @PostMapping("/overlap")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> overlap(
            @PathVariable Long farmId, @RequestBody Map<String, Object> body) {
        verifyFarmOwnership(farmId);
        List<GpsCoordinate> boundary = parseVertexList(body.get("boundaryVertices"));
        List<GpsCoordinate> other = parseVertexList(body.get("otherBoundaryVertices"));
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "percent", zoneClipService.overlapPercent(boundary, other))));
    }

    @PostMapping("/clip-zone")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> clipZone(
            @PathVariable Long farmId, @RequestBody Map<String, Object> body) {
        verifyFarmOwnership(farmId);
        List<GpsCoordinate> boundary = parseVertexList(body.get("boundaryVertices"));
        List<GpsCoordinate> zone = parseVertexList(body.get("zoneVertices"));
        List<GpsCoordinate> clipped = zoneClipService.clip(boundary, zone);
        return ResponseEntity.ok(ApiResponse.ok(Map.of("vertices", clipped)));
    }

    @GetMapping("/quota")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<SiteQuotaDto>> quota(@PathVariable Long farmId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(siteApplicationService.quota(farmId)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<SiteDetailDto>> createSite(@PathVariable Long farmId,
                                                                 @RequestBody Map<String, Object> body) {
        verifyFarmOwnership(farmId);
        CreateSiteCommand.BoundaryInput boundary = body.get("boundary") == null
                ? null : parseBoundary(body.get("boundary"));
        List<CreateSiteCommand.ZoneInput> zones = body.get("zones") == null
                ? List.of() : parseZones(body.get("zones"));
        CreateSiteCommand command = new CreateSiteCommand(
                farmId,
                body.get("name") instanceof String s ? s : null,
                body.get("notes") instanceof String s ? s : null,
                boundary,
                zones);
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED)
                .body(ApiResponse.ok(siteApplicationService.createSite(command)));
    }

    @GetMapping("/{siteId}")
    // Read-only detail for workers — same rationale as listSites (#124).
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN', 'WORKER')")
    public ResponseEntity<ApiResponse<SiteDetailDto>> getSite(@PathVariable Long farmId,
                                                              @PathVariable Long siteId) {
        verifyFarmOwnership(farmId);
        appOwnershipGuard.requireSiteInFarm(siteId, farmId);
        return ResponseEntity.ok(ApiResponse.ok(siteApplicationService.getSite(farmId, siteId)));
    }

    @GetMapping("/{siteId}/adjacency")
    // Read-only adjacency for workers — same rationale as listSites (#124).
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN', 'WORKER')")
    public ResponseEntity<ApiResponse<List<SiteSummaryDto>>> listAdjacency(@PathVariable Long farmId,
                                                                           @PathVariable Long siteId) {
        verifyFarmOwnership(farmId);
        appOwnershipGuard.requireSiteInFarm(siteId, farmId);
        return ResponseEntity.ok(ApiResponse.ok(siteApplicationService.adjacentSites(farmId, siteId)));
    }

    @PostMapping("/{siteId}/adjacency")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> addAdjacency(@PathVariable Long farmId,
                                                           @PathVariable Long siteId,
                                                           @RequestBody Map<String, Object> body) {
        verifyFarmOwnership(farmId);
        appOwnershipGuard.requireSiteInFarm(siteId, farmId);
        Long otherSiteId = body.get("otherSiteId") instanceof Number n ? n.longValue() : null;
        if (otherSiteId == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.adjacency.self");
        }
        appOwnershipGuard.requireSiteInFarm(otherSiteId, farmId);
        siteApplicationService.addAdjacency(farmId, siteId, otherSiteId);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @DeleteMapping("/{siteId}/adjacency/{otherSiteId}")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> removeAdjacency(@PathVariable Long farmId,
                                                              @PathVariable Long siteId,
                                                              @PathVariable Long otherSiteId) {
        verifyFarmOwnership(farmId);
        appOwnershipGuard.requireSiteInFarm(siteId, farmId);
        appOwnershipGuard.requireSiteInFarm(otherSiteId, farmId);
        siteApplicationService.removeAdjacency(farmId, siteId, otherSiteId);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @PutMapping("/{siteId}/status")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<SiteDetailDto>> updateStatus(@PathVariable Long farmId,
                                                                   @PathVariable Long siteId,
                                                                   @RequestBody Map<String, Object> body) {
        verifyFarmOwnership(farmId);
        appOwnershipGuard.requireSiteInFarm(siteId, farmId);
        String status = body.get("status") instanceof String s ? s : null;
        return ResponseEntity.ok(ApiResponse.ok(siteApplicationService.updateStatus(farmId, siteId, status)));
    }

    @DeleteMapping("/{siteId}")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteSite(@PathVariable Long farmId,
                                                        @PathVariable Long siteId) {
        verifyFarmOwnership(farmId);
        appOwnershipGuard.requireSiteInFarm(siteId, farmId);
        siteApplicationService.deleteSite(farmId, siteId);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @PutMapping("/{siteId}")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<SiteDetailDto>> renameSite(@PathVariable Long farmId,
                                                                 @PathVariable Long siteId,
                                                                 @RequestBody Map<String, Object> body) {
        verifyFarmOwnership(farmId);
        appOwnershipGuard.requireSiteInFarm(siteId, farmId);
        String name = body.get("name") instanceof String s ? s : null;
        return ResponseEntity.ok(ApiResponse.ok(
                siteApplicationService.renameSite(farmId, siteId, name)));
    }

    @SuppressWarnings("unchecked")
    private CreateSiteCommand.BoundaryInput parseBoundary(Object raw) {
        if (!(raw instanceof Map<?, ?> map)) {
            throw invalidField();
        }
        Object vertices = map.get("vertices");
        if (!(vertices instanceof List<?> list)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceTooFewVertices");
        }
        return new CreateSiteCommand.BoundaryInput(
                parseVertices(list),
                map.get("source") instanceof String s ? s : null);
    }

    @SuppressWarnings("unchecked")
    private List<CreateSiteCommand.ZoneInput> parseZones(Object raw) {
        if (!(raw instanceof List<?> list)) {
            throw invalidField();
        }
        return list.stream()
                .map(item -> {
                    if (!(item instanceof Map<?, ?>)) {
                        throw invalidField();
                    }
                    Map<String, Object> map = (Map<String, Object>) item;
                    Object vertices = map.get("vertices");
                    if (!(vertices instanceof List<?> vertexList)) {
                        throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceTooFewVertices");
                    }
                    return new CreateSiteCommand.ZoneInput(
                            map.get("name") instanceof String s ? s : null,
                            parseVertices(vertexList),
                            map.get("source") instanceof String s ? s : null,
                            parseZoneMode(map.get("mode")));
                })
                .toList();
    }

    /** Nested zone modes are the same closed set as PUT /participation. */
    private String parseZoneMode(Object raw) {
        String mode = raw == null ? "STATUS_ONLY"
                : raw instanceof String s ? s.trim().toUpperCase() : "";
        if (!mode.equals("ALERTS") && !mode.equals("STATUS_ONLY") && !mode.equals("OFF")) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fence.invalidParticipation");
        }
        return mode;
    }

    private List<GpsCoordinate> parseVertexList(Object raw) {
        if (!(raw instanceof List<?> list)) {
            throw invalidGeometry();
        }
        return parseVertices(list);
    }

    @SuppressWarnings("unchecked")
    private List<GpsCoordinate> parseVertices(List<?> list) {
        return list.stream()
                .map(item -> {
                    if (!(item instanceof Map<?, ?>)) {
                        throw invalidGeometry();
                    }
                    Map<String, Object> map = (Map<String, Object>) item;
                    Object lat = map.containsKey("lat") ? map.get("lat") : map.get("latitude");
                    Object lng = map.containsKey("lng") ? map.get("lng") : map.get("longitude");
                    if (lat == null || lng == null) {
                        throw invalidGeometry();
                    }
                    return new GpsCoordinate(toBigDecimal(lat), toBigDecimal(lng));
                })
                .toList();
    }

    private BigDecimal toBigDecimal(Object value) {
        try {
            if (value instanceof BigDecimal bd) return bd;
            if (value instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
            return new BigDecimal(value.toString());
        } catch (NumberFormatException ex) {
            throw invalidGeometry();
        }
    }

    private static ApiException invalidField() {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "error.fence.invalidField");
    }

    private static ApiException invalidGeometry() {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "error.fence.invalidGeometry");
    }
}
