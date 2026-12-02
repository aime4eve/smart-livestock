package com.smartlivestock.identity.domain.port;

import com.smartlivestock.identity.domain.port.dto.InstallationDto;

import java.util.List;

public interface IoTQueryPort {
    /**
     * Active (removed_at IS NULL) installations on the farm's livestock
     * (NIX-202 farm device caliber: installation ⋈ livestock.farm_id).
     */
    List<InstallationDto> findInstallationsByFarmId(Long farmId);

    /**
     * Distinct devices with a live installation on the farm whose
     * runtimeStatus is "online" (NIX-202 online caliber: runtimeStatus,
     * never lifecycle status).
     */
    long countOnlineDevicesByFarm(Long farmId);

    long countActiveDevicesByTenant();
}
