package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceGpsQualityJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;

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

    /**
     * Targeted trust-start write (lifecycle spec §2.1, M3) — the only UPDATE
     * path for {@code effective_since}, kept out of the full-row save so
     * recomputes preserve it. A null clears the column (the A6 escape hatch:
     * an over-eager trust start can be cleared back to current behaviour).
     * Flush/clear flags mirror {@link #updateThresholdOverride} for the same
     * same-transaction re-read reason (bulk JPQL bypasses the persistence
     * context).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update DeviceGpsQualityJpaEntity e set e.effectiveSince = :effectiveSince "
            + "where e.deviceId = :deviceId")
    int updateEffectiveSince(@Param("deviceId") Long deviceId,
                             @Param("effectiveSince") Instant effectiveSince);

    /**
     * Minimal-row INSERT used when {@code updateEffectiveSince} finds no row
     * for the device: fills only the NOT NULL columns with their legal
     * defaults (e_static_source and updated_at come from the DB column
     * defaults) and carries the requested trust start in the same statement.
     *
     * <p>{@code ON CONFLICT (device_id) DO NOTHING} is load-bearing (review
     * P3-1): the nightly {@code recomputeAll()} batch runs in ONE
     * transaction that inserts missing rows device by device — a caller
     * racing it may pass the exists-check with no row and then collide on
     * the primary key at insert time. Without DO NOTHING that unique
     * violation would roll back the whole batch (and, in Task 5, the
     * binding transaction with it).</p>
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "INSERT INTO device_gps_quality "
            + "(device_id, confidence, source, sample_count, rest_sample_count, effective_since) "
            + "VALUES (:deviceId, 'UNCALIBRATED', 'DEFAULT', 0, 0, :effectiveSince) "
            + "ON CONFLICT (device_id) DO NOTHING", nativeQuery = true)
    int insertMinimalRowWithEffectiveSince(@Param("deviceId") Long deviceId,
                                           @Param("effectiveSince") Instant effectiveSince);
}
