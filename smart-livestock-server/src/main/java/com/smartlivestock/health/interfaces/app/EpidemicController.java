package com.smartlivestock.health.interfaces.app;

import com.smartlivestock.health.application.dto.HealthDtos.*;
import com.smartlivestock.health.application.service.EpidemicWorkbenchService;
import com.smartlivestock.health.application.service.HealthApplicationService;
import com.smartlivestock.ranch.interfaces.support.AppOwnershipGuard;
import com.smartlivestock.shared.common.ApiResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/farms/{farmId}/health")
@RequiredArgsConstructor
public class EpidemicController {

    private final HealthApplicationService healthService;
    private final EpidemicWorkbenchService workbenchService;
    private final AppOwnershipGuard appOwnershipGuard;

    /** Warning code surfaced when the instant analysis found no GPS data in
     *  the window (spec §4.2): HTTP stays 200, the client shows a no-GPS
     *  toast instead of the "N contacts" one. */
    private static final String WARNING_NO_GPS_WINDOW = "error.epidemicNoGpsWindow";

    @GetMapping("/epidemic/workbench")
    public ResponseEntity<ApiResponse<EpidemicWorkbenchResponse>> workbench(
            @PathVariable Long farmId,
            @RequestParam(required = false) Long sourceLivestockId,
            @RequestParam(defaultValue = "72") int windowHours,
            @RequestParam(defaultValue = "2") int maxDepth,
            @RequestParam(required = false) String tier) {
        return ResponseEntity.ok(ApiResponse.ok(
                workbenchService.workbench(farmId, sourceLivestockId, windowHours, maxDepth, tier)));
    }

    @PostMapping("/epidemic/dispositions")
    public ResponseEntity<ApiResponse<EpidemicDispositionResponse>> createDisposition(
            @PathVariable Long farmId,
            @RequestBody EpidemicDispositionRequest request) {
        boolean manager = hasManagerRole();
        return ResponseEntity.ok(ApiResponse.ok(
                workbenchService.createDisposition(farmId, request, manager)));
    }

    @PostMapping("/epidemic/dispositions/{dispositionId}/complete")
    public ResponseEntity<ApiResponse<EpidemicDispositionResponse>> completeDisposition(
            @PathVariable Long farmId, @PathVariable Long dispositionId) {
        return ResponseEntity.ok(ApiResponse.ok(workbenchService.completeDisposition(
                farmId, dispositionId, currentUserId(), hasManagerRole())));
    }

    @PostMapping("/epidemic/dispositions/{dispositionId}/cancel")
    public ResponseEntity<ApiResponse<EpidemicDispositionResponse>> cancelDisposition(
            @PathVariable Long farmId,
            @PathVariable Long dispositionId,
            @RequestParam(required = false) String reason) {
        return ResponseEntity.ok(ApiResponse.ok(
                workbenchService.cancelDisposition(farmId, dispositionId, reason)));
    }

    @GetMapping("/epidemic")
    public ResponseEntity<ApiResponse<EpidemicResponse>> getEpidemicOverview(@PathVariable Long farmId) {
        return ResponseEntity.ok(ApiResponse.ok(healthService.getEpidemicOverview(farmId)));
    }

    @GetMapping("/epidemic/contacts/{livestockId}")
    public ResponseEntity<ApiResponse<ContactNetworkResponse>> getContactNetwork(
            @PathVariable Long farmId, @PathVariable Long livestockId) {
        return ResponseEntity.ok(ApiResponse.ok(healthService.getContactNetwork(farmId, livestockId)));
    }

    @PostMapping("/epidemic/mark")
    public ResponseEntity<ApiResponse<MarkDiseaseResponse>> markDiseased(
            @PathVariable Long farmId, @RequestBody MarkDiseaseRequest request) {
        // GitLab #60: the marked animal must belong to the path farm — the
        // trace update itself is farm-scoped, but an unvalidated foreign id
        // would still be written into this farm's trace rows.
        appOwnershipGuard.requireLivestockInFarm(request.livestockId(), farmId);
        HealthApplicationService.MarkDiseasedResult result = healthService.markDiseased(
                farmId, request.livestockId(), request.diseaseType(), request.windowHours());
        String warning = result.contactsGenerated() == 0 ? WARNING_NO_GPS_WINDOW : null;
        return ResponseEntity.ok(ApiResponse.ok(new MarkDiseaseResponse(result.contactsGenerated(), warning)));
    }

    @DeleteMapping("/epidemic/mark/{livestockId}")
    public ResponseEntity<ApiResponse<Void>> unmarkDiseased(
            @PathVariable Long farmId, @PathVariable Long livestockId) {
        // GitLab #60: unmarking clears flags and cancels disposition tasks by
        // the livestock id alone — without the farm check a foreign tenant's
        // epidemic marks could be wiped.
        appOwnershipGuard.requireLivestockInFarm(livestockId, farmId);
        healthService.unmarkDiseased(farmId, livestockId);
        workbenchService.cancelActiveBySource(livestockId);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    private Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof Long id ? id : null;
    }

    private boolean hasManagerRole() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> Set.of("ROLE_OWNER", "ROLE_B2B_ADMIN", "OWNER", "B2B_ADMIN")
                        .contains(authority.getAuthority().toUpperCase(Locale.ROOT)));
    }
}
