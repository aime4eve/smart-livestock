package com.smartlivestock.identity.application;

import com.smartlivestock.identity.domain.repository.UserFarmAssignmentRepository;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataFarmRepository;
import com.smartlivestock.identity.infrastructure.persistence.entity.FarmJpaEntity;
import com.smartlivestock.identity.infrastructure.persistence.entity.UserFarmAssignmentJpaEntity;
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
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.assertj.core.api.ThrowableAssert;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Decision matrix of the per-farm admin/member gate (#62): API keys and the
 * root super-admin token stay refused, B2B admins are scoped by tenant,
 * owners by their ACTIVE membership row, and switched contexts by tenant.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FarmRoleGateTest {

    private static final Long FARM_ID = 1L;
    private static final Long TENANT_ID = 1L;
    private static final Long OTHER_TENANT_ID = 2L;
    private static final Long OWNER_ID = 3L;
    private static final Long WORKER_ID = 4L;
    private static final Long B2B_ID = 5L;
    private static final Long SUPER_ADMIN_ID = 9L;

    @Mock
    private UserFarmAssignmentRepository userFarmAssignmentRepository;
    @Mock
    private SpringDataFarmRepository springDataFarmRepository;

    private FarmRoleGate gate;

    @BeforeEach
    void setUp() {
        gate = new FarmRoleGate(userFarmAssignmentRepository, springDataFarmRepository);
        lenient().when(springDataFarmRepository.findById(FARM_ID)).thenAnswer(inv -> {
            FarmJpaEntity farm = new FarmJpaEntity();
            farm.setTenantId(TENANT_ID);
            return Optional.of(farm);
        });
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        TenantContext.clear();
        RequestContextHolder.resetRequestAttributes();
    }

    // ── requireFarmAdmin matrix ─────────────────────────────────

    @Test
    void admin_apiKeyRequest_refused() {
        mockApiKeyRequest();
        login(OWNER_ID, TENANT_ID, "ROLE_OWNER");
        whenOwnerRow(OWNER_ID, "OWNER", "ACTIVE");

        assertForbidden(() -> gate.requireFarmAdmin(FARM_ID));
        // The membership row is never consulted for API keys: the principal is
        // api_keys.id, not a user id.
        verifyNoInteractions(userFarmAssignmentRepository);
    }

    @Test
    void admin_rootSuperAdminToken_refused() {
        login(SUPER_ADMIN_ID, null, "ROLE_SUPER_ADMIN");
        assertForbidden(() -> gate.requireFarmAdmin(FARM_ID));
    }

    @Test
    void admin_switchedContext_withoutTenant_refused() {
        switched(SUPER_ADMIN_ID, null, "ROLE_OWNER");
        assertForbidden(() -> gate.requireFarmAdmin(FARM_ID));
    }

    @Test
    void admin_switchedContext_farmInOtherTenant_refused() {
        switched(SUPER_ADMIN_ID, OTHER_TENANT_ID, "ROLE_OWNER");
        assertForbidden(() -> gate.requireFarmAdmin(FARM_ID));
    }

    @Test
    void admin_switchedContext_farmInTenant_allowed() {
        switched(SUPER_ADMIN_ID, TENANT_ID, "ROLE_OWNER");
        assertThatCode(() -> gate.requireFarmAdmin(FARM_ID))
                .doesNotThrowAnyException();
    }

    @Test
    void admin_ownerWithoutActiveOwnerRow_refused() {
        login(OWNER_ID, TENANT_ID, "ROLE_OWNER");
        whenOwnerRow(OWNER_ID, "WORKER", "ACTIVE");
        assertForbidden(() -> gate.requireFarmAdmin(FARM_ID));
    }

    @Test
    void admin_ownerWithActiveOwnerRow_allowed() {
        login(OWNER_ID, TENANT_ID, "ROLE_OWNER");
        whenOwnerRow(OWNER_ID, "OWNER", "ACTIVE");
        assertThatCode(() -> gate.requireFarmAdmin(FARM_ID))
                .doesNotThrowAnyException();
    }

    @Test
    void admin_ownerWithDisabledRow_refused() {
        // The revocation branch: changeOwner disabled the OWNER row, so the
        // token's stale ROLE_OWNER claim no longer administers the farm.
        login(OWNER_ID, TENANT_ID, "ROLE_OWNER");
        whenOwnerRow(OWNER_ID, "OWNER", "DISABLED");
        assertForbidden(() -> gate.requireFarmAdmin(FARM_ID));
    }

    @Test
    void admin_b2bAdmin_sameTenant_allowed() {
        login(B2B_ID, TENANT_ID, "ROLE_B2B_ADMIN");
        assertThatCode(() -> gate.requireFarmAdmin(FARM_ID))
                .doesNotThrowAnyException();
    }

    @Test
    void admin_b2bAdmin_crossTenant_refused() {
        login(B2B_ID, OTHER_TENANT_ID, "ROLE_B2B_ADMIN");
        assertForbidden(() -> gate.requireFarmAdmin(FARM_ID));
    }

    @Test
    void admin_worker_refused() {
        login(WORKER_ID, TENANT_ID, "ROLE_WORKER");
        whenOwnerRow(WORKER_ID, "WORKER", "ACTIVE");
        assertForbidden(() -> gate.requireFarmAdmin(FARM_ID));
    }

    // ── requireFarmMember matrix ────────────────────────────────

    @Test
    void member_apiKeyRequest_refused() {
        mockApiKeyRequest();
        login(WORKER_ID, TENANT_ID, "ROLE_WORKER");
        whenActiveMemberRow(WORKER_ID, true);
        assertForbidden(() -> gate.requireFarmMember(FARM_ID));
        verifyNoInteractions(userFarmAssignmentRepository);
    }

    @Test
    void member_rootSuperAdminToken_refused() {
        login(SUPER_ADMIN_ID, null, "ROLE_SUPER_ADMIN");
        assertForbidden(() -> gate.requireFarmMember(FARM_ID));
    }

    @Test
    void member_workerWithActiveRow_allowed() {
        login(WORKER_ID, TENANT_ID, "ROLE_WORKER");
        whenActiveMemberRow(WORKER_ID, true);
        assertThatCode(() -> gate.requireFarmMember(FARM_ID))
                .doesNotThrowAnyException();
    }

    @Test
    void member_workerWithoutActiveRow_refused() {
        login(WORKER_ID, TENANT_ID, "ROLE_WORKER");
        whenActiveMemberRow(WORKER_ID, false);
        assertForbidden(() -> gate.requireFarmMember(FARM_ID));
    }

    @Test
    void member_switchedContext_farmInTenant_allowed() {
        switched(SUPER_ADMIN_ID, TENANT_ID, "ROLE_WORKER");
        assertThatCode(() -> gate.requireFarmMember(FARM_ID))
                .doesNotThrowAnyException();
    }

    @Test
    void member_b2bAdmin_sameTenant_allowed_withoutMembership() {
        login(B2B_ID, TENANT_ID, "ROLE_B2B_ADMIN");
        assertThatCode(() -> gate.requireFarmMember(FARM_ID))
                .doesNotThrowAnyException();
    }

    @Test
    void member_b2bAdmin_crossTenant_refused() {
        login(B2B_ID, OTHER_TENANT_ID, "ROLE_B2B_ADMIN");
        assertForbidden(() -> gate.requireFarmMember(FARM_ID));
    }

    @Test
    void unknownFarm_readsAsForbidden_notNotFound() {
        // No farm-existence oracle: an unknown id answers the same 403 code as
        // a cross-tenant farm, through the same single lookup.
        login(B2B_ID, TENANT_ID, "ROLE_B2B_ADMIN");
        when(springDataFarmRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> gate.requireFarmAdmin(999L))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.AUTH_FORBIDDEN));
    }

    // ── helpers ─────────────────────────────────────────────────

    private void login(Long userId, Long tenantId, String... authorities) {
        TenantContext.setCurrentTenant(tenantId);
        TestingAuthenticationToken authentication =
                new TestingAuthenticationToken(userId, "n/a", authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private void switched(Long userId, Long tenantId, String... authorities) {
        login(userId, tenantId, authorities);
        ((org.springframework.security.authentication.AbstractAuthenticationToken)
                SecurityContextHolder.getContext().getAuthentication())
                .setDetails(new SwitchedContext.Marker(SUPER_ADMIN_ID));
    }

    private void mockApiKeyRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(ApiKeyAuthFilter.ATTR_API_KEY, "key");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private void whenOwnerRow(Long userId, String role, String status) {
        UserFarmAssignmentJpaEntity row = new UserFarmAssignmentJpaEntity();
        row.setUserId(userId);
        row.setFarmId(FARM_ID);
        row.setRole(role);
        row.setStatus(status);
        when(userFarmAssignmentRepository.findByUserIdAndFarmId(userId, FARM_ID))
                .thenReturn(Optional.of(row));
    }

    private void whenActiveMemberRow(Long userId, boolean present) {
        when(userFarmAssignmentRepository
                .existsByUserIdAndFarmIdAndStatus(userId, FARM_ID, "ACTIVE"))
                .thenReturn(present);
    }

    private static void assertForbidden(ThrowableAssert.ThrowingCallable callable) {
        org.assertj.core.api.Assertions.assertThatThrownBy(callable)
                .isInstanceOf(ApiException.class)
                .satisfies(e -> org.assertj.core.api.Assertions.assertThat(((ApiException) e).getCode())
                        .isEqualTo(ErrorCode.AUTH_FORBIDDEN));
    }
}
