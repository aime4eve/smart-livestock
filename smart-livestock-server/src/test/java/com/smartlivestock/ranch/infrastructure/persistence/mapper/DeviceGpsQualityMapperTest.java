package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceGpsQualityJpaEntity;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** M2 (P1 review): NOT NULL count columns must never receive an explicit NULL. */
class DeviceGpsQualityMapperTest {

    @Test
    void nullSampleCountsBecomeZeroOnInsertAndUpdate() {
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(1L);
        quality.setConfidence("UNCALIBRATED");
        quality.setSource("DEFAULT");
        quality.setSampleCount(null);
        quality.setRestSampleCount(null);

        DeviceGpsQualityJpaEntity inserted = DeviceGpsQualityMapper.toJpaEntity(quality);
        assertThat(inserted.getSampleCount()).isZero();
        assertThat(inserted.getRestSampleCount()).isZero();

        DeviceGpsQualityJpaEntity existing = new DeviceGpsQualityJpaEntity();
        DeviceGpsQualityMapper.updateEntity(existing, quality);
        assertThat(existing.getSampleCount()).isZero();
        assertThat(existing.getRestSampleCount()).isZero();
    }
}
