package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceGpsQualityJpaEntity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * M2 (P1 review): NOT NULL count columns must never receive an explicit NULL.
 * #141 B1/R3: same guard covers the new NOT NULL e_static_source column in
 * all three mapping directions.
 */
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

    @Test
    void eStaticSourceMapsAcrossAllThreeDirections() {
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(1L);
        quality.setEStaticSource("CALIBRATION_POINT");

        // Insert direction keeps the provenance.
        DeviceGpsQualityJpaEntity inserted = DeviceGpsQualityMapper.toJpaEntity(quality);
        assertThat(inserted.getEStaticSource()).isEqualTo("CALIBRATION_POINT");

        // Update direction keeps the provenance.
        DeviceGpsQualityJpaEntity existing = new DeviceGpsQualityJpaEntity();
        DeviceGpsQualityMapper.updateEntity(existing, quality);
        assertThat(existing.getEStaticSource()).isEqualTo("CALIBRATION_POINT");

        // Read direction round-trips the provenance.
        DeviceGpsQuality read = DeviceGpsQualityMapper.toDomain(inserted);
        assertThat(read.getEStaticSource()).isEqualTo("CALIBRATION_POINT");
    }

    @Test
    void nullEStaticSourceNormalizesToModelDefaultOnInsertAndUpdate() {
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(1L);
        quality.setConfidence("UNCALIBRATED");
        quality.setSource("DEFAULT");
        quality.setEStaticSource(null);

        DeviceGpsQualityJpaEntity inserted = DeviceGpsQualityMapper.toJpaEntity(quality);
        assertThat(inserted.getEStaticSource()).isEqualTo("MODEL_DEFAULT");

        DeviceGpsQualityJpaEntity existing = new DeviceGpsQualityJpaEntity();
        DeviceGpsQualityMapper.updateEntity(existing, quality);
        assertThat(existing.getEStaticSource()).isEqualTo("MODEL_DEFAULT");
    }

    /**
     * #141 B4 (Task 8): threshold_override_m is written only through the
     * targeted update query. The update direction (full-row save path of
     * recompute / feedback) must never clobber it — audit preservation —
     * while insert and read directions carry the value.
     */
    @Test
    void updateEntityNeverTouchesThresholdOverrideButInsertAndReadCarryIt() {
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(1L);
        quality.setConfidence("UNCALIBRATED");
        quality.setSource("DEFAULT");

        DeviceGpsQualityJpaEntity existing = new DeviceGpsQualityJpaEntity();
        existing.setThresholdOverrideM(new BigDecimal("18.00"));
        DeviceGpsQualityMapper.updateEntity(existing, quality);
        assertThat(existing.getThresholdOverrideM()).isEqualByComparingTo("18.00");

        quality.setThresholdOverrideM(new BigDecimal("10"));
        DeviceGpsQualityJpaEntity inserted = DeviceGpsQualityMapper.toJpaEntity(quality);
        assertThat(inserted.getThresholdOverrideM()).isEqualByComparingTo("10");

        DeviceGpsQuality read = DeviceGpsQualityMapper.toDomain(inserted);
        assertThat(read.getThresholdOverrideM()).isEqualByComparingTo("10");
    }
}
