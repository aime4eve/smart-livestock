package com.smartlivestock.iot.interfaces;

import com.smartlivestock.iot.application.DeviceApplicationService;
import com.smartlivestock.iot.application.DeviceHealthScoreService;
import com.smartlivestock.iot.application.command.RegisterDeviceCommand;
import com.smartlivestock.iot.application.command.UpdateDeviceCommand;
import com.smartlivestock.iot.application.dto.DeviceDto;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.interfaces.support.AppResourceOwnershipGuard;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/farms/{farmId}/devices")
@RequiredArgsConstructor
public class DeviceController {

    private final DeviceApplicationService deviceApplicationService;
    private final DeviceHealthScoreService deviceHealthScoreService;
    private final AppResourceOwnershipGuard appResourceOwnershipGuard;

    /**
     * GET /api/v1/farms/{farmId}/devices
     * List devices for a farm (currently by tenant, farm filtering TBD).
     *
     * <p>A3 (lifecycle plan 2026-12-19 Task 7, spec §3.2 A3): rows carry the
     * four-state {@code calibrationStatus} (+ {@code lastSessionAt},
     * {@code eStaticSource}) derived through the calibration query port —
     * the derivation reads the session table, so unbound pickers see the
     * badge too. The filling happens in
     * {@code DeviceApplicationService#listByTenant}.</p>
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> listDevices(
            @PathVariable Long farmId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "false") boolean unboundOnly) {
        Long tenantId = TenantContext.getCurrentTenant();
        var result = deviceApplicationService.listByTenant(tenantId, keyword, unboundOnly, page, pageSize);
        Map<String, Object> data = Map.of(
                "items", result.items(),
                "page", result.page(),
                "pageSize", result.pageSize(),
                "total", result.total()
        );
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    /**
     * POST /api/v1/farms/{farmId}/devices
     * Register a new device.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<DeviceDto>> registerDevice(
            @PathVariable Long farmId,
            @RequestBody Map<String, Object> body) {
        Long tenantId = TenantContext.getCurrentTenant();
        String deviceCode = (String) body.get("deviceCode");
        String serialNo = (String) body.get("serialNo");
        String devEui = (String) body.get("devEui");

        // i18n validation: deviceCode is required
        if (deviceCode == null || deviceCode.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.deviceCodeRequired");
        }
        // serialNo and devEui: at least one must be provided
        if ((serialNo == null || serialNo.isBlank()) && (devEui == null || devEui.isBlank())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.deviceSnOrEuiRequired");
        }

        String deviceTypeStr = (String) body.get("deviceType");
        // API contract uses lowercase snake_case like "device_tracker"
        // Domain enum uses uppercase like "TRACKER"
        DeviceType deviceType = resolveDeviceType(deviceTypeStr);
        RegisterDeviceCommand command = new RegisterDeviceCommand(
                deviceCode,
                deviceType,
                tenantId,
                devEui,
                serialNo
        );
        DeviceDto device = deviceApplicationService.registerDevice(command);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(device));
    }

    /**
     * GET /api/v1/farms/{farmId}/devices/{deviceId}
     * Get device detail.
     */
    @GetMapping("/{deviceId}")
    public ResponseEntity<ApiResponse<DeviceDto>> getDevice(
            @PathVariable Long farmId,
            @PathVariable Long deviceId) {
        appResourceOwnershipGuard.requireDeviceInTenant(deviceId);
        DeviceDto device = deviceApplicationService.getDevice(deviceId);
        return ResponseEntity.ok(ApiResponse.ok(device));
    }

    /**
     * PUT /api/v1/farms/{farmId}/devices/{deviceId}
     * Update device info.
     */
    @PutMapping("/{deviceId}")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<DeviceDto>> updateDevice(
            @PathVariable Long farmId,
            @PathVariable Long deviceId,
            @RequestBody Map<String, Object> body) {
        appResourceOwnershipGuard.requireDeviceInTenant(deviceId);
       // Current service only supports register/get/list/activate/decommission.
       // Return current device for now. Full update will be added when needed.
        UpdateDeviceCommand command = new UpdateDeviceCommand(
                (String) body.get("deviceCode"),
                (String) body.get("devEui")
        );
        DeviceDto device = deviceApplicationService.updateDevice(deviceId, command);
       return ResponseEntity.ok(ApiResponse.ok(device));
    }

    /**
     * PUT /api/v1/farms/{farmId}/devices/{deviceId}/activate
     * Activate device (inventory -> active).
     */
    @PutMapping("/{deviceId}/activate")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<DeviceDto>> activateDevice(
            @PathVariable Long farmId,
            @PathVariable Long deviceId) {
        appResourceOwnershipGuard.requireDeviceInTenant(deviceId);
        DeviceDto device = deviceApplicationService.activateDevice(deviceId);
        return ResponseEntity.ok(ApiResponse.ok(device));
    }

    /**
     * GET /api/v1/farms/{farmId}/devices/{deviceId}/health
     * Get device health score + dimensional breakdown.
     */
    @GetMapping("/{deviceId}/health")
    public ResponseEntity<ApiResponse<DeviceHealthScoreService.DeviceHealthScore>> getDeviceHealth(
            @PathVariable Long farmId,
            @PathVariable Long deviceId) {
        appResourceOwnershipGuard.requireDeviceInTenant(deviceId);
        return ResponseEntity.ok(ApiResponse.ok(deviceHealthScoreService.calculate(deviceId)));
    }

    /**
     * POST /api/v1/farms/{farmId}/devices/{deviceId}/register-platform
     * Phase 3: Register device with agentic-middle-platform.
     */
    @PostMapping("/{deviceId}/register-platform")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<DeviceDto>> registerWithPlatform(
            @PathVariable Long farmId,
            @PathVariable Long deviceId) {
        appResourceOwnershipGuard.requireDeviceInTenant(deviceId);
        DeviceDto device = deviceApplicationService.registerWithPlatform(deviceId);
        return ResponseEntity.ok(ApiResponse.ok(device));
    }

    /**
    * PUT /api/v1/farms/{farmId}/devices/{deviceId}/decommission
     * Decommission device.
     */
    @PutMapping("/{deviceId}/decommission")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<DeviceDto>> decommissionDevice(
            @PathVariable Long farmId,
            @PathVariable Long deviceId) {
        appResourceOwnershipGuard.requireDeviceInTenant(deviceId);
        deviceApplicationService.decommissionDevice(deviceId);
        DeviceDto device = deviceApplicationService.getDevice(deviceId);
        return ResponseEntity.ok(ApiResponse.ok(device));
    }

    /**
     * DELETE /api/v1/farms/{farmId}/devices/{deviceId}
     * Soft-delete device: auto-unbind active installation, keep history.
     */
    @DeleteMapping("/{deviceId}")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteDevice(
            @PathVariable Long farmId,
            @PathVariable Long deviceId) {
        appResourceOwnershipGuard.requireDeviceInTenant(deviceId);
        deviceApplicationService.deleteDevice(deviceId, getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    private Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getPrincipal() == null) {
            throw new ApiException(ErrorCode.AUTH_INVALID_TOKEN, "未认证");
        }
        return (Long) authentication.getPrincipal();
    }

    private DeviceType resolveDeviceType(String input) {
        if (input == null) return DeviceType.TRACKER;
        // API sends "device_tracker" or "tracker" — normalize to enum name
        String normalized = input.toUpperCase().replace("DEVICE_", "");
        try {
            return DeviceType.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            // Issue #67 / M3: an unknown deviceType is a client error (400),
            // not a silent fallback to TRACKER.
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.deviceTypeInvalid", new Object[]{input});
        }
    }
}
