package com.smartlivestock.shared.scope;

import com.smartlivestock.identity.domain.repository.UserFarmAssignmentRepository;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataFarmRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.security.ApiKeyAuthFilter;
import com.smartlivestock.shared.security.SwitchedContext;
import com.smartlivestock.shared.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Decision matrix of the FarmScopeInterceptor membership gate (#168): live
 * OWNER/WORKER tokens pass only with an ACTIVE membership row in the addressed
 * farm, switched contexts and tenant/platform admins stay exempt, and API-key,
 * Open-API, anonymous and non-farm-role requests never touch the membership
 * repository at all.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FarmScopeInterceptorTest {

    private static final Long FARM_ID = 5L;
    private static final Long TENANT_ID = 1L;
    private static final Long OTHER_TENANT_ID = 2L;
    private static final Long OWNER_ID = 3L;
    private static final Long WORKER_ID = 4L;
    private static final Long B2B_ID = 6L;
    private static final Long PLATFORM_ADMIN_ID = 8L;
    private static final Long API_KEY_ID = 77L;
    private static final String FARM_URI = "/api/v1/farms/" + FARM_ID + "/alerts/summary";
    private static final String OPEN_FARM_URI = "/api/v1/open/farms/" + FARM_ID + "/livestock";

    @Mock
    private SpringDataFarmRepository farmRepository;
    @Mock
    private UserFarmAssignmentRepository userFarmAssignmentRepository;

    private FarmScopeInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new FarmScopeInterceptor(farmRepository, userFarmAssignmentRepository);
        // Tenant-check baseline: the farm belongs to the caller's tenant, so a
        // refusal can only come from the membership gate (#168).
        lenient().when(farmRepository.existsByIdAndTenantId(FARM_ID, TENANT_ID)).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        TenantContext.clear();
    }

    // ── membership matrix ───────────────────────────────────────

    @Test
    void activeWorker_allowed() {
        login(WORKER_ID, TENANT_ID, "ROLE_WORKER");
        whenActiveMembership(WORKER_ID, true);

        assertThat(preHandle(request(FARM_URI, "GET"))).isTrue();
        verify(userFarmAssignmentRepository, times(1))
                .existsByUserIdAndFarmIdAndStatus(WORKER_ID, FARM_ID, "ACTIVE");
        verify(farmRepository, times(1)).existsByIdAndTenantId(FARM_ID, TENANT_ID);
    }

    @Test
    void activeWorker_writeAllowed() {
        login(WORKER_ID, TENANT_ID, "ROLE_WORKER");
        whenActiveMembership(WORKER_ID, true);

        MockHttpServletRequest write = request("/api/v1/farms/" + FARM_ID + "/alerts/9/dismiss", "POST");
        assertThat(preHandle(write)).isTrue();
        verify(userFarmAssignmentRepository, times(1))
                .existsByUserIdAndFarmIdAndStatus(WORKER_ID, FARM_ID, "ACTIVE");
    }

    @Test
    void disabledWorker_refused() {
        login(WORKER_ID, TENANT_ID, "ROLE_WORKER");
        whenActiveMembership(WORKER_ID, false);

        assertForbidden(request(FARM_URI, "GET"));
        verify(userFarmAssignmentRepository, times(1))
                .existsByUserIdAndFarmIdAndStatus(WORKER_ID, FARM_ID, "ACTIVE");
    }

    @Test
    void ownerWithoutMembershipRow_refused() {
        login(OWNER_ID, TENANT_ID, "ROLE_OWNER");
        whenActiveMembership(OWNER_ID, false);

        assertForbidden(request(FARM_URI, "GET"));
    }

    @Test
    void activeOwner_allowed() {
        login(OWNER_ID, TENANT_ID, "ROLE_OWNER");
        whenActiveMembership(OWNER_ID, true);

        assertThat(preHandle(request(FARM_URI, "GET"))).isTrue();
        verify(userFarmAssignmentRepository, times(1))
                .existsByUserIdAndFarmIdAndStatus(OWNER_ID, FARM_ID, "ACTIVE");
    }

    // ── exemptions (tenant check unchanged) ─────────────────────

    @Test
    void b2bAdmin_allowed_withoutMembershipQuery() {
        login(B2B_ID, TENANT_ID, "ROLE_B2B_ADMIN");

        assertThat(preHandle(request(FARM_URI, "GET"))).isTrue();
        verifyNoInteractions(userFarmAssignmentRepository);
        // The tenant check still runs for tenant-level admins.
        verify(farmRepository, times(1)).existsByIdAndTenantId(FARM_ID, TENANT_ID);
    }

    @Test
    void platformAdmin_allowed_withoutAnyQuery() {
        login(PLATFORM_ADMIN_ID, TENANT_ID, "ROLE_PLATFORM_ADMIN");

        assertThat(preHandle(request(FARM_URI, "GET"))).isTrue();
        verifyNoInteractions(userFarmAssignmentRepository);
        // Platform admins also skip the tenant check — unchanged behaviour.
        verifyNoInteractions(farmRepository);
    }

    @Test
    void switchedContextOwner_allowed_withoutMembershipQuery() {
        switched(OWNER_ID, TENANT_ID, "ROLE_OWNER");

        assertThat(preHandle(request(FARM_URI, "GET"))).isTrue();
        verifyNoInteractions(userFarmAssignmentRepository);
        verify(farmRepository, times(1)).existsByIdAndTenantId(FARM_ID, TENANT_ID);
    }

    // ── skips (no membership query, existing behaviour intact) ──

    @Test
    void apiKeyRequest_sameTenant_allowed_withoutMembershipQuery() {
        MockHttpServletRequest request = request(FARM_URI, "GET");
        apiKeyRequest(TENANT_ID, request);

        assertThat(preHandle(request)).isTrue();
        verifyNoInteractions(userFarmAssignmentRepository);
        verify(farmRepository, times(1)).existsByIdAndTenantId(FARM_ID, TENANT_ID);
    }

    @Test
    void apiKeyRequest_crossTenant_refused_withoutMembershipQuery() {
        MockHttpServletRequest request = request(FARM_URI, "GET");
        apiKeyRequest(OTHER_TENANT_ID, request);

        assertThatThrownBy(() -> preHandle(request))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.AUTH_FORBIDDEN);
                    assertThat(e.getMessage())
                            .isEqualTo(FarmScopeInterceptor.NO_PERMISSION_FARM_KEY);
                });
        verifyNoInteractions(userFarmAssignmentRepository);
    }

    @Test
    void openApiPath_allowed_withoutMembershipQuery() {
        login(WORKER_ID, TENANT_ID, "ROLE_WORKER");

        assertThat(preHandle(request(OPEN_FARM_URI, "GET"))).isTrue();
        verifyNoInteractions(userFarmAssignmentRepository);
        verifyNoInteractions(farmRepository);
    }

    @Test
    void unauthenticated_passedThroughToSecurityChain() {
        // No SecurityContext, no tenant context: the membership gate does not
        // fire and the tenant check returns early — the security chain is
        // responsible for the 401.
        assertThat(preHandle(request(FARM_URI, "GET"))).isTrue();
        verifyNoInteractions(userFarmAssignmentRepository);
        verifyNoInteractions(farmRepository);
    }

    @Test
    void nonFarmRoleToken_skipped() {
        // Root super-admin tokens hold neither ROLE_OWNER nor ROLE_WORKER.
        login(9L, null, "ROLE_SUPER_ADMIN");

        assertThat(preHandle(request(FARM_URI, "GET"))).isTrue();
        verifyNoInteractions(userFarmAssignmentRepository);
    }

    // ── helpers ─────────────────────────────────────────────────

    private MockHttpServletRequest request(String uri, String method) {
        return new MockHttpServletRequest(method, uri);
    }

    private boolean preHandle(MockHttpServletRequest request) {
        return interceptor.preHandle(request, new MockHttpServletResponse(), new Object());
    }

    private void login(Long userId, Long tenantId, String... authorities) {
        TenantContext.setCurrentTenant(tenantId);
        List<SimpleGrantedAuthority> granted = Arrays.stream(authorities)
                .map(SimpleGrantedAuthority::new)
                .toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, granted));
    }

    private void switched(Long userId, Long tenantId, String... authorities) {
        login(userId, tenantId, authorities);
        ((AbstractAuthenticationToken) SecurityContextHolder.getContext().getAuthentication())
                .setDetails(new SwitchedContext.Marker(userId));
    }

    /** Same shape as ApiKeyAuthFilter: Long api_keys.id principal + attribute. */
    private void apiKeyRequest(Long tenantId, MockHttpServletRequest request) {
        TenantContext.setCurrentTenant(tenantId);
        request.setAttribute(ApiKeyAuthFilter.ATTR_API_KEY, "key");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(API_KEY_ID, null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

    private void whenActiveMembership(Long userId, boolean active) {
        when(userFarmAssignmentRepository
                .existsByUserIdAndFarmIdAndStatus(userId, FARM_ID, "ACTIVE"))
                .thenReturn(active);
    }

    private void assertForbidden(MockHttpServletRequest request) {
        assertThatThrownBy(() -> preHandle(request))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.AUTH_FORBIDDEN);
                    assertThat(e.getMessage())
                            .isEqualTo(FarmScopeInterceptor.NO_PERMISSION_FARM_KEY);
                });
    }
}
