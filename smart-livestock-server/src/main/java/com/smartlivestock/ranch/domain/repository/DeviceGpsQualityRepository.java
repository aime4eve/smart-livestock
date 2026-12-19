package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;

import java.math.BigDecimal;
import java.time.Instant;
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

    /**
     * Targeted write of the trust-start column only (lifecycle spec §2.1,
     * Task 2): full-row saves never carry {@code effectiveSince} (the mapper
     * keeps it out of the update path and recompute builds objects without
     * it), so nightly recomputes and confidence downgrades cannot clobber
     * it. A {@code null} instant clears the column (the A6 escape hatch);
     * a missing row is created minimally (legal NOT NULL defaults) instead
     * of failing.
     *
     * <p>Clamping is NOT this method's job: callers (bind-time
     * markTrustStart, admin invalidation/trust-start endpoints) must clamp
     * the instant into [2026-12-18 12:00 UTC, now] BEFORE calling — this is
     * the persistence carrier only.</p>
     */
    void updateEffectiveSince(Long deviceId, Instant effectiveSince);
}
