package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceGpsQualityJpaEntity;

public final class DeviceGpsQualityMapper {

    private DeviceGpsQualityMapper() {
    }

    public static DeviceGpsQualityJpaEntity toJpaEntity(DeviceGpsQuality quality) {
        DeviceGpsQualityJpaEntity jpa = new DeviceGpsQualityJpaEntity();
        jpa.setDeviceId(quality.getDeviceId());
        jpa.setEP50M(quality.getEP50M());
        jpa.setEP95M(quality.getEP95M());
        jpa.setEStaticM(quality.getEStaticM());
        jpa.setConfidence(quality.getConfidence());
        jpa.setSource(quality.getSource());
        jpa.setSampleCount(quality.getSampleCount() == null ? 0 : quality.getSampleCount());
        jpa.setRestSampleCount(quality.getRestSampleCount() == null ? 0 : quality.getRestSampleCount());
        jpa.setSnrMedian(quality.getSnrMedian());
        jpa.setWindowStart(quality.getWindowStart());
        jpa.setWindowEnd(quality.getWindowEnd());
        jpa.setDetails(quality.getDetails());
        jpa.setUpdatedAt(quality.getUpdatedAt());
        return jpa;
    }

    public static void updateEntity(DeviceGpsQualityJpaEntity existing, DeviceGpsQuality quality) {
        existing.setEP50M(quality.getEP50M());
        existing.setEP95M(quality.getEP95M());
        existing.setEStaticM(quality.getEStaticM());
        existing.setConfidence(quality.getConfidence());
        existing.setSource(quality.getSource());
        existing.setSampleCount(quality.getSampleCount() == null ? 0 : quality.getSampleCount());
        existing.setRestSampleCount(quality.getRestSampleCount() == null ? 0 : quality.getRestSampleCount());
        existing.setSnrMedian(quality.getSnrMedian());
        existing.setWindowStart(quality.getWindowStart());
        existing.setWindowEnd(quality.getWindowEnd());
        existing.setDetails(quality.getDetails());
        existing.setUpdatedAt(quality.getUpdatedAt());
    }

    public static DeviceGpsQuality toDomain(DeviceGpsQualityJpaEntity jpa) {
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(jpa.getDeviceId());
        quality.setEP50M(jpa.getEP50M());
        quality.setEP95M(jpa.getEP95M());
        quality.setEStaticM(jpa.getEStaticM());
        quality.setConfidence(jpa.getConfidence());
        quality.setSource(jpa.getSource());
        quality.setSampleCount(jpa.getSampleCount());
        quality.setRestSampleCount(jpa.getRestSampleCount());
        quality.setSnrMedian(jpa.getSnrMedian());
        quality.setWindowStart(jpa.getWindowStart());
        quality.setWindowEnd(jpa.getWindowEnd());
        quality.setDetails(jpa.getDetails());
        quality.setUpdatedAt(jpa.getUpdatedAt());
        return quality;
    }
}
