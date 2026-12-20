package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceGpsQualityJpaEntity;

public final class DeviceGpsQualityMapper {

    private DeviceGpsQualityMapper() {
    }

    /** NOT NULL column: a null source must never reach an explicit INSERT/UPDATE. */
    private static String staticSourceOr(String value) {
        return value == null || value.isEmpty() ? "MODEL_DEFAULT" : value;
    }

    public static DeviceGpsQualityJpaEntity toJpaEntity(DeviceGpsQuality quality) {
        DeviceGpsQualityJpaEntity jpa = new DeviceGpsQualityJpaEntity();
        jpa.setDeviceId(quality.getDeviceId());
        jpa.setEP50M(quality.getEP50M());
        jpa.setEP95M(quality.getEP95M());
        jpa.setEStaticM(quality.getEStaticM());
        jpa.setEStaticSource(staticSourceOr(quality.getEStaticSource()));
        jpa.setThresholdOverrideM(quality.getThresholdOverrideM());
        jpa.setEffectiveSince(quality.getEffectiveSince());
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
        existing.setEStaticSource(staticSourceOr(quality.getEStaticSource()));
        // threshold_override_m is deliberately NOT copied here (#141 B4):
        // full-row saves come from recompute / feedback with the field left
        // null, and overwriting would silently wipe the rancher's override
        // on every nightly recompute. It is written only through the
        // targeted updateThresholdOverride query (audit preservation).
        // effective_since is exempt for the same reason (lifecycle spec
        // §2.1, M3): recompute builds this domain object without the field,
        // so a copy here would reset the trust start back to NULL on every
        // 03:20 cron / session-finish recompute and hollow out the hard
        // cut. Its only writers are the targeted updateEffectiveSince
        // query + minimal-row INSERT in the repository implementation.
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
        quality.setEStaticSource(jpa.getEStaticSource());
        quality.setThresholdOverrideM(jpa.getThresholdOverrideM());
        quality.setEffectiveSince(jpa.getEffectiveSince());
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
