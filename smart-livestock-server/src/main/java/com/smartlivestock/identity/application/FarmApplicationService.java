package com.smartlivestock.identity.application;

import com.smartlivestock.identity.application.command.CreateFarmCommand;
import com.smartlivestock.identity.application.dto.FarmDto;
import com.smartlivestock.identity.domain.model.Farm;
import com.smartlivestock.identity.domain.repository.FarmRepository;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataFarmRepository;
import com.smartlivestock.identity.infrastructure.persistence.mapper.FarmMapper;
import com.smartlivestock.identity.domain.repository.TenantRepository;
import com.smartlivestock.identity.domain.repository.UserFarmAssignmentRepository;
import com.smartlivestock.identity.domain.repository.UserRepository;
import com.smartlivestock.identity.domain.port.RanchCommandPort;
import com.smartlivestock.identity.infrastructure.persistence.entity.FarmJpaEntity;
import com.smartlivestock.identity.infrastructure.persistence.mapper.FarmMapper;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.security.ApiKeyAuthFilter;
import com.smartlivestock.shared.security.SwitchedContext;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FarmApplicationService {

    private final com.smartlivestock.identity.application.TenantZoneResolver tenantZoneResolver;

    private final FarmRepository farmRepository;
    private final SpringDataFarmRepository persistenceContext;
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final UserFarmAssignmentRepository assignmentRepository;
    private final RanchCommandPort ranchCommandPort;
    private final SignalRevisionService signalRevisionService;

    @Transactional
    public FarmDto createFarm(Long tenantId, CreateFarmCommand command, Long userId) {
        if (!tenantRepository.existsById(tenantId)) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "租户不存在: " + tenantId);
        }
        Farm farm = new Farm(tenantId, command.name(), command.latitude(), command.longitude(), command.areaHectares());
        if (command.timezone() != null && !command.timezone().isBlank()) {
            farm.setTimezone(TenantApplicationService.normalizeTimezone(command.timezone()));
        }
        Farm saved = farmRepository.save(farm);
        tenantZoneResolver.evictFarm(saved.getId());
        signalRevisionService.ensureFarm(saved.getId());

        if (userId != null) {
            autoAssignOwner(userId, saved.getId(), tenantId);
        }

        if (command.boundaryVertices() != null && command.boundaryVertices().size() >= 3) {
            ranchCommandPort.createBoundaryFenceAndDetectTiles(saved.getId(), command.name(),
                    command.boundaryVertices().stream().map(v -> v.latitude()).toList(),
                    command.boundaryVertices().stream().map(v -> v.longitude()).toList());
        }

        return FarmDto.from(saved, tenantZoneResolver.zoneForFarm(saved.getId(), null)
                .getRules().getOffset(java.time.Instant.now()).getTotalSeconds() / 60);
    }

    public void triggerTileDetection(Long farmId, String farmName,
                                        List<java.math.BigDecimal> latitudes, List<java.math.BigDecimal> longitudes) {
        ranchCommandPort.createBoundaryFenceAndDetectTiles(farmId, farmName, latitudes, longitudes);
    }



    private void autoAssignOwner(Long userId, Long farmId, Long tenantId) {
        var userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) return;

        var user = userOpt.get();
        if (!user.isOwner()) return;
        if (!tenantId.equals(user.getTenantId())) return;
        if (assignmentRepository.existsByUserIdAndFarmId(userId, farmId)) return;

        assignmentRepository.save(userId, farmId, "OWNER", "ACTIVE");
    }

    @Transactional(readOnly = true)
    public FarmDto getFarm(Long id) {
        Farm farm = persistenceContext.findById(id)
                .filter(f -> f.getDeletedAt() == null)
                .map(FarmMapper::toDomain)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "牧场不存在: " + id));
        return FarmDto.from(farm, tenantZoneResolver.zoneForFarm(farm.getId(), null)
                .getRules().getOffset(java.time.Instant.now()).getTotalSeconds() / 60);
    }

    @Transactional(readOnly = true)
    public List<FarmDto> listFarms(Long tenantId) {
        // Tenant-wide view with the soft-delete leak fixed (#119): deleted
        // farms never appear, whatever the caller's role.
        return persistenceContext.findByTenantIdAndDeletedAtIsNull(tenantId).stream()
                .map(FarmMapper::toDomain)
                .map(farm -> FarmDto.from(farm, tenantZoneResolver.zoneForFarm(farm.getId(), null)
                        .getRules().getOffset(java.time.Instant.now()).getTotalSeconds() / 60))
                .toList();
    }

    /**
     * Caller-scoped farm list for GET /farms (#119):
     * <ul>
     *   <li>super-admin switched-context sessions keep their existing
     *       tenant-wide semantics (design 2026-10-19);</li>
     *   <li>OWNER / WORKER see only farms where they hold an ACTIVE
     *       {@code user_farm_assignments} row, soft-deleted farms excluded;</li>
     *   <li>B2B_ADMIN, API keys and any other caller see the whole tenant,
     *       soft-deleted farms excluded.</li>
     * </ul>
     */
    @Transactional(readOnly = true)
    public List<FarmDto> listFarmsForCaller(Long tenantId) {
        return resolveCallerScopedFarms(tenantId).stream()
                .map(farm -> FarmDto.from(FarmMapper.toDomain(farm),
                        tenantZoneResolver.zoneForFarm(farm.getId(), null)
                                .getRules().getOffset(java.time.Instant.now()).getTotalSeconds() / 60))
                .toList();
    }

    private List<FarmJpaEntity> resolveCallerScopedFarms(Long tenantId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        // Switched context: the context entry never writes membership rows,
        // so tenant scope decides exactly like FarmRoleGate.
        if (authentication != null && SwitchedContext.isCurrent()) {
            return persistenceContext.findByTenantId(tenantId);
        }
        if (authentication != null && !isApiKeyRequest()
                && authentication.getAuthorities().stream().anyMatch(a ->
                        "ROLE_OWNER".equals(a.getAuthority()) || "ROLE_WORKER".equals(a.getAuthority()))) {
            if (authentication.getPrincipal() instanceof Long userId) {
                return persistenceContext.findActiveAssignedFarmsForUser(userId, tenantId);
            }
        }
        // B2B_ADMIN, API-key and unrecognized callers: tenant-wide, non-deleted.
        return persistenceContext.findByTenantIdAndDeletedAtIsNull(tenantId);
    }

    private boolean isApiKeyRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        return attributes != null && attributes.getAttribute(
                ApiKeyAuthFilter.ATTR_API_KEY, RequestAttributes.SCOPE_REQUEST) != null;
    }

    @Transactional
    public void deleteFarm(Long id) {
        if (farmRepository.findById(id).isEmpty()) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "牧场不存在: " + id);
        }
        farmRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public Farm getFarmEntity(Long id) {
        return persistenceContext.findById(id)
                .filter(f -> f.getDeletedAt() == null)
                .map(FarmMapper::toDomain)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "牧场不存在: " + id));
    }

    @Transactional
    public FarmDto updateFarmEntity(Farm farm) {
        tenantZoneResolver.evictFarm(farm.getId());
        // Fetch existing JPA entity to preserve createdAt/updatedAt
        var jpaEntities = persistenceContext.findAllById(java.util.List.of(farm.getId()));
        if (jpaEntities.isEmpty()) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "牧场不存在: " + farm.getId());
        }
        var existing = jpaEntities.get(0);
        existing.setName(farm.getName());
        existing.setLatitude(farm.getLatitude());
        existing.setLongitude(farm.getLongitude());
        existing.setAreaHectares(farm.getAreaHectares());
        existing.setTimezone(farm.getTimezone());
        existing.setUpdatedAt(java.time.Instant.now());
        var saved = persistenceContext.save(existing);
        return FarmDto.from(FarmMapper.toDomain(saved), tenantZoneResolver.zoneForFarm(saved.getId(), null)
                .getRules().getOffset(java.time.Instant.now()).getTotalSeconds() / 60);
    }
}
