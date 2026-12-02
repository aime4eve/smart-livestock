package com.smartlivestock.identity.infrastructure.acl;

import com.smartlivestock.identity.domain.port.IoTQueryPort;
import com.smartlivestock.identity.domain.port.dto.InstallationDto;
import com.smartlivestock.iot.application.DeviceApplicationService;
import com.smartlivestock.iot.application.InstallationApplicationService;
import com.smartlivestock.ranch.application.LivestockApplicationService;

import org.springframework.stereotype.Component;

import java.util.List;

/**
 * ACL bridge identity → iot/ranch. Farm-scoped queries resolve
 * farm → livestock (ranch) → active installations (iot) → runtime state
 * (iot) with count queries only (NIX-202 caliber fix).
 */
@Component("identityIoTQueryPort")
public class IoTQueryPortImpl implements IoTQueryPort {

    private final InstallationApplicationService installationApplicationService;
    private final DeviceApplicationService deviceApplicationService;
    private final LivestockApplicationService livestockApplicationService;

    public IoTQueryPortImpl(InstallationApplicationService installationApplicationService,
                             DeviceApplicationService deviceApplicationService,
                             LivestockApplicationService livestockApplicationService) {
        this.installationApplicationService = installationApplicationService;
        this.deviceApplicationService = deviceApplicationService;
        this.livestockApplicationService = livestockApplicationService;
    }

    @Override
    public List<InstallationDto> findInstallationsByFarmId(Long farmId) {
        List<Long> livestockIds = farmLivestockIds(farmId);
        if (livestockIds.isEmpty()) {
            return List.of();
        }
        return installationApplicationService.findActiveByLivestockIds(livestockIds).stream()
                // deviceType/deviceStatus have no consumer yet (B2B dashboard only
                // counts distinct deviceIds); keep them unset instead of issuing
                // a device lookup per installation.
                .map(installation -> new InstallationDto(
                        installation.id(), installation.deviceId(), installation.livestockId(), null, null))
                .toList();
    }

    @Override
    public long countOnlineDevicesByFarm(Long farmId) {
        List<Long> livestockIds = farmLivestockIds(farmId);
        if (livestockIds.isEmpty()) {
            return 0L;
        }
        List<Long> deviceIds = installationApplicationService.findActiveByLivestockIds(livestockIds).stream()
                .map(com.smartlivestock.iot.application.dto.InstallationDto::deviceId)
                .distinct()
                .toList();
        if (deviceIds.isEmpty()) {
            return 0L;
        }
        return deviceApplicationService.countOnlineByIds(deviceIds);
    }

    @Override
    public long countActiveDevicesByTenant() {
        return deviceApplicationService.countActiveByTenant();
    }

    private List<Long> farmLivestockIds(Long farmId) {
        if (farmId == null) {
            return List.of();
        }
        return livestockApplicationService.listByFarm(farmId).stream()
                .map(com.smartlivestock.ranch.application.dto.LivestockDto::id)
                .toList();
    }
}
