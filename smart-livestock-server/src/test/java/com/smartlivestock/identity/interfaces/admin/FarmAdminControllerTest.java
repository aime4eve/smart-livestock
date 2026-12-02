package com.smartlivestock.identity.interfaces.admin;

import com.smartlivestock.identity.application.FarmApplicationService;
import com.smartlivestock.identity.domain.port.IoTQueryPort;
import com.smartlivestock.identity.domain.port.dto.InstallationDto;
import com.smartlivestock.identity.domain.repository.TenantRepository;
import com.smartlivestock.identity.domain.repository.UserRepository;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataFarmRepository;
import com.smartlivestock.identity.infrastructure.persistence.entity.FarmJpaEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * NIX-202: farm card deviceCount must be the distinct devices behind the
 * farm's active installations (via the IoT ACL port) instead of zero.
 */
@ExtendWith(MockitoExtension.class)
class FarmAdminControllerTest {

    private static final Long FARM_ID = 5L;

    @Mock
    private SpringDataFarmRepository springDataFarmRepository;
    @Mock
    private FarmApplicationService farmApplicationService;
    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private IoTQueryPort ioTQueryPort;

    @InjectMocks
    private FarmAdminController controller;

    private static FarmJpaEntity farm() {
        FarmJpaEntity farm = new FarmJpaEntity();
        farm.setId(FARM_ID);
        farm.setTenantId(7L);
        farm.setName("Farm A");
        farm.setCreatedAt(Instant.now());
        return farm;
    }

    private static InstallationDto installationOf(long id, long deviceId) {
        return new InstallationDto(id, deviceId, 10L, null, null);
    }

    @Test
    void getFarmReportsDistinctDeviceCountFromPort() {
        when(springDataFarmRepository.findById(FARM_ID)).thenReturn(Optional.of(farm()));
        when(userRepository.findByTenantId(7L)).thenReturn(List.of());
        // Device 7 re-bound across livestock (two port rows) counts once.
        when(ioTQueryPort.findInstallationsByFarmId(FARM_ID)).thenReturn(List.of(
                installationOf(1L, 7L), installationOf(2L, 7L), installationOf(3L, 8L)));

        Map<String, Object> data = controller.getFarm(FARM_ID).getBody().getData();

        assertThat(((Number) data.get("deviceCount")).longValue()).isEqualTo(2L);
        verify(ioTQueryPort).findInstallationsByFarmId(FARM_ID);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listFarmsReportsDistinctDeviceCountPerFarm() {
        when(springDataFarmRepository.findAll()).thenReturn(List.of(farm()));
        when(tenantRepository.findById(7L)).thenReturn(Optional.empty());
        when(userRepository.findByTenantId(7L)).thenReturn(List.of());
        when(ioTQueryPort.findInstallationsByFarmId(FARM_ID)).thenReturn(List.of(
                installationOf(1L, 7L), installationOf(2L, 7L)));

        Map<String, Object> data = controller.listFarms(1, 20, null, null, null)
                .getBody().getData();

        List<Map<String, Object>> items = (List<Map<String, Object>>) data.get("items");
        assertThat(((Number) items.get(0).get("deviceCount")).longValue()).isEqualTo(1L);
    }
}
