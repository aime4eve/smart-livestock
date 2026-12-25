package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.dto.AlertWorkbenchDto.WorkbenchResponse;
import com.smartlivestock.ranch.application.service.AlertWorkbenchService;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/farms/{farmId}")
@RequiredArgsConstructor
public class AlertWorkbenchController {

    private static final Set<String> BUCKETS = Set.of("all", "immediate", "field", "observe", "resolved");
    private static final Set<String> ASSETS = Set.of("all", "livestock", "herd", "fence", "device");
    private static final Set<String> ALERT_TYPES = Arrays.stream(AlertType.values())
            .map(Enum::name)
            .collect(Collectors.toUnmodifiableSet());

    private final AlertWorkbenchService workbenchService;

    @GetMapping("/alerts/workbench")
    public ApiResponse<WorkbenchResponse> workbench(
            @PathVariable Long farmId,
            @RequestParam(defaultValue = "all") String bucket,
            @RequestParam(defaultValue = "all") String asset,
            @RequestParam(required = false) Long fenceId,
            @RequestParam(required = false) String types,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "50") int pageSize) {
        if (!BUCKETS.contains(bucket)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "validation.bucket.invalid");
        }
        List<String> assets = Arrays.stream(asset.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .toList();
        if (assets.isEmpty()) assets = List.of("all");
        if (assets.stream().anyMatch(value -> !ASSETS.contains(value))) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "validation.asset.invalid");
        }
        Set<String> typeFilter = parseTypes(types);
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Long userId = authentication == null || !(authentication.getPrincipal() instanceof Long id) ? null : id;
        return ApiResponse.ok(workbenchService.workbench(
                farmId, userId, bucket, assets, fenceId, typeFilter, page, pageSize));
    }

    /**
     * Optional alert-type filter (spec §6 workbench, #34 exit-entry): comma
     * separated type names, case-insensitive; absent or blank = no filter,
     * behaviour unchanged. Unknown names are a client error, same style as
     * the bucket validation. The bucket summary in the response is computed
     * before this filter is applied, so it is unaffected.
     */
    private Set<String> parseTypes(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        Set<String> parsed = Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(value -> value.toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());
        if (parsed.isEmpty()) {
            return null;
        }
        if (!ALERT_TYPES.containsAll(parsed)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "validation.types.invalid");
        }
        return parsed;
    }
}
