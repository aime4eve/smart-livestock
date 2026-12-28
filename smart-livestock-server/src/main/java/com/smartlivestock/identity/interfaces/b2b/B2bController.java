package com.smartlivestock.identity.interfaces.b2b;

import com.smartlivestock.identity.application.FarmApplicationService;
import com.smartlivestock.identity.application.dto.FarmDto;
import com.smartlivestock.identity.application.dto.UserDto;
import com.smartlivestock.identity.domain.model.Farm;
import com.smartlivestock.identity.domain.model.Role;
import com.smartlivestock.identity.domain.model.User;
import com.smartlivestock.identity.domain.repository.FarmRepository;
import com.smartlivestock.identity.application.facade.B2bFacade;
import com.smartlivestock.identity.domain.repository.UserFarmAssignmentRepository;
import com.smartlivestock.identity.domain.repository.UserRepository;
import com.smartlivestock.identity.infrastructure.persistence.entity.UserFarmAssignmentJpaEntity;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.tenant.TenantContext;
import com.smartlivestock.shared.security.PasswordHasher;
import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * B2B Admin API — aggregates data across Identity, Ranch, IoT, Commerce contexts.
 * All endpoints require B2B_ADMIN role and operate within the authenticated tenant.
 */
@RestController
@RequestMapping("/api/v1/b2b")
@RequiredArgsConstructor
public class B2bController {

    private final FarmRepository farmRepository;
    private final FarmApplicationService farmApplicationService;
    private final UserRepository userRepository;
    private final UserFarmAssignmentRepository assignmentRepository;
    private final B2bFacade b2bFacade;
    private final PasswordHasher passwordHasher;

    // ── Dashboard ───────────────────────────────────────────────

