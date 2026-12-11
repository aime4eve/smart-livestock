package com.smartlivestock.iot.interfaces;

import com.smartlivestock.iot.application.InstallationApplicationService;
import com.smartlivestock.iot.application.command.InstallDeviceCommand;
import com.smartlivestock.iot.application.dto.InstallationDto;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.iot.domain.port.dto.LivestockInfo;
import com.smartlivestock.iot.interfaces.support.AppResourceOwnershipGuard;
import com.smartlivestock.ranch.interfaces.support.AppOwnershipGuard;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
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
@RequestMapping("/api/v1/farms/{farmId}/installations")
@RequiredArgsConstructor
public class InstallationController {

    private final InstallationApplicationService installationApplicationService;
    private final RanchQueryPort ranchQueryPort;
    private final AppResourceOwnershipGuard appResourceOwnershipGuard;
    private final AppOwnershipGuard appOwnershipGuard;

    /**
     * GET /api/v1/farms/{farmId}/installations
     * List installations for a farm. When livestockId is provided, only that
     * livestock's installations are returned (unpaged semantics preserved via
     * the same in-memory window).
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> listInstallations(
            @PathVariable Long farmId,
            @RequestParam(required = false) Long livestockId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        // #60 gap: a livestockId query param can address another farm's row
        // because the farm-scope interceptor only validates the path farm.
        // Prove the livestock belongs to the path farm (uniform 404 otherwise).
        if (livestockId != null) {
            appOwnershipGuard.requireLivestockInFarm(livestockId, farmId);
        }
        List<Long> livestockIds = livestockId != null
                ? List.of(livestockId)
                : ranchQueryPort.findAllByFarmId(farmId).stream()
                        .map(LivestockInfo::id).toList();
        List<InstallationDto> all = installationApplicationService.findByLivestockIds(livestockIds);
        int total = all.size();
        int from = Math.min((page - 1) * pageSize, total);
        int to = Math.min(from + pageSize, total);
        List<InstallationDto> items = all.subList(from, to);

        Map<String, Object> data = Map.of(
                "items", items,
                "page", page,
                "pageSize", pageSize,
                "total", total
        );
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    /**
     * POST /api/v1/farms/{farmId}/installations
     * Install a device onto a livestock.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<InstallationDto>> installDevice(
            @PathVariable Long farmId,
            @RequestBody Map<String, Object> body) {
        Long operatorId = getCurrentUserId();
        Long deviceId = toLong(body.get("deviceId"));
        Long livestockId = toLong(body.get("livestockId"));
        // Missing ids answer 400 BEFORE the ownership guards — otherwise a
        // null id would surface as a 500 from Spring Data findById(null)
        // (a behaviour change introduced when the guards landed; #61 family:
        // bad requests must not 500).
        if (deviceId == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "deviceId 不能为空");
        }
        if (livestockId == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "livestockId 不能为空");
        }
        // GitLab #60: the device must belong to the current tenant AND the
        // livestock to the path farm — both checked before the service runs,
        // so a foreign device can never be bound to own livestock (or vice
        // versa). 404 semantics, existence not revealed.
        appResourceOwnershipGuard.requireDeviceInTenant(deviceId);
        appOwnershipGuard.requireLivestockInFarm(livestockId, farmId);
        InstallDeviceCommand command = new InstallDeviceCommand(deviceId, livestockId, operatorId);
        InstallationDto installation = installationApplicationService.install(command);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(installation));
    }

    /**
     * GET /api/v1/farms/{farmId}/installations/{installationId}
     * Get installation detail.
     */
    @GetMapping("/{installationId}")
    public ResponseEntity<ApiResponse<InstallationDto>> getInstallation(
            @PathVariable Long farmId,
            @PathVariable Long installationId) {
        appResourceOwnershipGuard.requireInstallationInFarm(installationId, farmId);
        InstallationDto installation = installationApplicationService.findById(installationId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "安装记录不存在: " + installationId));
        return ResponseEntity.ok(ApiResponse.ok(installation));
    }

    /**
     * PUT /api/v1/farms/{farmId}/installations/{installationId}/uninstall
     * Uninstall (remove) a device from a livestock.
     */
    @PutMapping("/{installationId}/uninstall")
    @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')")
    public ResponseEntity<ApiResponse<InstallationDto>> uninstallDevice(
            @PathVariable Long farmId,
            @PathVariable Long installationId) {
        appResourceOwnershipGuard.requireInstallationInFarm(installationId, farmId);
        InstallationDto result = installationApplicationService.removeById(installationId);
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    private Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getPrincipal() == null) {
            throw new ApiException(ErrorCode.AUTH_INVALID_TOKEN, "未认证");
        }
        return (Long) authentication.getPrincipal();
    }

    private Long toLong(Object value) {
        if (value == null) return null;
        if (value instanceof Long l) return l;
        if (value instanceof Number n) return n.longValue();
        return Long.valueOf(value.toString());
    }
}
