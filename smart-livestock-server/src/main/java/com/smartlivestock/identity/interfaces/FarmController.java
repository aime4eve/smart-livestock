package com.smartlivestock.identity.interfaces;

import com.smartlivestock.identity.application.FarmApplicationService;
import com.smartlivestock.identity.application.FarmRoleGate;
import com.smartlivestock.identity.application.command.CreateFarmCommand;
import com.smartlivestock.identity.application.dto.FarmDto;
import com.smartlivestock.identity.domain.model.Farm;
import com.smartlivestock.identity.domain.model.User;
import com.smartlivestock.identity.domain.repository.UserFarmAssignmentRepository;
import com.smartlivestock.identity.domain.repository.UserRepository;
import com.smartlivestock.identity.infrastructure.persistence.entity.UserFarmAssignmentJpaEntity;
import com.smartlivestock.identity.domain.model.Coordinate;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.security.SwitchedContext;
import com.smartlivestock.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class FarmController {

    private final FarmApplicationService farmApplicationService;
    private final UserRepository userRepository;
    private final UserFarmAssignmentRepository userFarmAssignmentRepository;
    private final FarmRoleGate farmRoleGate;

    @GetMapping("/farms")
    public ResponseEntity<ApiResponse<Map<String, Object>>> listFarms() {
        Long tenantId = TenantContext.getCurrentTenant();
        // Caller-scoped per #119: owner/worker → farms with an ACTIVE
        // membership row; b2b_admin → whole non-deleted tenant; switched
        // super-admin context keeps its tenant-wide semantics.
        List<FarmDto> farms = farmApplicationService.listFarmsForCaller(tenantId);
        Map<String, Object> data = Map.of(
                "items", farms,
                "page", 1,
                "pageSize", farms.size(),
                "total", farms.size()
        );
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    @SuppressWarnings("unchecked")
    @PostMapping("/farms")
    public ResponseEntity<ApiResponse<FarmDto>> createFarm(@RequestBody Map<String, Object> body) {
        Long userId = getCurrentUserId();

        // Authorization follows the token authorities (JwtAuthenticationFilter),
        // never the stored user row: a super-admin OWNER/B2B_ADMIN context must
        // pass exactly like a real user (design 2026-10-19 §4.5). The
        // downstream autoAssignOwner still checks the stored row, so a context
        // entry never lands in the tenant's member assignments.
        boolean isOwnerContext = hasAuthority("ROLE_OWNER");
        if (!isOwnerContext && !hasAuthority("ROLE_B2B_ADMIN")) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅 owner 或 b2b_admin 可创建牧场");
        }

        String name = (String) body.get("name");
        if (name == null || name.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "牧场名称不能为空");
        }

        Long tenantId = TenantContext.getCurrentTenant();
        List<FarmDto> existingFarms = farmApplicationService.listFarms(tenantId);
        boolean duplicate = existingFarms.stream()
                .anyMatch(f -> name.equals(f.name()));
        if (duplicate) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "牧场名称已存在");
        }

        List<Coordinate> boundaryVertices = null;
        if (body.get("boundaryVertices") != null) {
            boundaryVertices = parseVertices(body.get("boundaryVertices"));
        }

        CreateFarmCommand command = new CreateFarmCommand(
                name,
                toBigDecimal(body.get("latitude")),
                toBigDecimal(body.get("longitude")),
                toBigDecimal(body.get("areaHectares")),
                boundaryVertices,
                (String) body.get("timezone")
        );
        Long ownerId = null;
        if (body.get("ownerId") != null) {
            ownerId = ((Number) body.get("ownerId")).longValue();
        } else if (isOwnerContext) {
            ownerId = userId;
        }
        FarmDto farm = farmApplicationService.createFarm(tenantId, command, ownerId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(farm));
    }

    private boolean hasAuthority(String required) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> required.equals(a.getAuthority()));
    }

    @GetMapping("/farms/{farmId}")
    public ResponseEntity<ApiResponse<FarmDto>> getFarm(@PathVariable Long farmId) {
        FarmDto farm = farmApplicationService.getFarm(farmId);
        return ResponseEntity.ok(ApiResponse.ok(farm));
    }

    @PutMapping("/farms/{farmId}")
    public ResponseEntity<ApiResponse<FarmDto>> updateFarm(
            @PathVariable Long farmId,
            @RequestBody Map<String, Object> body) {
        farmRoleGate.requireFarmAdmin(farmId);
        Farm farm = farmApplicationService.getFarmEntity(farmId);
        if (body.get("name") != null) {
            String name = (String) body.get("name");
            if (!name.isBlank()) farm.setName(name);
        }
        if (body.get("latitude") != null) {
            farm.setLatitude(toBigDecimal(body.get("latitude")));
        }
        if (body.get("longitude") != null) {
            farm.setLongitude(toBigDecimal(body.get("longitude")));
        }
        if (body.get("areaHectares") != null) {
            farm.setAreaHectares(toBigDecimal(body.get("areaHectares")));
        }
        if (body.get("timezone") != null) {
            farm.setTimezone(com.smartlivestock.identity.application.TenantApplicationService
                    .normalizeTimezone((String) body.get("timezone")));
        }
        FarmDto saved = farmApplicationService.updateFarmEntity(farm);
        return ResponseEntity.ok(ApiResponse.ok(saved));
    }

    @GetMapping("/farms/{farmId}/members")
    public ResponseEntity<ApiResponse<Map<String, Object>>> listMembers(@PathVariable Long farmId) {
        farmRoleGate.requireFarmMember(farmId);
        List<UserFarmAssignmentJpaEntity> assignments =
                userFarmAssignmentRepository.findByFarmIdAndStatus(farmId, "ACTIVE");

        // Workers see a trimmed roster: identity + farm role + assignment time
        // only — no phone (ruling 2026-12 #62 review). Owners, B2B admins and
        // switched-context sessions get the full existing fields.
        boolean trimForWorker = hasAuthority("ROLE_WORKER") && !SwitchedContext.isCurrent();
        List<Map<String, Object>> items = assignments.stream().map(a -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("userId", a.getUserId());
            item.put("farmId", a.getFarmId());
            item.put("assignedAt", a.getCreatedAt() != null ? a.getCreatedAt().toString() : null);
            if (trimForWorker) {
                item.put("farmRole", a.getRole());
            } else {
                item.put("role", a.getRole());
                item.put("status", a.getStatus());
            }
            userRepository.findById(a.getUserId()).ifPresent(user -> {
                item.put("name", user.getName());
                if (!trimForWorker) {
                    item.put("phone", user.getPhone());
                }
            });
            return item;
        }).toList();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        data.put("page", 1);
        data.put("pageSize", items.size());
        data.put("total", items.size());
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    @PostMapping("/farms/{farmId}/members")
    public ResponseEntity<ApiResponse<Map<String, Object>>> addMember(
            @PathVariable Long farmId,
            @RequestBody Map<String, String> body) {
        farmRoleGate.requireFarmAdmin(farmId);
        Long userId = Long.valueOf(body.get("userId"));
        String role = body.getOrDefault("role", "WORKER");

        // Target-side constraint: the user must exist inside the caller's
        // tenant. Nonexistent and cross-tenant ids answer the same 404 so the
        // endpoint never confirms an out-of-tenant user exists.
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "user.notFound"));
        if (!TenantContext.getCurrentTenant().equals(target.getTenantId())) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "user.notFound");
        }
        if (!"OWNER".equals(role) && !"WORKER".equals(role)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "farm.invalidMemberRole");
        }
        // The (user, farm) row is the uniqueness boundary (#168 item 6): an
        // ACTIVE row is a real duplicate, while a DISABLED row is a removed
        // member rejoining — reactivate it in place with the requested role,
        // same reactivation path as changeOwner below.
        var existingAssignment = userFarmAssignmentRepository.findByUserIdAndFarmId(userId, farmId);
        if (existingAssignment.isPresent()) {
            if ("ACTIVE".equals(existingAssignment.get().getStatus())) {
                throw new ApiException(ErrorCode.DUPLICATE_RESOURCE, "identity.userAlreadyInFarm");
            }
            userFarmAssignmentRepository.updateRoleAndStatus(userId, farmId, role, "ACTIVE");
        } else {
            userFarmAssignmentRepository.save(userId, farmId, role, "ACTIVE");
        }

        Map<String, Object> data = Map.of("userId", userId, "farmId", farmId, "role", role);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(data));
    }

    @DeleteMapping("/farms/{farmId}/members/{userId}")
    public ResponseEntity<ApiResponse<Void>> removeMember(
            @PathVariable Long farmId,
            @PathVariable Long userId) {
        farmRoleGate.requireFarmAdmin(farmId);
        if (!userFarmAssignmentRepository.existsByUserIdAndFarmId(userId, farmId)) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "identity.userNotInFarm");
        }
        userFarmAssignmentRepository.updateStatus(userId, farmId, "DISABLED");
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    /**
     * PUT /api/v1/farms/{farmId}/owner
     * 变更牧场主（B2B Admin 使用）。
     */
    @PutMapping("/farms/{farmId}/owner")
    public ResponseEntity<ApiResponse<Map<String, Object>>> changeOwner(
            @PathVariable Long farmId,
            @RequestBody Map<String, Object> body) {
        farmRoleGate.requireFarmAdmin(farmId);
        Long tenantId = TenantContext.getCurrentTenant();
        Object ownerIdObj = body.get("ownerId");
        if (ownerIdObj == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "ownerId 不能为空");
        }
        Long newOwnerId = ((Number) ownerIdObj).longValue();

        // Nonexistent and cross-tenant targets answer the same 404 (ruling
        // 2026-12 #62): no oracle about users of other tenants.
        User newOwner = userRepository.findById(newOwnerId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "user.notFound"));
        if (!tenantId.equals(newOwner.getTenantId())) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "user.notFound");
        }

        // Remove current owner assignment
        Long previousOwnerId = userFarmAssignmentRepository
                .findByFarmIdAndRoleAndStatus(farmId, "OWNER", "ACTIVE")
                .map(current -> {
                    userFarmAssignmentRepository.updateStatus(current.getUserId(), farmId, "DISABLED");
                    return current.getUserId();
                })
                .orElse(null);

        // Create or reactivate new owner assignment
        var existingAssignment = userFarmAssignmentRepository.findByUserIdAndFarmId(newOwnerId, farmId);
        if (existingAssignment.isPresent()) {
            userFarmAssignmentRepository.updateRoleAndStatus(newOwnerId, farmId, "OWNER", "ACTIVE");
        } else {
            userFarmAssignmentRepository.save(newOwnerId, farmId, "OWNER", "ACTIVE");
        }
        // Keep users.role in sync with farm-level ownership (ruling 2026-12):
        // the new owner's stored role becomes OWNER ...
        newOwner.setRole(com.smartlivestock.identity.domain.model.Role.OWNER);
        userRepository.save(newOwner);
        // ... and a dethroned owner with no ACTIVE OWNER row on any other farm
        // is demoted to WORKER.
        if (previousOwnerId != null) {
            boolean stillOwnerElsewhere = userFarmAssignmentRepository
                    .findByUserIdAndStatus(previousOwnerId, "ACTIVE").stream()
                    .anyMatch(a -> "OWNER".equals(a.getRole()));
            if (!stillOwnerElsewhere) {
                userRepository.findById(previousOwnerId).ifPresent(previousOwner -> {
                    previousOwner.setRole(com.smartlivestock.identity.domain.model.Role.WORKER);
                    userRepository.save(previousOwner);
                });
            }
        }

        Map<String, Object> data = Map.of("farmId", farmId, "ownerId", newOwnerId);
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    @SuppressWarnings("unchecked")
    private List<Coordinate> parseVertices(Object verticesObj) {
        if (verticesObj == null) return List.of();
        List<Map<String, Object>> rawList = (List<Map<String, Object>>) verticesObj;
        return rawList.stream()
                .map(m -> new Coordinate(
                        toBigDecimal(m.get("lat")),
                        toBigDecimal(m.get("lng"))
                ))
                .toList();
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value == null) return null;
        if (value instanceof BigDecimal bd) return bd;
        if (value instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        return new BigDecimal(value.toString());
    }

    private Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getPrincipal() == null) {
            throw new ApiException(ErrorCode.AUTH_INVALID_TOKEN, "未认证");
        }
        return (Long) authentication.getPrincipal();
    }
}
