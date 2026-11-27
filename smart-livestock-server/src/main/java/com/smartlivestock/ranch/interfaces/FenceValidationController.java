package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.dto.AbortFenceValidationSessionRequest;
import com.smartlivestock.ranch.application.dto.ActiveSessionDto;
import com.smartlivestock.ranch.application.dto.CreateFenceValidationSessionRequest;
import com.smartlivestock.ranch.application.dto.FenceValidationAlertReviewDto;
import com.smartlivestock.ranch.application.dto.FenceValidationAlertReviewRequest;
import com.smartlivestock.ranch.application.dto.FenceValidationCompareDto;
import com.smartlivestock.ranch.application.dto.FenceValidationEventDto;
import com.smartlivestock.ranch.application.dto.FenceValidationReportDto;
import com.smartlivestock.ranch.application.dto.FenceValidationSessionAlertDto;
import com.smartlivestock.ranch.application.dto.FenceValidationSessionDto;
import com.smartlivestock.ranch.application.dto.L3ReviewRequest;
import com.smartlivestock.ranch.application.dto.PatchFenceValidationSessionRequest;
import com.smartlivestock.ranch.application.dto.ReadinessCheckDto;
import com.smartlivestock.ranch.application.dto.RegisterFenceValidationEventRequest;
import com.smartlivestock.ranch.application.dto.VoidFenceValidationEventRequest;
import com.smartlivestock.ranch.application.service.FenceValidationApplicationService;
import com.smartlivestock.ranch.application.service.FenceValidationEventService;
import com.smartlivestock.ranch.application.service.FenceValidationReportService;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Fence-validation pilot API (spec §5.2). T2 covers session CRUD, readiness,
 * the lifecycle transitions and the active-session banner; T3 adds the
 * controlled event ledger (register / void / manual L3 review). T4 adds the
 * report, CSV export, natural-alert review queue and cross-session comparison.
 */
@RestController
@RequestMapping("/api/v1/farms/{farmId}/fence-validation")
@RequiredArgsConstructor
public class FenceValidationController {

    private final FenceValidationApplicationService service;
    private final FenceValidationEventService eventService;
    private final FenceValidationReportService reportService;
    private final IdentityQueryPort identityQueryPort;

