package com.smartlivestock.identity.infrastructure.acl;

import com.smartlivestock.iot.application.DeviceApplicationService;
import com.smartlivestock.iot.application.InstallationApplicationService;
import com.smartlivestock.iot.application.dto.InstallationDto;
import com.smartlivestock.ranch.application.LivestockApplicationService;
import com.smartlivestock.ranch.application.dto.LivestockDto;
import com.smartlivestock.ranch.domain.model.Livestock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * NIX-202: the identity-side IoT ACL must resolve farm → livestock →
 * active installations → runtime-online counts instead of returning
 * empty lists / constants.
 */
@ExtendWith(MockitoExtension.class)
class IoTQueryPortImplTest {

    private static final Long FARM_ID = 5L;

    @Mock
    private InstallationApplicationService installationApplicationService;

    @Mock
    private DeviceApplicationService deviceApplicationService;

    @Mock
    private LivestockApplicationService livestockApplicationService;

    @InjectMocks
    private IoTQueryPortImpl port;

    private static LivestockDto livestockOf(long id) {
        Livestock livestock = new Livestock(FARM_ID, "LIV-" + id, "ANGUS", "FEMALE", null, null);
        livestock.setId(id);
        return LivestockDto.from(livestock);
    }

    private static InstallationDto installationOf(long id, long deviceId, long livestockId) {
        return new InstallationDto(id, deviceId, livestockId, null, null, null, true);
    }

    @Test
    void findInstallationsByFarmIdMapsActiveInstallationsToIdentityDto() {
        when(livestockApplicationService.listByFarm(FARM_ID))
                .thenReturn(List.of(livestockOf(10L), livestockOf(11L)));
        when(installationApplicationService.findActiveByLivestockIds(List.of(10L, 11L)))
                .thenReturn(List.of(installationOf(1L, 7L, 10L), installationOf(2L, 8L, 11L)));

        List<com.smartlivestock.identity.domain.port.dto.InstallationDto> result =
                port.findInstallationsByFarmId(FARM_ID);

        assertThat(result).hasSize(2);
        assertThat(result).extracting(
                        com.smartlivestock.identity.domain.port.dto.InstallationDto::deviceId)
                .containsExactly(7L, 8L);
    }

    @Test
    void findInstallationsByFarmIdReturnsEmptyWhenFarmHasNoLivestock() {
        when(livestockApplicationService.listByFarm(FARM_ID)).thenReturn(List.of());

        assertThat(port.findInstallationsByFarmId(FARM_ID)).isEmpty();
        verifyNoInteractions(installationApplicationService);
    }

    @Test
    void findInstallationsByFarmIdReturnsEmptyForNullFarm() {
        assertThat(port.findInstallationsByFarmId(null)).isEmpty();
        verifyNoInteractions(livestockApplicationService, installationApplicationService);
    }

    @Test
    void countOnlineDevicesByFarmCountsDistinctDevicesViaRuntimeStatus() {
        when(livestockApplicationService.listByFarm(FARM_ID))
                .thenReturn(List.of(livestockOf(10L), livestockOf(11L)));
        // Device 7 re-bound across livestock appears twice — the port must
        // deduplicate before asking the device count (换绑只计 1).
        when(installationApplicationService.findActiveByLivestockIds(List.of(10L, 11L)))
                .thenReturn(List.of(
                        installationOf(1L, 7L, 10L),
                        installationOf(2L, 7L, 11L),
                        installationOf(3L, 9L, 11L)));
        when(deviceApplicationService.countOnlineByIds(List.of(7L, 9L))).thenReturn(1L);

        long online = port.countOnlineDevicesByFarm(FARM_ID);

        assertThat(online).isEqualTo(1L);
        verify(deviceApplicationService).countOnlineByIds(List.of(7L, 9L));
    }

    @Test
    void countOnlineDevicesByFarmReturnsZeroWhenFarmHasNoLivestock() {
        when(livestockApplicationService.listByFarm(FARM_ID)).thenReturn(List.of());

        assertThat(port.countOnlineDevicesByFarm(FARM_ID)).isZero();
        verifyNoInteractions(deviceApplicationService);
    }
}
