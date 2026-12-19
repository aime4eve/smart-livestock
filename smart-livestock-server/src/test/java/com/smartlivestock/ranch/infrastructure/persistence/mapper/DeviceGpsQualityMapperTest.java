package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceGpsQualityJpaEntity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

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

    /**
     * Lifecycle spec §2.1 (Task 2, M3, review ISS-02): effective_since is
     * written only through the targeted repository query. The update
     * direction (full-row save path of recompute / confidence downgrade —
     * fed with domain objects that carry no effectiveSince) must never
     * clobber it, or every nightly 03:20 recompute would reset the trust
     * start to NULL and hollow out the hard cut. Insert and read directions
     * carry the value — same invariant shape as threshold_override_m above.
     */
    @Test
    void updateEntityNeverTouchesEffectiveSinceButInsertAndReadCarryIt() {
        Instant trustStart = Instant.parse("2026-12-20T03:00:00Z");

        // Update direction: a recompute-shaped object (no effectiveSince)
        // saved over a row that has one — the value must survive untouched.
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(1L);
        quality.setConfidence("UNCALIBRATED");
        quality.setSource("DEFAULT");

        DeviceGpsQualityJpaEntity existing = new DeviceGpsQualityJpaEntity();
        existing.setEffectiveSince(trustStart);
        DeviceGpsQualityMapper.updateEntity(existing, quality);
        assertThat(existing.getEffectiveSince()).isEqualTo(trustStart);

        // Insert direction carries the value when the caller sets it.
        quality.setEffectiveSince(trustStart.plusSeconds(60));
        DeviceGpsQualityJpaEntity inserted = DeviceGpsQualityMapper.toJpaEntity(quality);
        assertThat(inserted.getEffectiveSince()).isEqualTo(trustStart.plusSeconds(60));

        // Read direction round-trips it (T8 needs the stored lower bound).
        DeviceGpsQuality read = DeviceGpsQualityMapper.toDomain(inserted);
        assertThat(read.getEffectiveSince()).isEqualTo(trustStart.plusSeconds(60));
    }
}
