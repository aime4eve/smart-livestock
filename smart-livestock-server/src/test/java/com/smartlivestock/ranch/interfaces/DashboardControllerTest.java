package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.AlertApplicationService;
import com.smartlivestock.ranch.application.FenceApplicationService;
import com.smartlivestock.ranch.application.LivestockApplicationService;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmDeviceStatsInfo;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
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
 * NIX-202: the farm dashboard's onlineDeviceCount must be scoped to the
 * farm (farmId actually passed down) and follow the runtimeStatus online
 * caliber — previously it was a tenant-wide lifecycle ACTIVE count that
 * dropped the farmId argument.
 */
@ExtendWith(MockitoExtension.class)
class DashboardControllerTest {

    private static final Long FARM_ID = 5L;

    @Mock
    private LivestockApplicationService livestockApplicationService;
    @Mock
    private AlertApplicationService alertApplicationService;
    @Mock
    private FenceApplicationService fenceApplicationService;
    @Mock
    private IoTQueryPort ioTQueryPort;
    @Mock
    private LivestockRepository livestockRepository;
    @Mock
    private FenceRepository fenceRepository;

    @InjectMocks
    private DashboardController controller;

    @Test
    void summaryScopesOnlineDeviceCountToFarm() {
        when(livestockApplicationService.listByFarm(FARM_ID)).thenReturn(List.of());
        when(alertApplicationService.listByFarm(FARM_ID)).thenReturn(List.of());
        when(fenceApplicationService.listByFarm(FARM_ID)).thenReturn(List.of());
        when(livestockRepository.findByFarmId(FARM_ID)).thenReturn(List.of());
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of());
        when(ioTQueryPort.getDeviceStatsByFarm(FARM_ID)).thenReturn(new FarmDeviceStatsInfo(5, 3));

        Map<String, Object> data = controller.summary(FARM_ID).getBody().getData();

        assertThat(((Number) data.get("onlineDeviceCount")).longValue()).isEqualTo(3L);
        verify(ioTQueryPort).getDeviceStatsByFarm(FARM_ID);
    }
}
