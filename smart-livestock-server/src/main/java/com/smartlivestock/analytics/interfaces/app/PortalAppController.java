package com.smartlivestock.analytics.interfaces.app;

import com.smartlivestock.analytics.application.service.AnalyticsApplicationService;
import com.smartlivestock.analytics.domain.port.IdentityQueryPort;
import com.smartlivestock.analytics.domain.port.dto.ApiKeyInfo;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/portal/keys")
@RequiredArgsConstructor
public class PortalAppController {

    private final IdentityQueryPort identityQueryPort;
    private final AnalyticsApplicationService analyticsService;

    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> listMyKeys(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        Long tenantId = requireTenant();
        List<ApiKeyInfo> keys = identityQueryPort.listApiKeysByTenant(tenantId);

        List<Map<String, Object>> items = keys.stream()
                .map(this::toSummary)
                .toList();

        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "items", items, "page", page, "pageSize", pageSize, "total", items.size())));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> createKey(@RequestBody Map<String, Object> body) {
        Long tenantId = requireTenant();
        String name = (String) body.getOrDefault("name", "默认 Key");
        String scopes = (String) body.getOrDefault("scopes", "livestock:read,fence:read,alert:read");
        int rpm = body.get("requestsPerMinute") != null ? ((Number) body.get("requestsPerMinute")).intValue() : 60;
        int dailyQuota = body.get("dailyQuota") != null ? ((Number) body.get("dailyQuota")).intValue() : 20000;
        String description = (String) body.get("description");

        Map<String, Object> created = identityQueryPort.createApiKey(tenantId, name, scopes, rpm, dailyQuota, description);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", created.get("id"));
        response.put("keyName", created.get("keyName"));
        response.put("prefix", created.get("prefix"));
        response.put("rawKey", created.get("rawKey"));
        response.put("scopes", created.get("scopes"));
        response.put("requestsPerMinute", created.get("requestsPerMinute"));
        response.put("dailyQuota", created.get("dailyQuota"));
        response.put("status", created.get("status"));
        response.put("description", description);
        response.put("createdAt", created.get("createdAt"));
        response.put("warning", created.get("warning"));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @PutMapping("/{keyId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateKey(
            @PathVariable Long keyId, @RequestBody Map<String, Object> body) {
        Long tenantId = requireTenant();
        ApiKeyInfo key = identityQueryPort.findApiKeyById(keyId).orElse(null);
        if (key == null) return ResponseEntity.status(404).body(ApiResponse.error(com.smartlivestock.shared.common.ErrorCode.RESOURCE_NOT_FOUND, "API Key not found"));
        ensureOwnership(key.tenantId(), tenantId, key.id());

        String name = (String) body.get("name");
        String description = (String) body.get("description");
        String newName = name != null ? name : key.keyName();
        String newDesc = description != null ? description : key.description();
        ApiKeyInfo updated = new ApiKeyInfo(key.id(), key.tenantId(), key.keyValue(), newName, key.keyPrefix(),
                key.status(), key.scopes(), key.requestsPerMinute(), key.dailyQuota(), newDesc, key.createdAt(), key.lastUsedAt());

        identityQueryPort.saveApiKey(updated);
        return ResponseEntity.ok(ApiResponse.ok(toSummary(updated)));
    }

    @PutMapping("/{keyId}/status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> toggleStatus(
            @PathVariable Long keyId, @RequestBody Map<String, String> body) {
        Long tenantId = requireTenant();
        String status = body.get("status");
        if (!"active".equals(status) && !"disabled".equals(status)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "status 必须为 active 或 disabled");
        }

        ApiKeyInfo key = identityQueryPort.findApiKeyById(keyId).orElse(null);
        if (key == null) return ResponseEntity.status(404).body(ApiResponse.error(com.smartlivestock.shared.common.ErrorCode.RESOURCE_NOT_FOUND, "API Key not found"));
        ensureOwnership(key.tenantId(), tenantId, key.id());

        // GitLab #45/#46: keep this entry point consistent with /admin/api-keys.
        // Disabling is reversible (DISABLED); enabling is refused for a revoked
        // key because its secret may have leaked.
        if ("REVOKED".equals(key.status())) {
            throw new ApiException(ErrorCode.STATE_CONFLICT,
                    "disabled".equals(status)
                            ? "error.apiKeyRevokedCannotChange"
                            : "error.apiKeyRevokedCannotEnable");
        }
        String nextStatus = "disabled".equals(status) ? "DISABLED" : "ACTIVE";
        ApiKeyInfo updated = new ApiKeyInfo(key.id(), key.tenantId(), key.keyValue(), key.keyName(), key.keyPrefix(),
                nextStatus, key.scopes(), key.requestsPerMinute(), key.dailyQuota(), key.description(), key.createdAt(), key.lastUsedAt());
        identityQueryPort.saveApiKey(updated);

        return ResponseEntity.ok(ApiResponse.ok(Map.of("id", keyId, "status", nextStatus)));
    }

    @DeleteMapping("/{keyId}")
    public ResponseEntity<ApiResponse<Void>> deleteKey(@PathVariable Long keyId) {
        Long tenantId = requireTenant();
        ApiKeyInfo key = identityQueryPort.findApiKeyById(keyId).orElse(null);
        if (key == null) return ResponseEntity.status(404).body(ApiResponse.error(com.smartlivestock.shared.common.ErrorCode.RESOURCE_NOT_FOUND, "API Key not found"));
        ensureOwnership(key.tenantId(), tenantId, key.id());
        identityQueryPort.deleteApiKey(keyId);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @GetMapping("/{keyId}/usage")
    public ResponseEntity<ApiResponse<Object>> getKeyUsage(
            @PathVariable Long keyId,
            @RequestParam LocalDate from,
            @RequestParam LocalDate to) {
        Long tenantId = requireTenant();
        ApiKeyInfo key = identityQueryPort.findApiKeyById(keyId).orElse(null);
        if (key == null) return ResponseEntity.status(404).body(ApiResponse.error(com.smartlivestock.shared.common.ErrorCode.RESOURCE_NOT_FOUND, "API Key not found"));
        ensureOwnership(key.tenantId(), tenantId, key.id());
        return ResponseEntity.ok(ApiResponse.ok(
                analyticsService.getApiKeyOverview(tenantId, keyId, from, to)));
    }

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<Object>> dashboard(
            @RequestParam LocalDate from,
            @RequestParam LocalDate to) {
        Long tenantId = requireTenant();
        return ResponseEntity.ok(ApiResponse.ok(
                analyticsService.getTenantOverview(tenantId, from, to)));
    }

    private Long requireTenant() {
        Long tid = TenantContext.getCurrentTenant();
        if (tid == null) throw new ApiException(ErrorCode.AUTH_INVALID_TOKEN, "无法识别租户");
        return tid;
    }

    private void ensureOwnership(Long keyTenantId, Long sessionTenantId, Long keyId) {
        if (!keyTenantId.equals(sessionTenantId)) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权操作此 API Key");
        }
    }

    private Map<String, Object> toSummary(ApiKeyInfo k) {
        return Map.<String, Object>of(
                "id", k.id(),
                "keyName", k.keyName() != null ? k.keyName() : "",
                "prefix", k.keyPrefix() != null ? k.keyPrefix() : "",
                "status", k.status() != null ? k.status() : "",
                "scopes", k.scopes() != null ? k.scopes() : "",
                "requestsPerMinute", k.requestsPerMinute() != null ? k.requestsPerMinute() : 0,
                "dailyQuota", k.dailyQuota() != null ? k.dailyQuota() : 0,
                "description", k.description() != null ? k.description() : "",
                "createdAt", k.createdAt() != null ? k.createdAt().toString() : "",
                "lastUsedAt", k.lastUsedAt() != null ? k.lastUsedAt().toString() : ""
        );
    }
}
