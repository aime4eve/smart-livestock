package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeviceGpsQualityRepository {

    DeviceGpsQuality save(DeviceGpsQuality quality);

    Optional<DeviceGpsQuality> findById(Long deviceId);

    List<DeviceGpsQuality> findAllByIds(Collection<Long> deviceIds);
}
