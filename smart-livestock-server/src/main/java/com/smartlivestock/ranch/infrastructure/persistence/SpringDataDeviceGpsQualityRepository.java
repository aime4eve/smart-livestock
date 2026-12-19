package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceGpsQualityJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

public interface SpringDataDeviceGpsQualityRepository
        extends JpaRepository<DeviceGpsQualityJpaEntity, Long> {

    /**
     * Targeted override write (#141 B4, Task 8) — the only write path for
     * {@code threshold_override_m}, kept out of the full-row save so
     * recomputes preserve the rancher's setting. A null clears the column.
     *
     * <p>{@code flushAutomatically}/{@code clearAutomatically}: the PUT path
     * reads {@code findById} before this update and
     * {@link com.smartlivestock.ranch.application.quality.ThresholdOverrideService#status}
     * re-reads it in the same transaction to build the response. A bulk JPQL
     * update bypasses the persistence context, so without the automatic
     * flush/clear the re-read served the stale pre-update snapshot
     * (ZCode #141 integration finding O1: PUT echoed {@code
     * thresholdOverrideM=null}).</p>
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update DeviceGpsQualityJpaEntity e set e.thresholdOverrideM = :overrideM "
            + "where e.deviceId = :deviceId")
    int updateThresholdOverride(@Param("deviceId") Long deviceId,
                                @Param("overrideM") BigDecimal overrideM);
}
