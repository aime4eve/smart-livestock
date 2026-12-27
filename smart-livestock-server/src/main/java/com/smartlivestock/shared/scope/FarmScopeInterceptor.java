package com.smartlivestock.shared.scope;

import com.smartlivestock.identity.domain.repository.UserFarmAssignmentRepository;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataFarmRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.security.ApiKeyAuthFilter;
import com.smartlivestock.shared.security.SwitchedContext;
import com.smartlivestock.shared.tenant.TenantContext;
import com.smartlivestock.shared.web.FarmIdPathParser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Farm-scope gate for every request whose path carries /farms/{farmId},
 * layered in order: dual-source scope resolution ({@link FarmScopeResolver}),
 * tenant ownership (farm belongs to the {@link TenantContext} tenant), and —
 * issue #168 — membership: a live OWNER/WORKER token passes only when the
 * user still holds an ACTIVE {@code user_farm_assignments} row for the farm,
 * so disabling the membership cuts the token off from reading AND writing
 * immediately, without waiting for the role claim to refresh.
 *
 * <p>Membership-query exemptions (the tenant check keeps its existing skip
 * rules): switched-context super-admin sessions (their context entry never
 * creates membership rows), ROLE_PLATFORM_ADMIN and ROLE_B2B_ADMIN tokens.
 * The membership check is skipped entirely for Open API paths, API-key
 * requests (the principal is an api_keys.id, not a user id — same reasoning
 * as {@code FarmRoleGate}), anonymous requests (the security chain rejects
 * them) and tokens carrying neither ROLE_OWNER nor ROLE_WORKER.</p>
 */
@Component
public class FarmScopeInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(FarmScopeInterceptor.class);
    private static final String HEADER_ACTIVE_FARM = "x-active-farm";
    static final String NO_PERMISSION_FARM_KEY = "authz.noPermissionFarm";

    private final FarmScopeResolver resolver = new FarmScopeResolver();
    private final SpringDataFarmRepository farmRepository;
    private final UserFarmAssignmentRepository userFarmAssignmentRepository;

    public FarmScopeInterceptor(SpringDataFarmRepository farmRepository,
                                UserFarmAssignmentRepository userFarmAssignmentRepository) {
        this.farmRepository = farmRepository;
        this.userFarmAssignmentRepository = userFarmAssignmentRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) {
        String uri = request.getRequestURI();

        // Only intercept paths that contain /farms/{farmId}
        Long pathFarmId = FarmIdPathParser.extractFarmId(uri);
        if (pathFarmId == null) {
            return true;
        }

        // Read header
        Long headerFarmId = readHeaderFarmId(request);

        // Determine scope type from HTTP method
        FarmScopeType scopeType = isReadMethod(request.getMethod())
                ? FarmScopeType.READ : FarmScopeType.WRITE;

        // Validate scope (throws on dual-source or write+header-only)
        resolver.resolve(scopeType, pathFarmId, headerFarmId);

        // Validate tenant-farm ownership (skip for platform_admin and Open API)
        if (!isOpenApiPath(uri) && !isPlatformAdmin() && !isApiKeyAuth()) {
            validateFarmBelongsToTenant(pathFarmId);
        }

        // Issue #168: a live OWNER/WORKER token must still hold an ACTIVE
        // membership row in the addressed farm (see class javadoc for the
        // exemption list).
        if (requiresFarmMembership(request, uri)) {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (!isMembershipExempt(authentication)) {
                Long userId = currentUserId(authentication);
                if (userId == null || !userFarmAssignmentRepository
                        .existsByUserIdAndFarmIdAndStatus(userId, pathFarmId, "ACTIVE")) {
                    log.warn("Farm {} refused for user {}: no ACTIVE membership row",
                            pathFarmId, userId);
                    throw new ApiException(ErrorCode.AUTH_FORBIDDEN, NO_PERMISSION_FARM_KEY);
                }
            }
        }

        // Store resolved farmId for downstream handlers
        request.setAttribute("resolvedFarmId", pathFarmId);

        return true;
    }

    private Long readHeaderFarmId(HttpServletRequest request) {
        String header = request.getHeader(HEADER_ACTIVE_FARM);
        if (header == null || header.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(header.trim());
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "x-active-farm 格式错误，期望数字");
        }
    }

    private boolean isReadMethod(String method) {
        return "GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)
                || "OPTIONS".equalsIgnoreCase(method);
    }

    private boolean isOpenApiPath(String uri) {
        return uri.contains("/api/v1/open/");
    }

    /**
     * True when the request must prove an ACTIVE membership row: not an Open
     * API path, not an API-key request (detected via the request attribute
     * {@link ApiKeyAuthFilter#ATTR_API_KEY}, mirroring {@code FarmRoleGate}),
     * an authenticated non-anonymous caller, and a token whose role claim is
     * ROLE_OWNER or ROLE_WORKER. Everything else skips the query and keeps
     * its existing behaviour (anonymous requests are rejected by the security
     * chain further down).
     */
    private boolean requiresFarmMembership(HttpServletRequest request, String uri) {
        if (isOpenApiPath(uri)) {
            return false;
        }
        if (request.getAttribute(ApiKeyAuthFilter.ATTR_API_KEY) != null) {
            return false;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }
        return hasAuthority(authentication, "ROLE_OWNER")
                || hasAuthority(authentication, "ROLE_WORKER");
    }

    /** Switched-context sessions and tenant/platform admins keep tenant-wide reach. */
    private boolean isMembershipExempt(Authentication authentication) {
        return SwitchedContext.isCurrent()
                || hasAuthority(authentication, "ROLE_PLATFORM_ADMIN")
                || hasAuthority(authentication, "ROLE_B2B_ADMIN");
    }

    // Mirrors FarmRoleGate.currentUserId: JWT requests carry a Long principal.
    private Long currentUserId(Authentication authentication) {
        return authentication.getPrincipal() instanceof Long userId ? userId : null;
    }

    private boolean hasAuthority(Authentication authentication, String required) {
        return authentication.getAuthorities().stream()
                .anyMatch(granted -> required.equals(granted.getAuthority()));
    }

    private boolean isPlatformAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_PLATFORM_ADMIN"));
    }

    private boolean isApiKeyAuth() {
        // True only for requests without a tenant context (unauthenticated or
        // pre-auth). API-key requests DO set TenantContext in ApiKeyAuthFilter,
        // so they are recognized by their ATTR_API_KEY request attribute
        // instead (see requiresFarmMembership).
        return TenantContext.getCurrentTenant() == null;
    }

    private void validateFarmBelongsToTenant(Long farmId) {
        Long tenantId = TenantContext.getCurrentTenant();
        if (tenantId == null) {
            return; // unauthenticated — will be caught by SecurityConfig
        }
        if (!farmRepository.existsByIdAndTenantId(farmId, tenantId)) {
            log.warn("Farm {} does not belong to tenant {}", farmId, tenantId);
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, NO_PERMISSION_FARM_KEY);
        }
    }
}
