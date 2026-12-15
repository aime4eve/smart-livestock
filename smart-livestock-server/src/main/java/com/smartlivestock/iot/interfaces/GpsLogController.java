package com.smartlivestock.iot.interfaces;

import com.smartlivestock.iot.application.GpsLogApplicationService;
import com.smartlivestock.iot.application.DeviceApplicationService;
import com.smartlivestock.iot.application.InstallationApplicationService;
import com.smartlivestock.iot.application.dto.GpsLogDto;
import com.smartlivestock.iot.application.dto.InstallationDto;
import com.smartlivestock.iot.application.dto.TrajectoryPointDto;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.domain.LivestockSpecies;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/farms/{farmId}")
@RequiredArgsConstructor
public class GpsLogController {

    private final GpsLogApplicationService gpsLogApplicationService;
    private final InstallationApplicationService installationApplicationService;
    private final DeviceApplicationService deviceApplicationService;
    private final RanchQueryPort ranchQueryPort;

    /**
     * GET /api/v1/farms/{farmId}/gps-logs/latest
     * Get latest GPS coordinates for all tracked livestock in a farm.
     */
    @GetMapping("/gps-logs/latest")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getLatestGps(
            @PathVariable Long farmId) {
        // Cross-context: get active installations → latest GPS per device
        List<GpsLogDto> latestLogs = installationApplicationService.findAllActive().stream()
                .map(inst -> gpsLogApplicationService.getByDevice(inst.deviceId()).stream()
                        // getByDevice returns newest-first; take the first row.
                        .findFirst()
                        .orElse(null))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        Map<String, Object> data = Map.of("items", latestLogs);
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    /**
     * Point budget for a request that names neither paging nor sampling
     * (GitLab issue #122). Mirrors the app trajectory sheet's slider budget.
     */
    public static final int DEFAULT_TRAJECTORY_POINTS = 500;

    /**
     * GET /api/v1/farms/{farmId}/livestock/{livestockId}/gps-logs
     * Get GPS history for a specific livestock.
     * Path: livestock -> installation -> device -> gps_logs
     *
     * <p>Every point carries the query-time trusted-trajectory verdict
     * (GitLab issue #29, additive fields — raw rows untouched, NIX-220). The
     * ruler is the animal's own: learned movement threshold, else species
     * ceiling (issue #23), resolved through the Ranch ACL port.
     *
     * <p>Request modes (GitLab issue #122 — the default used to return only
     * the oldest 100 rows of the window). A time window needs both bounds;
     * a lone {@code startTime} or {@code endTime} counts as no window.
     * <ul>
     *   <li>{@code sampleSize &gt; 0}: stride-sampled over the time window and
     *       returned whole (without a window, the device's whole history —
     *       unchanged); a value of 0 or less counts as not sent;</li>
     *   <li>{@code page} / {@code pageSize} present in the query: oldest-first
     *       paging, unchanged contract for clients that page on purpose;</li>
     *   <li>time window only: the whole window stride-sampled on a
     *       {@link #DEFAULT_TRAJECTORY_POINTS} point budget, first and last
     *       fix kept;</li>
     *   <li>no window, no paging: the newest {@link #DEFAULT_TRAJECTORY_POINTS}
     *       fixes of the device.</li>
     * </ul>
     */
    @GetMapping("/livestock/{livestockId}/gps-logs")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getLivestockGpsHistory(
            @PathVariable Long farmId,
            @PathVariable Long livestockId,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) Integer sampleSize,
            HttpServletRequest request) {
        // Ruler first (empty livestock → CATTLE ceiling, same fallback as
        // LivestockSpecies.fromCode) so an unknown id degrades gracefully.
        double maxSpeedMps = ranchQueryPort.findMovementThresholdMps(livestockId)
                .orElse(LivestockSpecies.CATTLE.normalMaxSpeedMps());
        boolean windowed = startTime != null && endTime != null;
        int currentPage = page != null ? page : 1;
        int size = pageSize != null ? pageSize : 100;
        // Paging intent is the parameter's presence, not its value: `page=`
        // has always fallen back to the default page and still paged.
        Map<String, String[]> query = request.getParameterMap();
        boolean paged = query.containsKey("page") || query.containsKey("pageSize");
        // Cross-context: livestock → active installation → device → GPS logs
        return installationApplicationService.getActiveInstallationByLivestock(livestockId)
                .map(inst -> {
                    Instant windowStart = windowed ? parseInstant(startTime) : null;
                    Instant windowEnd = windowed ? parseInstant(endTime) : null;
                    Long deviceId = inst.deviceId();
                    List<TrajectoryPointDto> logs;
                    boolean returnedWhole;
                    if (sampleSize != null && sampleSize > 0) {
                        // Explicit sampling: the sample IS the page.
                        logs = gpsLogApplicationService.getTrustedTrajectory(
                                deviceId, windowStart, windowEnd, sampleSize, maxSpeedMps);
                        returnedWhole = true;
                    } else if (paged) {
                        logs = gpsLogApplicationService.getTrustedTrajectory(
                                deviceId, windowStart, windowEnd, null, maxSpeedMps);
                        returnedWhole = false;
                    } else if (windowed) {
                        logs = gpsLogApplicationService.getTrustedTrajectory(
                                deviceId, windowStart, windowEnd,
                                DEFAULT_TRAJECTORY_POINTS, maxSpeedMps);
                        returnedWhole = true;
                    } else {
                        logs = gpsLogApplicationService.getRecentTrustedTrajectory(
                                deviceId, DEFAULT_TRAJECTORY_POINTS, maxSpeedMps);
                        returnedWhole = true;
                    }
                    if (returnedWhole) {
                        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                                "items", logs,
                                "total", logs.size()
                        )));
                    }
                    int total = logs.size();
                    int fromIndex = Math.min((currentPage - 1) * size, total);
                    int toIndex = Math.min(fromIndex + size, total);

