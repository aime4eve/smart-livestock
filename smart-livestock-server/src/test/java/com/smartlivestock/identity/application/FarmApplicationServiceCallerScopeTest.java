package com.smartlivestock.identity.application;

import com.smartlivestock.identity.application.dto.FarmDto;
import com.smartlivestock.identity.domain.model.Farm;
import com.smartlivestock.identity.domain.repository.FarmRepository;
import com.smartlivestock.identity.domain.repository.TenantRepository;
import com.smartlivestock.identity.domain.repository.UserFarmAssignmentRepository;
import com.smartlivestock.identity.domain.repository.UserRepository;
import com.smartlivestock.identity.domain.port.RanchCommandPort;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataFarmRepository;
import com.smartlivestock.identity.infrastructure.persistence.entity.FarmJpaEntity;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.security.ApiKeyAuthFilter;
import com.smartlivestock.shared.security.SwitchedContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the caller-scoped farm list semantics introduced by #119:
 * OWNER/WORKER see only farms with an ACTIVE membership row, B2B_ADMIN and
 * API keys see the whole tenant, soft-deleted farms never leak, and
 * super-admin switched-context sessions keep their tenant-wide semantics.
 */
@ExtendWith(MockitoExtension.class)
class FarmApplicationServiceCallerScopeTest {

    private static final Long TENANT_ID = 10L;

    @Mock private FarmRepository farmRepository;
    @Mock private SpringDataFarmRepository persistenceContext;
    @Mock private TenantRepository tenantRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserFarmAssignmentRepository assignmentRepository;
    @Mock private RanchCommandPort ranchCommandPort;

    private FarmApplicationService service;

    @BeforeEach
    void setUp() {
        TenantZoneResolver zoneResolver = mock(TenantZoneResolver.class,
                withSettings().defaultAnswer(inv -> java.time.ZoneId.class.equals(inv.getMethod().getReturnType())
                        ? java.time.ZoneOffset.UTC : org.mockito.Answers.RETURNS_DEFAULTS.answer(inv)));
        service = new FarmApplicationService(zoneResolver, farmRepository, persistenceContext,
                tenantRepository, userRepository, assignmentRepository, ranchCommandPort,
                mock(com.smartlivestock.ranch.application.signal.SignalRevisionService.class));
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void ownerSeesOnlyMembershipFarmsWithoutDeletedOnes() {
        authenticate("ROLE_OWNER");
        when(persistenceContext.findActiveAssignedFarmsForUser(7L, TENANT_ID))
                .thenReturn(List.of(jpaFarm(1L, "我的牧场", null)));

        List<FarmDto> farms = service.listFarmsForCaller(TENANT_ID);

        assertEquals(List.of(1L), farms.stream().map(FarmDto::id).toList());
        verify(persistenceContext).findActiveAssignedFarmsForUser(7L, TENANT_ID);
        verify(persistenceContext, never()).findByTenantIdAndDeletedAtIsNull(any());
    }

    @Test
    void workerSeesOnlyMembershipFarms() {
        authenticate(9L, "ROLE_WORKER");
        when(persistenceContext.findActiveAssignedFarmsForUser(9L, TENANT_ID))
                .thenReturn(List.of(jpaFarm(2L, "值班牧场", null)));

        List<FarmDto> farms = service.listFarmsForCaller(TENANT_ID);

        assertEquals(List.of(2L), farms.stream().map(FarmDto::id).toList());
        verify(persistenceContext).findActiveAssignedFarmsForUser(9L, TENANT_ID);
    }

    @Test
    void b2bAdminSeesWholeTenantWithoutDeletedFarms() {
        authenticate("ROLE_B2B_ADMIN");
        when(persistenceContext.findByTenantIdAndDeletedAtIsNull(TENANT_ID))
                .thenReturn(List.of(jpaFarm(1L, "a", null), jpaFarm(2L, "b", null)));

        List<FarmDto> farms = service.listFarmsForCaller(TENANT_ID);

        assertEquals(2, farms.size());
        verify(persistenceContext).findByTenantIdAndDeletedAtIsNull(TENANT_ID);
        verify(persistenceContext, never()).findActiveAssignedFarmsForUser(any(), any());
    }

    @Test
    void switchedContextKeepsTenantWideSemantics() {
        authenticate(7L, new SwitchedContext.Marker(99L), "ROLE_OWNER");
        // The switched context deliberately includes soft-deleted farms — this
        // is the pre-existing full-visibility behavior we must keep (#119).
        when(persistenceContext.findByTenantId(TENANT_ID))
                .thenReturn(List.of(jpaFarm(1L, "a", null), jpaFarm(6L, "deleted", Instant.now())));

        List<FarmDto> farms = service.listFarmsForCaller(TENANT_ID);

        assertEquals(2, farms.size());
        verify(persistenceContext).findByTenantId(TENANT_ID);
        verify(persistenceContext, never()).findActiveAssignedFarmsForUser(any(), any());
    }

    @Test
    void apiKeyRequestSeesWholeTenantWithoutDeletedFarms() {
        authenticate("ROLE_ADMIN");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(ApiKeyAuthFilter.ATTR_API_KEY, 3L);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        when(persistenceContext.findByTenantIdAndDeletedAtIsNull(TENANT_ID)).thenReturn(List.of());

        assertTrue(service.listFarmsForCaller(TENANT_ID).isEmpty());
        verify(persistenceContext).findByTenantIdAndDeletedAtIsNull(TENANT_ID);
    }

    @Test
    void tenantWideListExcludesSoftDeletedFarms() {
        when(persistenceContext.findByTenantIdAndDeletedAtIsNull(TENANT_ID))
                .thenReturn(List.of(jpaFarm(1L, "a", null)));

        assertEquals(1, service.listFarms(TENANT_ID).size());
        verify(persistenceContext).findByTenantIdAndDeletedAtIsNull(TENANT_ID);
        verify(persistenceContext, never()).findByTenantId(any());
    }

    @Test
    void getFarmRejectsSoftDeletedFarm() {
        when(persistenceContext.findById(6L)).thenReturn(java.util.Optional.of(jpaFarm(6L, "deleted", Instant.now())));

        assertThrows(ApiException.class, () -> service.getFarm(6L));
        assertThrows(ApiException.class, () -> service.getFarmEntity(6L));
    }

    private void authenticate(String... authorities) {
        authenticate(7L, null, authorities);
    }

    private void authenticate(Long userId, String... authorities) {
        authenticate(userId, null, authorities);
    }

    private void authenticate(Long userId, SwitchedContext.Marker details, String... authorities) {
        List<SimpleGrantedAuthority> granted = java.util.Arrays.stream(authorities)
                .map(SimpleGrantedAuthority::new).toList();
        Authentication authentication = new UsernamePasswordAuthenticationToken(userId, "n/a", granted);
        if (details != null) {
            authentication = new UsernamePasswordAuthenticationToken(7L, "n/a", granted) {
                @Override
                public Object getDetails() {
                    return details;
                }
            };
        }
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private FarmJpaEntity jpaFarm(Long id, String name, Instant deletedAt) {
        FarmJpaEntity farm = new FarmJpaEntity();
        farm.setId(id);
        farm.setTenantId(TENANT_ID);
        farm.setName(name);
        farm.setDeletedAt(deletedAt);
        return farm;
    }
}
