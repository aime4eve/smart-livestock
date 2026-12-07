package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;

import java.util.Optional;

public interface DeviceGpsQualityRepository {

    DeviceGpsQuality save(DeviceGpsQuality quality);

    Optional<DeviceGpsQuality> findById(Long deviceId);
}
