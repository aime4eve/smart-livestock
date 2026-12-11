package com.smartlivestock.identity.application;

import com.smartlivestock.identity.domain.repository.UserFarmAssignmentRepository;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataFarmRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.security.ApiKeyAuthFilter;
import com.smartlivestock.shared.security.SwitchedContext;
import com.smartlivestock.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * Per-farm admin / member gate for the farm-management endpoints (#62).
 *
 * <p>Why an explicit gate instead of {@code @PreAuthorize} alone: API-key
 * requests authenticate as {@code api_keys.id} (a bare Long that collides
 * with the users.id space) and their key may carry any role claim
 * ({@code ApiKeyApplicationService} defaults it to "admin"), so role-based
 * authorities alone cannot be trusted here. The gate refuses API-key requests
 * explicitly via {@link ApiKeyAuthFilter#ATTR_API_KEY}, mirroring
 * {@code SignalFarmAccessPolicy}.</p>
 *
 * <p>Decision model for admin operations (update farm, manage members,
 * change owner):</p>
 * <ol>
 *   <li>API-key requests: refused;</li>
 *   <li>B2B_ADMIN (tenant-level admin, ruling 2026-12): allowed when the
 *       farm belongs to the tenant in the {@code TenantContext};</li>
 *   <li>OWNER: allowed only with an ACTIVE OWNER row in
 *       {@code user_farm_assignments} — the membership row is the source of
 *       truth so {@code changeOwner} revocation takes effect immediately,
 *       without waiting for the next token refresh;</li>
 *   <li>super-admin switched-context sessions: allowed when the farm belongs
 *       to the chosen tenant (the context entry creates no membership rows,
 *       design 2026-10-19);</li>
 *   <li>everything else — including the root SUPER_ADMIN token — refused
 *       with {@code AUTH_FORBIDDEN}.</li>
 * </ol>
 *
 * <p>Member-read operations additionally accept any ACTIVE membership row
 * (WORKER included). Unknown farms and farms of another tenant both answer
 * 403 through the same single query + single refusal code, so responses
 * never reveal whether a farm id exists in another tenant.</p>
 *
 * <p>API style: {@code void require*} methods that throw
 * {@link ApiException} on refusal — controllers have no use for a boolean
 * variant and the throwing form keeps the call sites one-liners.</p>
 */
@Component
@RequiredArgsConstructor
public class FarmRoleGate {

    static final String NO_ADMIN_KEY = "authz.noFarmAdmin";
    static final String NO_MEMBER_READ_KEY = "authz.noFarmMemberRead";

    private final UserFarmAssignmentRepository userFarmAssignmentRepository;
    private final SpringDataFarmRepository springDataFarmRepository;

    /** Admin-level operations on a farm: update farm, manage members, change owner. */
    public void requireFarmAdmin(Long farmId) {
        Authentication authentication = currentAuthentication();
        if (authentication == null || isApiKeyRequest()) {
            throw adminForbidden();
        }
        if (hasAuthority(authentication, "ROLE_B2B_ADMIN")) {
            if (farmInCurrentTenant(farmId)) {
                return;
            }
            throw adminForbidden();
        }
        if (hasAuthority(authentication, "ROLE_OWNER") && !SwitchedContext.isCurrent()) {
            if (hasActiveOwnerRow(currentUserId(authentication), farmId)) {
                return;
            }
            throw adminForbidden();
        }
        // Switched context (any role the token carries, OWNER/B2B/...): tenant
        // scope decides, because the context entry never writes membership rows.
        if (SwitchedContext.isCurrent() && farmInCurrentTenant(farmId)) {
            return;
        }
        throw adminForbidden();
    }

    /** Member-level read of a farm (e.g. the member list): WORKER included. */
    public void requireFarmMember(Long farmId) {
        Authentication authentication = currentAuthentication();
        if (authentication == null || isApiKeyRequest()) {
            throw memberForbidden();
        }
        // Root super-admin tokens hold no business authority; only a switched
        // context scoped to its tenant reads member lists.
        if (hasAuthority(authentication, "ROLE_SUPER_ADMIN") && !SwitchedContext.isCurrent()) {
            throw memberForbidden();
        }
        Long userId = currentUserId(authentication);
        if (userId != null
                && userFarmAssignmentRepository.existsByUserIdAndFarmIdAndStatus(userId, farmId, "ACTIVE")) {
            return;
        }
        if (SwitchedContext.isCurrent() && farmInCurrentTenant(farmId)) {
            return;
        }
        if (hasAuthority(authentication, "ROLE_B2B_ADMIN") && farmInCurrentTenant(farmId)) {
            return;
        }
        throw memberForbidden();
    }

    private boolean hasActiveOwnerRow(Long userId, Long farmId) {
        return userId != null
                && userFarmAssignmentRepository.findByUserIdAndFarmId(userId, farmId)
                        .filter(a -> "OWNER".equals(a.getRole()) && "ACTIVE".equals(a.getStatus()))
                        .isPresent();
    }

    /**
     * Single-query tenant check: unknown farms and deleted farms read the same
     * as cross-tenant farms — no farm-existence oracle leaks through the gate.
     */
    private boolean farmInCurrentTenant(Long farmId) {
        Long tenantId = TenantContext.getCurrentTenant();
        if (tenantId == null) {
            return false;
        }
        return springDataFarmRepository.findById(farmId)
                .filter(farm -> farm.getDeletedAt() == null)
                .map(farm -> tenantId.equals(farm.getTenantId()))
                .orElse(false);
    }

    private Authentication currentAuthentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    private Long currentUserId(Authentication authentication) {
        return authentication.getPrincipal() instanceof Long userId ? userId : null;
    }

    private boolean hasAuthority(Authentication authentication, String required) {
        return authentication.getAuthorities().stream()
                .anyMatch(granted -> required.equals(granted.getAuthority()));
    }

    private boolean isApiKeyRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        return attributes != null && attributes.getAttribute(
                ApiKeyAuthFilter.ATTR_API_KEY, RequestAttributes.SCOPE_REQUEST) != null;
    }

    private static ApiException adminForbidden() {
        return new ApiException(ErrorCode.AUTH_FORBIDDEN, NO_ADMIN_KEY);
    }

    private static ApiException memberForbidden() {
        return new ApiException(ErrorCode.AUTH_FORBIDDEN, NO_MEMBER_READ_KEY);
    }
}
