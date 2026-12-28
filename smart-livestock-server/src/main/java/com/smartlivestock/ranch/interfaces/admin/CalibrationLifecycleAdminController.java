package com.smartlivestock.ranch.interfaces.admin;

import com.smartlivestock.ranch.application.quality.CalibrationLifecycleAdminService;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Platform-admin calibration lifecycle endpoints (lifecycle plan 2026-12-19
 * Task 6, spec §3.2 A5/A6): hardware-event invalidation registration and
 * the manual trust-start correction entry.
 *
 * <p>Guard is doubly declarative (review P2-4 / OQ8 ruling): a class-level
 * {@code @PreAuthorize("hasRole('PLATFORM_ADMIN')")} (the role the Spring
 * Security filter chain enforces — NOT B2B_ADMIN, the repo has no
 * super-admin role) plus an explicit in-body re-check mirroring
 * {@code DeviceAlertAdminController}, because standalone MockMvc (the test
 * harness for the 403 assertions) does not evaluate {@code @PreAuthorize}.
 * If tenant-level admins are ever granted access, in-body device-ownership
 * validation (requireDeviceInTenant pattern) becomes mandatory — the
 * service intentionally has NO tenant filter today.</p>
 */
@RestController
@RequestMapping("/api/v1/admin/devices")
@RequiredArgsConstructor
@PreAuthorize("hasRole('PLATFORM_ADMIN')")
public class CalibrationLifecycleAdminController {

    private final CalibrationLifecycleAdminService adminService;

    /**
     * POST /api/v1/admin/devices/{deviceId}/calibration/invalidation
     * body: {"reason": "HARDWARE_SWAP|FIRMWARE_UPGRADE|LOCATION_PARAM_CHANGE|MANUAL",
     *        "operator": "who-and-why audit marker"}
     * Invalidates EVERY COMPLETED session of the device (review S2), resets
     * effective_since to the event moment (writer 2, spec §2.1), recomputes
     * the quality row, and writes the audit log (review S7).
     */
    @PostMapping("/{deviceId}/calibration/invalidation")
    public ResponseEntity<ApiResponse<Map<String, Object>>> invalidate(
            @PathVariable Long deviceId,
            @RequestBody Map<String, Object> body) {
        requirePlatformAdmin();
        String reason = text(body.get("reason"));
        String operator = text(body.get("operator"));
        CalibrationLifecycleAdminService.InvalidationResult result =
                adminService.invalidate(deviceId, reason, operator, currentUserId());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("deviceId", result.deviceId());
        data.put("invalidatedCount", result.invalidatedCount());
        data.put("effectiveSince", result.effectiveSince() == null ? null : result.effectiveSince().toString());
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    /**
     * PUT /api/v1/admin/devices/{deviceId}/calibration/trust-start
     * body: {"since": "2026-12-19T00:00:00Z"} — set; "since": null (or
     * omitted) — CLEAR the column (review P2-3, the §4.3 rollback hatch).
     * Future values answer 400 before any write (review S4); values before
     * the 2026-12-18 12:00 UTC floor are clamped to it.
     */
    @PutMapping("/{deviceId}/calibration/trust-start")
    public ResponseEntity<ApiResponse<Map<String, Object>>> setTrustStart(
            @PathVariable Long deviceId,
            @RequestBody Map<String, Object> body) {
        requirePlatformAdmin();
        String operator = text(body.get("operator"));
        Instant since = parseSince(body.get("since"));
        CalibrationLifecycleAdminService.TrustStartResult result =
                adminService.setTrustStart(deviceId, since, operator, currentUserId());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("deviceId", result.deviceId());
        data.put("effectiveSince", result.effectiveSince() == null ? null : result.effectiveSince().toString());
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    /**
     * POST /api/v1/admin/devices/{deviceId}/calibration/recompute
     * body: {"operator": "who-and-why audit marker"}
     * T1-A3: synchronous recompute of the persisted quality row (the
     * persisted layer is otherwise refreshed only by the nightly job or a
     * session finish). Idempotent; writes the audit log.
     */
    @PostMapping("/{deviceId}/calibration/recompute")
    public ResponseEntity<ApiResponse<Map<String, Object>>> recompute(
            @PathVariable Long deviceId,
            @RequestBody Map<String, Object> body) {
        requirePlatformAdmin();
        String operator = text(body.get("operator"));
        CalibrationLifecycleAdminService.RecomputeResult result =
                adminService.recompute(deviceId, operator, currentUserId());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("deviceId", result.deviceId());
        data.put("source", result.source());
        data.put("confidence", result.confidence());
        data.put("eP95M", result.eP95M());
        data.put("eP50M", result.eP50M());
        data.put("eStaticM", result.eStaticM());
        data.put("eStaticSource", result.eStaticSource());
        data.put("sampleCount", result.sampleCount());
        data.put("restSampleCount", result.restSampleCount());
        data.put("windowStart", result.windowStart() == null ? null : result.windowStart().toString());
        data.put("windowEnd", result.windowEnd() == null ? null : result.windowEnd().toString());
        data.put("effectiveSince", result.effectiveSince() == null ? null : result.effectiveSince().toString());
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    /** null-tolerant: an absent or explicit-null "since" both clear (P2-3). */
    private static Instant parseSince(Object raw) {
        if (raw == null) {
            return null;
        }
        try {
            return Instant.parse(raw.toString());
        } catch (DateTimeParseException e) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.trustStartInvalidFormat", new Object[]{raw});
        }
    }

    private static String text(Object raw) {
        return raw == null ? null : raw.toString();
    }

    /** Explicit in-body guard: standalone MockMvc does not enforce @PreAuthorize. */
    private static void requirePlatformAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getAuthorities().stream()
                .noneMatch(a -> a.getAuthority().equals("ROLE_PLATFORM_ADMIN"))) {
            throw new AccessDeniedException("platform admin only");
        }
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Long userId) {
            return userId;
        }
        return null;
    }
}