    /**
     * GET /api/v1/b2b/dashboard
     * B端控制台概览：牧场列表、汇总统计、合同状态。
     */
    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<Map<String, Object>>> dashboard() {
        Long tenantId = requireTenantId();

        List<FarmDto> farms = farmApplicationService.listFarmsForCaller(tenantId);

        int totalLivestock = 0;
        int pendingAlerts = 0;
        List<Map<String, Object>> farmSummaries = new ArrayList<>();
        List<Map<String, Object>> alertSummary = new ArrayList<>();

        int totalWorkers = 0;
        // NIX-202 online caliber: devices bound to this tenant's farms, counted
        // via runtimeStatus (a device holds at most one active installation, so
        // the per-farm sums never double-count).
        long totalOnlineDevices = 0;
        for (FarmDto farm : farms) {
            long livestockCount = b2bFacade.findLivestockByFarmId(farm.id()).size();
            long workerCount = assignmentRepository.countByFarmIdAndStatus(farm.id(), "ACTIVE");
            // V26 caliber (issue #126 顺手修): PENDING/ACKNOWLEDGED were retired
            // by the notification-center migration — the "pending" bucket now
            // means open alerts, i.e. status ACTIVE.
            long alertCount = b2bFacade.findAlertsByFarmId(farm.id()).stream()
                    .filter(a -> "ACTIVE".equals(a.status()))
                    .count();

            totalLivestock += livestockCount;
            pendingAlerts += (int) alertCount;
            totalWorkers += (int) workerCount;
            totalOnlineDevices += b2bFacade.countOnlineDevicesByFarm(farm.id());

            // Find owner for this farm
            String ownerName = assignmentRepository.findByFarmIdAndRoleAndStatus(farm.id(), "OWNER", "ACTIVE")
                    .map(assignment -> userRepository.findById(assignment.getUserId())
                            .map(User::getName).orElse(""))
                    .orElse("");

            // Count devices installed on this farm's livestock
            long deviceCount = countDevicesForFarm(farm.id());

            Map<String, Object> farmMap = new LinkedHashMap<>();
            farmMap.put("id", farm.id());
            farmMap.put("name", farm.name());
            farmMap.put("status", "active");
            farmMap.put("ownerName", ownerName);
            farmMap.put("livestockCount", livestockCount);
            farmMap.put("workerCount", workerCount);
            farmMap.put("deviceCount", deviceCount);
            farmMap.put("region", "");
            farmMap.put("latitude", farm.latitude());
            farmMap.put("longitude", farm.longitude());
            farmMap.put("areaHectares", farm.areaHectares());
            farmSummaries.add(farmMap);
        }

        long totalDevices = farmSummaries.stream()
                .mapToLong(m -> ((Number) m.get("deviceCount")).longValue())
                .sum();

        // Contract status
        String contractStatus = null;
        String contractExpiresAt = null;
        String billingModel = null;
        try {
            var contractOpt = b2bFacade.findActiveContract(tenantId);
            if (contractOpt.isPresent()) {
                var contract = contractOpt.get();
                contractStatus = contract.status();
                contractExpiresAt = contract.startDate() != null ? contract.startDate().toString() : null;
                billingModel = contract.partnerName();
            }
        } catch (Exception ignored) {}

        // Alert severity summary (V26 caliber: open alerts = ACTIVE; the
        // retired PENDING spelling always filtered to an empty set)
        for (FarmDto farm : farms) {
            b2bFacade.findAlertsByFarmId(farm.id()).stream()
                    .filter(a -> "ACTIVE".equals(a.status()))
                    .forEach(a -> {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("farmId", farm.id());
                        item.put("farmName", farm.name());
                        item.put("severity", a.severity());
                        item.put("type", a.type());
                        item.put("message", a.message());
                        item.put("livestockId", a.livestockId());
                        alertSummary.add(item);
                    });
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("totalFarms", farms.size());
        data.put("totalLivestock", totalLivestock);
        data.put("totalDevices", totalDevices);
        data.put("totalWorkers", totalWorkers);
        data.put("pendingAlerts", pendingAlerts);
        data.put("farms", farmSummaries);
        data.put("alertSummary", alertSummary);
        data.put("contractStatus", contractStatus);
        data.put("contractExpiresAt", contractExpiresAt);
        data.put("billingModel", billingModel);
        data.put("partnerName", null);
        data.put("monthlyRevenue", 0.0);
        // NIX-202: online share of the farm-bound fleet; a tenant without
        // farm-bound devices has an unknown rate (null → client renders N/A),
        // never a fake 0%/100%.
        data.put("deviceOnlineRate", totalDevices == 0
                ? null : (double) totalOnlineDevices / totalDevices);
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    // ── Contract ────────────────────────────────────────────────

    /**
     * GET /api/v1/b2b/contract
     * B端查看当前租户的合同与订阅信息。
     */
    @GetMapping("/contract")
    public ResponseEntity<ApiResponse<Map<String, Object>>> contract() {
        Long tenantId = requireTenantId();

        Map<String, Object> data = new LinkedHashMap<>();
        try {
            var contractOpt2 = b2bFacade.findActiveContract(tenantId);
            if (contractOpt2.isPresent()) {
                var contract = contractOpt2.get();
                data.put("id", String.valueOf(contract.id()));
                data.put("status", contract.status());
                data.put("effectiveTier", contract.status());
                data.put("revenueShareRatio", contract.revenueSharePercent() != null
                        ? contract.revenueSharePercent().doubleValue() : null);
                data.put("startedAt", contract.startDate() != null ? contract.startDate().toString() : null);
                data.put("expiresAt", contract.endDate() != null ? contract.endDate().toString() : null);
                data.put("signedBy", null);
                data.put("billingModel", contract.partnerName());
                data.put("contractId", contract.partnerName());
            }
        } catch (Exception ignored) {}

        // Subscription info
        try {
            var contractOpt = b2bFacade.findActiveContract(tenantId);
            if (contractOpt.isPresent()) {
                var c = contractOpt.get();
                data.put("serviceTier", c.status());  // TODO: add tier to ContractDto
                data.put("serviceStatus", c.status());
            }
        } catch (Exception ignored) {}

        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    // ── Farms (B2B view) ────────────────────────────────────────

    /**
     * GET /api/v1/b2b/farms
     * 列出当前租户所有牧场（含 worker/livestock/device 统计）。
     */
    @GetMapping("/farms")
    public ResponseEntity<ApiResponse<Map<String, Object>>> farms() {
        Long tenantId = requireTenantId();

        List<FarmDto> farmDtos = farmApplicationService.listFarmsForCaller(tenantId);
        List<Map<String, Object>> items = new ArrayList<>();
        int totalWorkers = 0;

        for (FarmDto farm : farmDtos) {
            long livestockCount = b2bFacade.findLivestockByFarmId(farm.id()).size();
            long workerCount = assignmentRepository.countByFarmIdAndStatus(farm.id(), "ACTIVE");
            long deviceCount = countDevicesForFarm(farm.id());
            totalWorkers += workerCount;

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(farm.id()));
            item.put("name", farm.name());
            item.put("workerCount", workerCount);
            item.put("livestockCount", livestockCount);
            item.put("deviceCount", deviceCount);
            item.put("latitude", farm.latitude());
            item.put("longitude", farm.longitude());
            item.put("areaHectares", farm.areaHectares());
            item.put("timezone", farm.timezone());
            item.put("utcOffsetMinutes", farm.utcOffsetMinutes());
            items.add(item);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        data.put("totalWorkers", totalWorkers);
        data.put("offlineWorkerCount", 0);
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    // ── Farm Workers ────────────────────────────────────────────

    /**
     * GET /api/v1/b2b/farms/{farmId}/workers
     * 列出指定牧场的所有 ACTIVE 成员。
     */
    @GetMapping("/farms/{farmId}/workers")
    public ResponseEntity<ApiResponse<Map<String, Object>>> farmWorkers(@PathVariable Long farmId) {
        Long tenantId = requireTenantId();
        verifyFarmBelongsToTenant(farmId, tenantId);

        List<UserFarmAssignmentJpaEntity> assignments =
                assignmentRepository.findByFarmIdAndStatus(farmId, "ACTIVE");

        List<Map<String, Object>> items = assignments.stream().map(a -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(a.getUserId()));
            item.put("role", a.getRole());
            item.put("status", a.getStatus());
            item.put("assignedAt", a.getCreatedAt() != null ? a.getCreatedAt().toString() : null);
            userRepository.findById(a.getUserId()).ifPresent(user -> {
                item.put("name", user.getName());
                item.put("phone", user.getPhone());
            });
            return item;
        }).toList();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        data.put("total", items.size());
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    /**
     * POST /api/v1/b2b/farms/{farmId}/workers
     * 分配牧工到指定牧场。
     */
    @PostMapping("/farms/{farmId}/workers")
    public ResponseEntity<ApiResponse<Map<String, Object>>> assignWorker(
            @PathVariable Long farmId,
            @RequestBody Map<String, Object> body) {
        Long tenantId = requireTenantId();
        verifyFarmBelongsToTenant(farmId, tenantId);

        Long workerId = requireLong(body, "workerId");

        // Verify worker belongs to same tenant
        User worker = userRepository.findById(workerId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "identity.userNotFoundWithId", new Object[]{workerId}));
        if (!tenantId.equals(worker.getTenantId())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "authz.crossTenantWorkerForbidden");
        }

        // The (user, farm) row is the uniqueness boundary (#168 item 6): an
        // ACTIVE row is a real duplicate, while a DISABLED row is a removed
        // worker rejoining — reactivate it in place as WORKER, same
        // reactivation path as FarmController.changeOwner.
        var existingAssignment = assignmentRepository.findByUserIdAndFarmId(workerId, farmId);
        if (existingAssignment.isPresent()) {
            if ("ACTIVE".equals(existingAssignment.get().getStatus())) {
                throw new ApiException(ErrorCode.DUPLICATE_RESOURCE, "identity.workerAlreadyInFarm");
            }
            assignmentRepository.updateRoleAndStatus(workerId, farmId, "WORKER", "ACTIVE");
        } else {
            assignmentRepository.save(workerId, farmId, "WORKER", "ACTIVE");
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userId", workerId);
        data.put("farmId", farmId);
        data.put("role", "WORKER");
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    /**
     * DELETE /api/v1/b2b/farms/{farmId}/workers/{workerId}
     * 从指定牧场移除牧工。
     */
    @DeleteMapping("/farms/{farmId}/workers/{workerId}")
    public ResponseEntity<ApiResponse<Void>> removeWorker(
            @PathVariable Long farmId,
            @PathVariable Long workerId) {
        Long tenantId = requireTenantId();
        verifyFarmBelongsToTenant(farmId, tenantId);

        if (!assignmentRepository.existsByUserIdAndFarmId(workerId, farmId)) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "该牧工不在此牧场中");
        }
        assignmentRepository.updateStatus(workerId, farmId, "DISABLED");
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    // ── Available Workers ───────────────────────────────────────

    /**
     * GET /api/v1/b2b/available-workers
     * 列出当前租户内未分配到任何 ACTIVE 牧场的 worker。
     */
    @GetMapping("/available-workers")
    public ResponseEntity<ApiResponse<Map<String, Object>>> availableWorkers() {
        Long tenantId = requireTenantId();

        List<User> allWorkers = userRepository.findByTenantId(tenantId).stream()
                .filter(u -> "WORKER".equals(u.getRole().name()) && u.isActive())
                .toList();

        // Get all active assignments for this tenant
        List<UserFarmAssignmentJpaEntity> activeAssignments =
                assignmentRepository.findByTenantIdAndStatus(tenantId, "ACTIVE");
        Set<Long> assignedUserIds = new HashSet<>();
        for (UserFarmAssignmentJpaEntity a : activeAssignments) {
            assignedUserIds.add(a.getUserId());
        }

        List<Map<String, Object>> items = allWorkers.stream()
                .filter(w -> !assignedUserIds.contains(w.getId()))
                .map(w -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", String.valueOf(w.getId()));
                    item.put("name", w.getName());
                    item.put("role", "worker");
                    item.put("status", "active");
                    item.put("phone", w.getPhone());
                    return item;
                }).toList();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        data.put("total", items.size());
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    // ── Users ───────────────────────────────────────────────────

    /**
     * GET /api/v1/b2b/users
     * 列出当前租户的所有用户。
     */
    @GetMapping("/users")
    public ResponseEntity<ApiResponse<Map<String, Object>>> users(
            @RequestParam(required = false) String role) {
        Long tenantId = requireTenantId();

        List<UserDto> allUsers = userRepository.findByTenantId(tenantId).stream()
                .map(UserDto::from)
                .filter(u -> role == null || role.equalsIgnoreCase(u.role()))
                .toList();

        List<Map<String, Object>> items = allUsers.stream().map(u -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", u.id());
            item.put("name", u.name());
            item.put("phone", u.phone());
            item.put("role", u.role());
            return item;
        }).toList();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        data.put("total", items.size());
        return ResponseEntity.ok(ApiResponse.ok(data));
    }


    // ── Users (Worker CRUD) ────────────────────────────────────

    /**
     * POST /api/v1/b2b/users
     * B2B Admin 创建本租户内的牧工用户（role 限定为 WORKER）。
     */
    @PostMapping("/users")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createUser(@RequestBody Map<String, Object> body) {
        Long tenantId = requireTenantId();

        String name = (String) body.get("name");
        String password = (String) body.get("password");
        String account = (String) body.get("account");
        String username = (String) body.get("username");
        String email = (String) body.get("email");

        if (name == null || name.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "姓名不能为空");
        }
        if (password == null || password.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "密码不能为空");
        }
        if (com.smartlivestock.shared.common.PasswordPolicy.violationKey(password) != null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, com.smartlivestock.shared.common.PasswordPolicy.WEAK_KEY);
        }
        String normAccount = com.smartlivestock.identity.application.LoginIdentifiers.normalizeAccount(account);
        String normEmail = com.smartlivestock.identity.application.LoginIdentifiers.normalizeEmail(email);
        String normPhone = com.smartlivestock.identity.application.LoginIdentifiers.normalizePhone((String) body.get("phone"));
        if (normAccount == null && normEmail == null && normPhone == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "user.identifierRequired");
        }
        if (normAccount != null && !com.smartlivestock.identity.application.LoginIdentifiers.isValidAccount(normAccount)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "user.invalidAccount");
        }
        if (normEmail != null && !com.smartlivestock.identity.application.LoginIdentifiers.isValidEmail(normEmail)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "user.invalidEmail");
        }
        if (normPhone != null && !com.smartlivestock.identity.application.LoginIdentifiers.isValidPhone(normPhone)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "user.invalidPhone");
        }
        for (var existing : userRepository.findAll()) {
            if (normAccount != null && normAccount.equalsIgnoreCase(existing.getAccount())) {
                throw new ApiException(ErrorCode.DUPLICATE_RESOURCE, "user.accountDuplicate");
            }
            if (normEmail != null && normEmail.equalsIgnoreCase(existing.getEmail())) {
                throw new ApiException(ErrorCode.DUPLICATE_RESOURCE, "user.emailDuplicate");
            }
            if (normPhone != null && normPhone.equals(existing.getPhone())) {
                throw new ApiException(ErrorCode.DUPLICATE_RESOURCE, "user.phoneDuplicate");
            }
        }

        User user = new User(passwordHasher.hash(password), name, Role.WORKER, tenantId);
        user.setPhone(normPhone);
        user.setAccount(normAccount);
        user.setEmail(normEmail);
        user.setUsername(username == null || username.isBlank() ? null : username.trim());
        User saved = userRepository.save(user);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", String.valueOf(saved.getId()));
        data.put("name", saved.getName());
        data.put("username", saved.getUsername() != null ? saved.getUsername() : "");
        data.put("account", saved.getAccount() != null ? saved.getAccount() : "");
        data.put("email", saved.getEmail() != null ? saved.getEmail() : "");
        data.put("phone", saved.getPhone() != null ? saved.getPhone() : "");
        data.put("role", "worker");
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(data));
    }

    /**
     * PUT /api/v1/b2b/users/{userId}
     * B2B Admin 更新本租户牧工信息（姓名、手机号）。
     */
    @PutMapping("/users/{userId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateUser(
            @PathVariable Long userId,
            @RequestBody Map<String, Object> body) {
        Long tenantId = requireTenantId();

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "用户不存在: " + userId));
        if (!tenantId.equals(user.getTenantId())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权修改该用户");
        }
        if (user.getRole() != Role.WORKER) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅可修改牧工角色用户");
        }

        if (body.containsKey("name")) {
            String name = (String) body.get("name");
            if (name == null || name.isBlank()) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "姓名不能为空");
            }
            user.setName(name);
        }
        if (body.containsKey("phone")) {
            String phone = (String) body.get("phone");
            if (phone == null || phone.isBlank()) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "手机号不能为空");
            }
            if (!phone.equals(user.getPhone()) && userRepository.findByPhone(phone).isPresent()) {
                throw new ApiException(ErrorCode.DUPLICATE_RESOURCE, "该手机号已注册");
            }
            user.setPhone(phone);
        }

        User saved = userRepository.save(user);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", String.valueOf(saved.getId()));
        data.put("name", saved.getName());
        data.put("username", saved.getUsername() != null ? saved.getUsername() : "");
        data.put("account", saved.getAccount() != null ? saved.getAccount() : "");
        data.put("email", saved.getEmail() != null ? saved.getEmail() : "");
        data.put("phone", saved.getPhone() != null ? saved.getPhone() : "");
        data.put("role", "worker");
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    /**
     * PUT /api/v1/b2b/users/{userId}/status
     * B2B Admin 启停本租户牧工。
     */
    @PutMapping("/users/{userId}/status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateUserStatus(
            @PathVariable Long userId,
            @RequestBody Map<String, Object> body) {
        Long tenantId = requireTenantId();

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "用户不存在: " + userId));
        if (!tenantId.equals(user.getTenantId())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权操作该用户");
        }
        if (user.getRole() != Role.WORKER) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅可操作牧工角色用户");
        }

        String status = (String) body.get("status");
        if (status == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "status 不能为空");
        }
        if ("disabled".equalsIgnoreCase(status)) {
            user.deactivate();
        } else if ("active".equalsIgnoreCase(status)) {
            user.activate();
        } else {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "无效的 status: " + status);
        }

        userRepository.save(user);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", String.valueOf(user.getId()));
        data.put("status", user.isActive() ? "active" : "disabled");
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    /**
     * PUT /api/v1/b2b/users/{userId}/reset-password
     * B2B Admin 重置牧工密码。
     */
    @PutMapping("/users/{userId}/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @PathVariable Long userId,
            @RequestBody Map<String, Object> body) {
        Long tenantId = requireTenantId();

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "用户不存在: " + userId));
        if (!tenantId.equals(user.getTenantId())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权操作该用户");
        }
        if (user.getRole() != Role.WORKER) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅可操作牧工角色用户");
        }

        String newPassword = (String) body.get("password");
        if (newPassword == null || newPassword.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "密码不能为空");
        }
        user.setPasswordHash(passwordHasher.hash(newPassword));
        userRepository.save(user);

        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    // ── Device count helper ─────────────────────────────────────

    /**
     * NIX-202 farm device caliber: distinct devices behind the farm's active
     * installations (removed ones never count). Package-private for unit test.
     */
    long countDevicesForFarm(Long farmId) {
        return b2bFacade.findInstallationsByFarmId(farmId).stream()
                .map(com.smartlivestock.identity.domain.port.dto.InstallationDto::deviceId)
                .distinct()
                .count();
    }

    // ── Helpers ─────────────────────────────────────────────────

    private Long requireTenantId() {
        Long tenantId = TenantContext.getCurrentTenant();
        if (tenantId == null) {
            throw new ApiException(ErrorCode.AUTH_INVALID_TOKEN, "未认证或缺少租户信息");
        }
        requireB2bAdmin();
        return tenantId;
    }

    private void requireB2bAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            throw new ApiException(ErrorCode.AUTH_INVALID_TOKEN, "未认证");
        }
        boolean isB2bAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_B2B_ADMIN"));
        if (!isB2bAdmin) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "需要 B2B_ADMIN 角色");
        }
    }

    private void verifyFarmBelongsToTenant(Long farmId, Long tenantId) {
        Farm farm = farmRepository.findById(farmId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "牧场不存在: " + farmId));
        if (!tenantId.equals(farm.getTenantId())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权访问该牧场");
        }
    }

    private Long requireLong(Map<String, Object> body, String field) {
        Object value = body.get(field);
        if (value == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, field + " 不能为空");
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return Long.valueOf(value.toString());
    }
}
