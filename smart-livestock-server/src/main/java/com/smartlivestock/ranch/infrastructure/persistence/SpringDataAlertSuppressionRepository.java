package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.AlertSuppressionJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Spring Data channel for alert_suppressions. Every modifying query here
 * (the native upsert and the four clears) carries
 * {@code @Modifying(clearAutomatically = true, flushAutomatically = true)}:
 * bulk statements bypass the persistence context, and the flags are what
 * keeps same-transaction re-reads correct (see
 * {@code ThresholdOverridePersistenceIntegrationTest}).
 */
public interface SpringDataAlertSuppressionRepository extends JpaRepository<AlertSuppressionJpaEntity, Long> {

    /** The ACTIVE suppression of one exact scope. */
    Optional<AlertSuppressionJpaEntity> findByFarmIdAndScopeKeyAndClearedAtIsNull(Long farmId, String scopeKey);

    /** All ACTIVE suppressions of a livestock on one fence (any scene). */
    List<AlertSuppressionJpaEntity> findByLivestockIdAndFenceIdAndClearedAtIsNull(Long livestockId, Long fenceId);

    /** Every version of the scope's rows (active + cleared, no guaranteed order) — history helper. */
    List<AlertSuppressionJpaEntity> findByFarmIdAndScopeKey(Long farmId, String scopeKey);

    /** Active suppression alert ids (NEEDS_ON_SITE dismissals) excluded from ranch-side counts. */
    @Query("SELECT s.suppressedAlertId FROM AlertSuppressionJpaEntity s "
            + "WHERE s.farmId = :farmId AND s.clearedAt IS NULL AND s.suppressedAlertId IS NOT NULL")
    Set<Long> findActiveSuppressedAlertIds(@Param("farmId") Long farmId);

    /**
     * Insert-or-update keyed by the partial unique index
     * uq_alert_suppressions_active (farm_id, scope_key) WHERE cleared_at IS NULL:
     * the conflict target carries the same index predicate. On conflict every
     * mutable column is refreshed from the new row — suppression never stacks,
     * an escalation/refresh replaces the active record wholesale (locator
     * columns, scene, phase rank, severity, dismissed alert id, operator and
     * time). cleared_at/cleared_reason are reset too so a stale cleared flag
     * can never survive on the ACTIVE row.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "INSERT INTO alert_suppressions "
            + "(farm_id, alert_type, livestock_id, fence_id, device_id, scene, scope_key, "
            + "suppressed_phase_rank, suppressed_severity, suppressed_alert_id, suppressed_by, suppressed_at) "
            + "VALUES (:farmId, :alertType, :livestockId, :fenceId, :deviceId, :scene, :scopeKey, "
            + ":phaseRank, :severity, :suppressedAlertId, :suppressedBy, :suppressedAt) "
            + "ON CONFLICT (farm_id, scope_key) WHERE cleared_at IS NULL DO UPDATE SET "
            + "alert_type = EXCLUDED.alert_type, "
            + "livestock_id = EXCLUDED.livestock_id, "
            + "fence_id = EXCLUDED.fence_id, "
            + "device_id = EXCLUDED.device_id, "
            + "scene = EXCLUDED.scene, "
            + "suppressed_phase_rank = EXCLUDED.suppressed_phase_rank, "
            + "suppressed_severity = EXCLUDED.suppressed_severity, "
            + "suppressed_alert_id = EXCLUDED.suppressed_alert_id, "
            + "suppressed_by = EXCLUDED.suppressed_by, "
            + "suppressed_at = EXCLUDED.suppressed_at, "
            + "cleared_at = NULL, "
            + "cleared_reason = NULL",
            nativeQuery = true)
    void upsertActive(@Param("farmId") Long farmId,
                      @Param("alertType") String alertType,
                      @Param("livestockId") Long livestockId,
                      @Param("fenceId") Long fenceId,
                      @Param("deviceId") Long deviceId,
                      @Param("scene") String scene,
                      @Param("scopeKey") String scopeKey,
                      @Param("phaseRank") Integer phaseRank,
                      @Param("severity") String severity,
                      @Param("suppressedAlertId") Long suppressedAlertId,
                      @Param("suppressedBy") Long suppressedBy,
                      @Param("suppressedAt") Instant suppressedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE AlertSuppressionJpaEntity s SET s.clearedAt = :at, s.clearedReason = :reason "
            + "WHERE s.livestockId = :livestockId AND s.fenceId = :fenceId AND s.clearedAt IS NULL")
    int clearByLivestockAndFence(@Param("livestockId") Long livestockId,
                                 @Param("fenceId") Long fenceId,
                                 @Param("reason") String reason,
                                 @Param("at") Instant at);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE AlertSuppressionJpaEntity s SET s.clearedAt = :at, s.clearedReason = :reason "
            + "WHERE s.fenceId = :fenceId AND s.clearedAt IS NULL")
    int clearByFence(@Param("fenceId") Long fenceId,
                     @Param("reason") String reason,
                     @Param("at") Instant at);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE AlertSuppressionJpaEntity s SET s.clearedAt = :at, s.clearedReason = :reason "
            + "WHERE s.livestockId = :livestockId AND s.clearedAt IS NULL")
    int clearByLivestock(@Param("livestockId") Long livestockId,
                         @Param("reason") String reason,
                         @Param("at") Instant at);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE AlertSuppressionJpaEntity s SET s.clearedAt = :at, s.clearedReason = :reason "
            + "WHERE s.deviceId = :deviceId AND s.alertType = :alertType AND s.clearedAt IS NULL")
    int clearByDeviceAndType(@Param("deviceId") Long deviceId,
                             @Param("alertType") String alertType,
                             @Param("reason") String reason,
                             @Param("at") Instant at);
}
