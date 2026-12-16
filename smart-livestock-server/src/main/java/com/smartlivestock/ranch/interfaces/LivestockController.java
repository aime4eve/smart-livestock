package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.LivestockApplicationService;
import com.smartlivestock.ranch.application.LivestockSiteService;
import com.smartlivestock.ranch.application.command.CreateLivestockCommand;
import com.smartlivestock.ranch.application.command.UpdateLivestockCommand;
import com.smartlivestock.ranch.application.dto.LivestockDto;
import com.smartlivestock.ranch.application.service.LivestockMovementSummaryService;
import com.smartlivestock.ranch.application.service.LivestockMovementSummaryService.MovementSummary;
import com.smartlivestock.ranch.interfaces.support.AppOwnershipGuard;
import com.smartlivestock.platform.web.QuotaCheck;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/farms/{farmId}/livestock")
@RequiredArgsConstructor
public class LivestockController {

    private final LivestockApplicationService livestockApplicationService;
    private final LivestockMovementSummaryService movementSummaryService;
    private final LivestockSiteService livestockSiteService;
    private final AppOwnershipGuard appOwnershipGuard;

    /**
     * GET /api/v1/farms/{farmId}/livestock/{livestockId}/movement-summary
     * Movement summary of one animal (issue #23): current speed, today's
     * distance and today's steps against its own baseline.
     */
    @GetMapping("/{livestockId}/movement-summary")
    public ResponseEntity<ApiResponse<MovementSummary>> getMovementSummary(
            @PathVariable Long farmId,
            @PathVariable Long livestockId) {
        appOwnershipGuard.requireLivestockInFarm(livestockId, farmId);
        return ResponseEntity.ok(ApiResponse.ok(movementSummaryService.summarize(livestockId)));
    }

    /**
     * GET /api/v1/farms/{farmId}/livestock
     * List livestock for a farm with optional filters.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> listLivestock(
            @PathVariable Long farmId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) String status) {
        var result = livestockApplicationService.listByFarm(farmId, keyword, page, pageSize);
        Map<String, Object> data = Map.of(
                "items", result.items(),
                "page", result.page(),
                "pageSize", result.pageSize(),
                "total", result.total()
        );
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    /**
     * POST /api/v1/farms/{farmId}/livestock
     * Create a new livestock.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    @QuotaCheck(feature = "livestock_management")
    public ResponseEntity<ApiResponse<LivestockDto>> createLivestock(
            @PathVariable Long farmId,
            @RequestBody Map<String, Object> body) {
       String livestockCode = (String) body.get("livestockCode");
        CreateLivestockCommand command = new CreateLivestockCommand(
                farmId,
                (String) body.get("livestockCode"),
                (String) body.get("breed"),
                (String) body.get("gender"),
                body.get("birthDate") != null ? LocalDate.parse((String) body.get("birthDate")) : null,
                body.get("weight") != null ? new BigDecimal(body.get("weight").toString()) : null,
                (String) body.get("species")
        );
        LivestockDto livestock = livestockApplicationService.createLivestock(command);
       return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(livestock));
    }

    /**
     * GET /api/v1/farms/{farmId}/livestock/{livestockId}
     * Get livestock detail.
     */
    @GetMapping("/{livestockId}")
    public ResponseEntity<ApiResponse<LivestockDto>> getLivestock(
            @PathVariable Long farmId,
            @PathVariable Long livestockId) {
        appOwnershipGuard.requireLivestockInFarm(livestockId, farmId);
        LivestockDto livestock = livestockApplicationService.getLivestock(livestockId);
        return ResponseEntity.ok(ApiResponse.ok(livestock));
    }

    /**
     * PUT /api/v1/farms/{farmId}/livestock/site
     * Batch-assign livestock to a site, or remove them from their current
     * site when {@code siteId} is absent or explicitly null (issue #131).
     * All-or-nothing, max 200 per batch. A present-but-malformed siteId
     * (e.g. a string) is rejected with 400 — falling through to unassign
     * would silently turn a typo into a destructive batch removal, which
     * the baseline also rejected (same message key).
     */
    @PutMapping("/site")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> assignSite(@PathVariable Long farmId,
                                                        @RequestBody Map<String, Object> body) {
        Object rawSiteId = body.get("siteId");
        if (rawSiteId != null && !(rawSiteId instanceof Number)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.site.idRequired");
        }
        Long siteId = rawSiteId instanceof Number n ? n.longValue() : null;
        List<Long> ids = parseLivestockIds(body.get("livestockIds"));
        if (siteId == null) {
            livestockSiteService.unassign(farmId, ids);
        } else {
            appOwnershipGuard.requireSiteInFarm(siteId, farmId);
            livestockSiteService.assign(farmId, ids, siteId);
        }
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @PutMapping("/{livestockId}")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<LivestockDto>> updateLivestock(
            @PathVariable Long farmId,
            @PathVariable Long livestockId,
            @RequestBody Map<String, Object> body) {
        appOwnershipGuard.requireLivestockInFarm(livestockId, farmId);
       // Current service only supports create/get/list/delete/updatePosition.
       // Return current livestock for now. Full update will be added when needed.
        UpdateLivestockCommand command = new UpdateLivestockCommand(
                (String) body.get("livestockCode"),
                (String) body.get("breed"),
                (String) body.get("gender"),
                body.get("birthDate") != null ? LocalDate.parse((String) body.get("birthDate")) : null,
                body.get("weight") != null ? new BigDecimal(body.get("weight").toString()) : null
        );
        LivestockDto livestock = livestockApplicationService.updateLivestock(livestockId, command);
       return ResponseEntity.ok(ApiResponse.ok(livestock));
    }

    /**
     * DELETE /api/v1/farms/{farmId}/livestock/{livestockId}
     * Delete (soft delete) livestock.
     */
    @DeleteMapping("/{livestockId}")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteLivestock(
            @PathVariable Long farmId,
            @PathVariable Long livestockId) {
        appOwnershipGuard.requireLivestockInFarm(livestockId, farmId);
        livestockApplicationService.deleteLivestock(livestockId);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    /** Reject silent dropping: every id must be a JSON number. */
    private static List<Long> parseLivestockIds(Object raw) {
        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof List<?> list)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.livestock.invalidBatch");
        }
        return list.stream()
                .map(item -> {
                    if (!(item instanceof Number n)) {
                        throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.livestock.invalidBatch");
                    }
                    return n.longValue();
                })
                .toList();
    }
}
