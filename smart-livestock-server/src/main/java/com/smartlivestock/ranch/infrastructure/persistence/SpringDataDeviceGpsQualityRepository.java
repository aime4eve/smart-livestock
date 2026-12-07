package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceGpsQualityJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataDeviceGpsQualityRepository
        extends JpaRepository<DeviceGpsQualityJpaEntity, Long> {
}
