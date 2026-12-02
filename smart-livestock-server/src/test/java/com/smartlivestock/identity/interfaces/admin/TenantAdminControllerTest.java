package com.smartlivestock.identity.interfaces.admin;

import com.smartlivestock.identity.application.TenantApplicationService;
import com.smartlivestock.identity.application.TenantLifecycleService;
import com.smartlivestock.identity.application.TenantZoneResolver;
import com.smartlivestock.iot.application.DeviceApplicationService;
import com.smartlivestock.identity.domain.repository.FarmRepository;
import com.smartlivestock.identity.domain.repository.UserRepository;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataTenantRepository;
import com.smartlivestock.identity.infrastructure.persistence.entity.TenantJpaEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * NIX-202: tenant card deviceCount must come from the device-page caliber
 * query (tenant_id = ? AND deleted_at IS NULL) instead of a hardcoded zero.
 */
@ExtendWith(MockitoExtension.class)
class TenantAdminControllerTest {

    private static final Long TENANT_ID = 3L;

    @Mock
    private SpringDataTenantRepository springDataTenantRepository;
    @Mock
    private TenantApplicationService tenantApplicationService;
    @Mock
    private FarmRepository farmRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private TenantZoneResolver tenantZoneResolver;
    @Mock
    private TenantLifecycleService tenantLifecycleService;
    @Mock
    private DeviceApplicationService deviceApplicationService;

    @InjectMocks
    private TenantAdminController controller;

    private static TenantJpaEntity tenant() {
        TenantJpaEntity tenant = new TenantJpaEntity();
        tenant.setId(TENANT_ID);
        tenant.setName("Tenant A");
        tenant.setStatus("active");
        tenant.setPhase("batch");
        tenant.setTimezone("Asia/Shanghai");
        return tenant;
    }

    @Test
    @SuppressWarnings("unchecked")
    void listTenantsReportsDeviceCountFromQuery() {
        when(springDataTenantRepository.findAll()).thenReturn(List.of(tenant()));
        when(farmRepository.findByTenantId(TENANT_ID)).thenReturn(List.of());
        when(userRepository.findByTenantId(TENANT_ID)).thenReturn(List.of());
        when(deviceApplicationService.countByTenant(TENANT_ID)).thenReturn(42L);
        when(tenantZoneResolver.utcOffsetMinutes(TENANT_ID)).thenReturn(480);

        Map<String, Object> data = controller.listTenants(1, 20, null, null, null, false)
                .getBody().getData();

        List<Map<String, Object>> items = (List<Map<String, Object>>) data.get("items");
        assertThat(((Number) items.get(0).get("deviceCount")).longValue()).isEqualTo(42L);
        verify(deviceApplicationService).countByTenant(TENANT_ID);
    }

    @Test
    @SuppressWarnings("unchecked")
    void getTenantReportsDeviceCountFromQueryAndKeepsLicenseField() {
        when(springDataTenantRepository.findById(TENANT_ID)).thenReturn(java.util.Optional.of(tenant()));
        when(farmRepository.findByTenantId(TENANT_ID)).thenReturn(List.of());
        when(userRepository.findByTenantId(TENANT_ID)).thenReturn(List.of());
        when(deviceApplicationService.countByTenant(TENANT_ID)).thenReturn(42L);
        when(tenantZoneResolver.utcOffsetMinutes(TENANT_ID)).thenReturn(480);

        Map<String, Object> data = controller.getTenant(TENANT_ID).getBody().getData();

        assertThat(((Number) data.get("deviceCount")).longValue()).isEqualTo(42L);
        // Licenses live on the external agentic platform — field stays but is
        // not faked with a local count (documented NIX-202 residual).
        assertThat(((Number) data.get("activeLicenseCount")).longValue()).isZero();
        verify(deviceApplicationService).countByTenant(TENANT_ID);
    }
}
