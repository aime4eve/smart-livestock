package com.smartlivestock.identity.interfaces.admin;

import com.smartlivestock.iot.application.DeviceApplicationService;
import com.smartlivestock.ranch.application.AlertApplicationService;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataFarmRepository;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataTenantRepository;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * NIX-202: admin platform dashboard summary must report real cross-context
 * counts (non-deleted devices, ACTIVE alerts) instead of hardcoded zeros.
 */
@ExtendWith(MockitoExtension.class)
class DashboardAdminControllerTest {

    @Mock
    private SpringDataTenantRepository springDataTenantRepository;
    @Mock
    private SpringDataFarmRepository springDataFarmRepository;
    @Mock
    private SpringDataUserRepository springDataUserRepository;
    @Mock
    private DeviceApplicationService deviceApplicationService;
    @Mock
    private AlertApplicationService alertApplicationService;

    @InjectMocks
    private DashboardAdminController controller;

    @Test
    @SuppressWarnings("unchecked")
    void summaryReportsDeviceAndActiveAlertCountsFromQueries() {
        when(springDataTenantRepository.count()).thenReturn(3L);
        when(springDataFarmRepository.count()).thenReturn(5L);
        when(springDataUserRepository.count()).thenReturn(7L);
        when(deviceApplicationService.countAll()).thenReturn(195L);
        when(alertApplicationService.countByStatus(AlertStatus.ACTIVE)).thenReturn(9L);

        Map<String, Object> data = controller.getDashboard().getBody().getData();
        Map<String, Object> summary = (Map<String, Object>) data.get("summary");

        assertThat(((Number) summary.get("deviceCount")).longValue()).isEqualTo(195L);
        assertThat(((Number) summary.get("activeAlertCount")).longValue()).isEqualTo(9L);
        verify(deviceApplicationService).countAll();
        verify(alertApplicationService).countByStatus(AlertStatus.ACTIVE);
    }
}