                    Map<String, Object> data = Map.of(
                            "items", logs.subList(fromIndex, toIndex),
                            "page", currentPage,
                            "pageSize", size,
                            "total", total
                    );
                    return ResponseEntity.ok(ApiResponse.ok(data));
                })
                .orElseGet(() -> ResponseEntity.ok(ApiResponse.ok(Map.of(
                        "items", List.of(), "page", currentPage, "pageSize", size, "total", 0
                ))));
    }

    // Handle both "Z" suffix and "+00:00" offset formats; URL encoding
    // may turn "+" into a space, so normalize before parsing.
   private static Instant parseInstant(String value) {
       String normalized = value.trim().replace(" ", "+");
       return Instant.parse(normalized);
   }

    /**
     * GET /api/v1/farms/{farmId}/devices/{deviceId}/gps-logs
     * Get GPS history for a specific device (no livestock binding required).
     * Used by the device overview "view trajectory" button for unbound devices.
     *
     * <p>Same trusted-trajectory verdict as the livestock endpoint (issue #29);
     * an unbound device has no species/profile, so it keeps the legacy CATTLE
     * ceiling — the same default {@code LivestockSpecies.fromCode(null)} uses.
     */
    @GetMapping("/devices/{deviceId}/gps-logs")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDeviceGpsHistory(
            @PathVariable Long farmId,
            @PathVariable Long deviceId,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime,
            @RequestParam(required = false) Integer sampleSize) {
        var deviceType = DeviceType.valueOf(
                deviceApplicationService.getDevice(deviceId).deviceType());
        if (!deviceType.supportsGps()) {
            throw new ApiException(ErrorCode.STATE_CONFLICT,
                    "error.deviceGpsUnsupported", new Object[]{deviceType.name()});
        }
        boolean windowed = startTime != null && endTime != null;
        List<TrajectoryPointDto> logs = gpsLogApplicationService.getTrustedTrajectory(
                deviceId,
                windowed ? parseInstant(startTime) : null,
                windowed ? parseInstant(endTime) : null,
                sampleSize,
                LivestockSpecies.CATTLE.normalMaxSpeedMps());
        return ResponseEntity.ok(ApiResponse.ok(Map.of("items", logs, "total", logs.size())));
    }
}
