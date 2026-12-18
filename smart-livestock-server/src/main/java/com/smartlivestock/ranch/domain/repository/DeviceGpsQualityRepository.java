package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeviceGpsQualityRepository {

    DeviceGpsQuality save(DeviceGpsQuality quality);

    Optional<DeviceGpsQuality> findById(Long deviceId);

    List<DeviceGpsQuality> findAllByIds(Collection<Long> deviceIds);

    /**
     * Targeted write of the override column only (#141 B4, Task 8): full-row
     * saves never carry {@code thresholdOverrideM} (the mapper keeps it out
     * of the update path), so recomputes and confidence downgrades cannot
     * clobber the rancher's setting. A {@code null} override clears it;
     * a missing row is a no-op.
     */
    void updateThresholdOverride(Long deviceId, BigDecimal overrideM);
}