    private void verifyFarmOwnership(Long farmId) {
        var farm = identityQueryPort.findFarmById(farmId)
                .orElseThrow(() -> new ApiException(
                        ErrorCode.RESOURCE_NOT_FOUND, "牧场不存在: " + farmId));
        Long currentTenant = TenantContext.getCurrentTenant();
        if (currentTenant != null && !farm.tenantId().equals(currentTenant)) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权访问该牧场");
        }
    }

    private Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getPrincipal() == null) {
            throw new ApiException(ErrorCode.AUTH_INVALID_TOKEN, "未认证");
        }
        return (Long) authentication.getPrincipal();
    }

    /** Role check for the request thread; the service makes the final call. */
    private boolean hasAnyRole(String... roles) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getAuthorities() == null) {
            return false;
        }
        Set<String> granted = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
        for (String role : roles) {
            if (granted.contains(role)) {
                return true;
            }
        }
        return false;
    }

    @GetMapping("/sessions")
    public ResponseEntity<ApiResponse<Map<String, Object>>> listSessions(
            @PathVariable Long farmId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(service.list(farmId, status, page, pageSize)));
    }

    @PostMapping("/sessions")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<FenceValidationSessionDto>> createSession(
            @PathVariable Long farmId,
            @RequestBody CreateFenceValidationSessionRequest request) {
        verifyFarmOwnership(farmId);
        FenceValidationSessionDto session = service.create(farmId, request, getCurrentUserId());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(session));
    }

    @GetMapping("/sessions/{sessionId}")
    public ResponseEntity<ApiResponse<FenceValidationSessionDto>> getSession(
            @PathVariable Long farmId,
            @PathVariable Long sessionId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(service.get(farmId, sessionId)));
    }

    @PatchMapping("/sessions/{sessionId}")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<FenceValidationSessionDto>> patchSession(
            @PathVariable Long farmId,
            @PathVariable Long sessionId,
            @RequestBody PatchFenceValidationSessionRequest request) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(service.patch(farmId, sessionId, request)));
    }

    @PostMapping("/sessions/{sessionId}/readiness-check")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN', 'WORKER')")
    public ResponseEntity<ApiResponse<ReadinessCheckDto>> readinessCheck(
            @PathVariable Long farmId,
            @PathVariable Long sessionId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(service.readinessCheck(farmId, sessionId)));
    }

    @PostMapping("/sessions/{sessionId}/start")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN', 'WORKER')")
    public ResponseEntity<ApiResponse<FenceValidationSessionDto>> start(
            @PathVariable Long farmId,
            @PathVariable Long sessionId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(service.start(farmId, sessionId)));
    }

    @PostMapping("/sessions/{sessionId}/enter-natural")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN', 'WORKER')")
    public ResponseEntity<ApiResponse<FenceValidationSessionDto>> enterNatural(
            @PathVariable Long farmId,
            @PathVariable Long sessionId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(service.enterNatural(farmId, sessionId)));
    }

    @PostMapping("/sessions/{sessionId}/complete")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<FenceValidationSessionDto>> complete(
            @PathVariable Long farmId,
            @PathVariable Long sessionId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(service.complete(farmId, sessionId)));
    }

    @PostMapping("/sessions/{sessionId}/abort")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<FenceValidationSessionDto>> abort(
            @PathVariable Long farmId,
            @PathVariable Long sessionId,
            @RequestBody(required = false) AbortFenceValidationSessionRequest request) {
        verifyFarmOwnership(farmId);
        String reason = request == null ? null : request.reason();
        return ResponseEntity.ok(ApiResponse.ok(service.abort(farmId, sessionId, reason)));
    }

    /** Register a controlled EXIT/RETURN observation (spec §5.3). */
    @PostMapping("/sessions/{sessionId}/events")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN', 'WORKER')")
    public ResponseEntity<ApiResponse<FenceValidationEventDto>> registerEvent(
            @PathVariable Long farmId,
            @PathVariable Long sessionId,
            @RequestBody RegisterFenceValidationEventRequest request) {
        verifyFarmOwnership(farmId);
        FenceValidationEventDto event =
                eventService.register(farmId, sessionId, request, getCurrentUserId());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(event));
    }

    /**
     * Void an event. WORKER cannot void an already-paired HIT — that erases a
     * real detection from the metrics, so OWNER/B2B_ADMIN is required (§9).
     */
    @PostMapping("/sessions/{sessionId}/events/{eventId}/void")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN', 'WORKER')")
    public ResponseEntity<ApiResponse<FenceValidationEventDto>> voidEvent(
            @PathVariable Long farmId,
            @PathVariable Long sessionId,
            @PathVariable Long eventId,
            @RequestBody(required = false) VoidFenceValidationEventRequest request) {
        verifyFarmOwnership(farmId);
        boolean privileged = hasAnyRole("ROLE_OWNER", "ROLE_B2B_ADMIN");
        String reason = request == null ? null : request.reason();
        return ResponseEntity.ok(ApiResponse.ok(
                eventService.voidEvent(farmId, sessionId, eventId, reason, privileged)));
    }

    /** Manual L3 verdict correction for a MISS event (spec §6.5). */
    @PatchMapping("/sessions/{sessionId}/events/{eventId}/l3")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN', 'WORKER')")
    public ResponseEntity<ApiResponse<FenceValidationEventDto>> reviewL3(
            @PathVariable Long farmId,
            @PathVariable Long sessionId,
            @PathVariable Long eventId,
            @RequestBody(required = false) L3ReviewRequest request) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(
                eventService.reviewL3(farmId, sessionId, eventId, request)));
    }

    /** Full pilot report: 8 metrics, thresholds, conclusion and event details (§5.2 #14). */
    @GetMapping("/sessions/{sessionId}/report")
    public ResponseEntity<ApiResponse<FenceValidationReportDto>> getReport(
            @PathVariable Long farmId,
            @PathVariable Long sessionId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(reportService.report(farmId, sessionId)));
    }

    /** Synchronous CSV export, capped at 10 000 detail rows (§5.2 #15). */
    @GetMapping("/sessions/{sessionId}/report.csv")
    public ResponseEntity<byte[]> exportCsv(
            @PathVariable Long farmId,
            @PathVariable Long sessionId) {
        verifyFarmOwnership(farmId);
        Locale locale = LocaleContextHolder.getLocale();
        FenceValidationReportService.CsvExport export =
                reportService.exportCsv(farmId, sessionId, locale);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        headers.set(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"" + export.filename() + "\"");
        headers.setContentLength(export.body().length);
        return new ResponseEntity<>(export.body(), headers, HttpStatus.OK);
    }

    /** Alerts attributed to this session, joined with their L2 reviews (§5.2 #9). */
    @GetMapping("/sessions/{sessionId}/alerts")
    public ResponseEntity<ApiResponse<List<FenceValidationSessionAlertDto>>> sessionAlerts(
            @PathVariable Long farmId,
            @PathVariable Long sessionId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(reportService.sessionAlerts(farmId, sessionId)));
    }

    /** Natural-period alert review queue; repeated submissions upsert (§5.2 #9). */
    @PostMapping("/sessions/{sessionId}/alert-reviews")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN', 'WORKER')")
    public ResponseEntity<ApiResponse<FenceValidationAlertReviewDto>> reviewAlert(
            @PathVariable Long farmId,
            @PathVariable Long sessionId,
            @RequestBody FenceValidationAlertReviewRequest request) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(
                reportService.reviewAlert(farmId, sessionId, request, getCurrentUserId())));
    }

    /** Side-by-side metric deltas between two sessions of the same farm (§7.3). */
    @GetMapping("/sessions/compare")
    public ResponseEntity<ApiResponse<FenceValidationCompareDto>> compare(
            @PathVariable Long farmId,
            @RequestParam(required = false) Long a,
            @RequestParam(required = false) Long b) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(reportService.compare(farmId, a, b)));
    }

    /**
     * Spec §5.3: no active session is a normal empty state (200), not a 404 —
     * the app renders the banner empty instead of showing an error branch.
     */
    @GetMapping("/active")
    public ResponseEntity<ApiResponse<ActiveSessionDto>> getActive(@PathVariable Long farmId) {
        verifyFarmOwnership(farmId);
        return ResponseEntity.ok(ApiResponse.ok(service.getActive(farmId)));
    }
}
