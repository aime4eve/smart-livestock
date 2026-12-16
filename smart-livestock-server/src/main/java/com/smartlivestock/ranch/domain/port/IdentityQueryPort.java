package com.smartlivestock.ranch.domain.port;

import com.smartlivestock.ranch.domain.port.dto.FarmInfo;

import java.util.List;
import java.util.Optional;

public interface IdentityQueryPort {
    Optional<FarmInfo> findFarmById(Long farmId);

    /**
     * Farm ids owned by one tenant — the tenant filter of the platform
     * device-alert listing (issue #126). Empty when the tenant has no farms.
     */
    List<Long> findFarmIdsByTenantId(Long tenantId);

    /** Every farm id — the unfiltered platform listing scope (#126). */
    List<Long> findAllFarmIds();
}
