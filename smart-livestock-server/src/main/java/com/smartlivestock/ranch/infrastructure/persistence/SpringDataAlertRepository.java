package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.AlertJpaEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SpringDataAlertRepository extends JpaRepository<AlertJpaEntity, Long> {
    List<AlertJpaEntity> findByFarmId(Long farmId);

    List<AlertJpaEntity> findByFenceIdAndStatus(Long fenceId, String status);

    /** Platform-wide count by status string (admin dashboard, NIX-202). */
    long countByStatus(String status);

    List<AlertJpaEntity> findByLivestockIdAndTypeAndStatus(Long livestockId, String type, String status);
    List<AlertJpaEntity> findByDeviceIdAndTypeAndStatus(Long deviceId, String type, String status);
    List<AlertJpaEntity> findByDeviceIdAndTypeAndStatusIn(Long deviceId, String type, Collection<String> statuses);

    /** Episode boundary of the offline scheduler (#126): newest row of the device's offline tickets. */
    Optional<AlertJpaEntity> findTopByDeviceIdAndTypeOrderByCreatedAtDescIdDesc(Long deviceId, String type);
    List<AlertJpaEntity> findByLivestockIdAndStatusAndSource(Long livestockId, String status, String source);
    List<AlertJpaEntity> findByLivestockIdAndTypeAndCreatedAtBetween(
            Long livestockId, String type, java.time.Instant from, java.time.Instant to);
    List<AlertJpaEntity> findByFarmIdAndTypeInAndStatus(Long farmId, Collection<String> types, String status);
    List<AlertJpaEntity> findByFarmIdAndTypeAndStatus(Long farmId, String type, String status);
    List<AlertJpaEntity> findByFarmIdAndStatus(Long farmId, String status);
    List<AlertJpaEntity> findByFarmIdAndTypeInAndStatusInAndResolvedAtGreaterThanEqual(
            Long farmId, Collection<String> types, Collection<String> statuses, java.time.Instant resolvedAt);

    /** Alerts created since the instant — /health/stats daily trend input (NIX-323). */
    List<AlertJpaEntity> findByFarmIdAndCreatedAtGreaterThanEqual(Long farmId, java.time.Instant since);

    /** 7-day association window of the three-level engine (issue #78 R2). */
    @Query("SELECT a FROM AlertJpaEntity a WHERE a.livestockId = :livestockId "
            + "AND a.type IN ('FENCE_APPROACH', 'FENCE_BREACH') "
            + "AND a.createdAt >= :since")
    List<AlertJpaEntity> findFenceAlertsCreatedSince(
            @Param("livestockId") Long livestockId, @Param("since") java.time.Instant since);

    /** Association set: recent closed rows plus every still-ACTIVE fence row (M3). */
    @Query("SELECT DISTINCT a.fenceId FROM AlertJpaEntity a WHERE a.livestockId = :livestockId "
            + "AND a.type IN ('FENCE_APPROACH', 'FENCE_BREACH') AND a.fenceId IS NOT NULL "
            + "AND (a.status = 'ACTIVE' OR a.createdAt >= :since)")
    List<Long> findAssociatedFenceIds(
            @Param("livestockId") Long livestockId, @Param("since") java.time.Instant since);

    @Query("SELECT a FROM AlertJpaEntity a WHERE a.livestockId = :livestockId "
            + "AND a.type IN ('FENCE_APPROACH', 'FENCE_BREACH') AND a.status = 'ACTIVE'")
    List<AlertJpaEntity> findActiveFenceAlerts(@Param("livestockId") Long livestockId);

    List<AlertJpaEntity> findByLivestockIdAndFenceId(Long livestockId, Long fenceId);

    /**
     * Push merge window (P2-T8b): only three-level fence rows participate, so
     * a temperature / device push never suppresses a fence alert (review M4).
     */
    @Query("SELECT a FROM AlertJpaEntity a WHERE a.livestockId = :livestockId "
            + "AND a.type IN ('FENCE_APPROACH', 'FENCE_BREACH') AND a.phase IS NOT NULL "
            + "AND a.lastPushedAt IS NOT NULL AND a.lastPushedAt >= :since "
            + "ORDER BY a.lastPushedAt DESC")
    List<AlertJpaEntity> findRecentlyPushedByLivestockId(
            @Param("livestockId") Long livestockId, @Param("since") java.time.Instant since);

    // ── Aggregated counters (alert summary endpoint) ──

    interface AlertCountProjection {
        String getStatus();
        String getSeverity();
        String getType();
        long getCnt();
    }

    interface AlertUnreadTypeProjection {
        String getType();
        long getCnt();
    }

    interface LivestockActiveCountProjection {
        Long getLivestockId();
        long getCnt();
    }

    interface LivestockUnreadCountProjection {
        Long getLivestockId();
        long getCnt();
    }

    @Query("SELECT a.livestockId AS livestockId, COUNT(a) AS cnt FROM AlertJpaEntity a "
            + "WHERE a.farmId = :farmId AND a.status = 'ACTIVE' AND a.livestockId IS NOT NULL "
            + "GROUP BY a.livestockId")
    List<LivestockActiveCountProjection> countActiveByLivestock(@Param("farmId") Long farmId);

    @Query("SELECT a.livestockId AS livestockId, COUNT(a) AS cnt FROM AlertJpaEntity a "
            + "WHERE a.farmId = :farmId AND a.status = 'ACTIVE' AND a.livestockId IS NOT NULL AND a.id NOT IN "
            + "(SELECT ars.alertId FROM AlertReadStatusJpaEntity ars WHERE ars.userId = :userId) "
            + "GROUP BY a.livestockId")
    List<LivestockUnreadCountProjection> countActiveUnreadByLivestock(
            @Param("farmId") Long farmId, @Param("userId") Long userId);

    @Query("SELECT a.status AS status, a.severity AS severity, a.type AS type, COUNT(a) AS cnt "
            + "FROM AlertJpaEntity a WHERE a.farmId = :farmId AND a.type IN :types "
            + "GROUP BY a.status, a.severity, a.type")
    List<AlertCountProjection> countByFarmGrouped(@Param("farmId") Long farmId,
                                                  @Param("types") Collection<String> types);

    @Query("SELECT a.type AS type, COUNT(a) AS cnt FROM AlertJpaEntity a "
            + "WHERE a.farmId = :farmId AND a.status = 'ACTIVE' AND a.type IN :types AND a.id NOT IN "
            + "(SELECT ars.alertId FROM AlertReadStatusJpaEntity ars WHERE ars.userId = :userId) "
            + "GROUP BY a.type")
    List<AlertUnreadTypeProjection> countActiveUnreadGroupedByType(@Param("farmId") Long farmId,
                                                                   @Param("userId") Long userId,
                                                                   @Param("types") Collection<String> types);

    interface AlertCurrentCountProjection {
        String getStatus();
        String getType();
        String getPhase();
        long getCnt();
    }

    /**
     * Current-alert caliber (alert-count-unification spec §2.1): ACTIVE +
     * NEEDS_ON_SITE rows minus the ones pointed at by an ACTIVE suppression
     * row (dismiss = silence until the condition clears). Phase is null for
     * legacy-engine fence rows — the caller falls back by type.
     */
    @Query("SELECT a.status AS status, a.type AS type, a.phase AS phase, COUNT(a) AS cnt "
            + "FROM AlertJpaEntity a WHERE a.farmId = :farmId AND a.type IN :types "
            + "AND a.status IN ('ACTIVE', 'NEEDS_ON_SITE') "
            + "AND NOT EXISTS (SELECT s.id FROM AlertSuppressionJpaEntity s "
            + "WHERE s.suppressedAlertId = a.id AND s.clearedAt IS NULL) "
            + "GROUP BY a.status, a.type, a.phase")
    List<AlertCurrentCountProjection> countCurrentGrouped(@Param("farmId") Long farmId,
                                                          @Param("types") Collection<String> types);

    /**
     * NEEDS_ON_SITE alerts the user has NOT read, grouped by type; suppressed
     * rows are excluded. The existing {@link #countActiveUnreadGroupedByType}
     * stays ACTIVE-only for old clients — do not widen it.
     */
    @Query("SELECT a.type AS type, COUNT(a) AS cnt FROM AlertJpaEntity a "
            + "WHERE a.farmId = :farmId AND a.status = 'NEEDS_ON_SITE' AND a.type IN :types "
            + "AND NOT EXISTS (SELECT s.id FROM AlertSuppressionJpaEntity s "
            + "WHERE s.suppressedAlertId = a.id AND s.clearedAt IS NULL) "
            + "AND a.id NOT IN "
            + "(SELECT ars.alertId FROM AlertReadStatusJpaEntity ars WHERE ars.userId = :userId) "
            + "GROUP BY a.type")
    List<AlertUnreadTypeProjection> countNeedsOnSiteUnreadGroupedByType(@Param("farmId") Long farmId,
                                                                        @Param("userId") Long userId,
                                                                        @Param("types") Collection<String> types);

    // ── True pagination (empty collection ≙ no filter; callers always pass all values) ──

    // Ranch-side exclusion shared by both page queries (kept inline — interface
    // fields cannot be private): a NEEDS_ON_SITE row pointed at by an ACTIVE
    // suppression is the farm's "confirmed on-site to-do" (dismiss = silence,
    // spec §2.2) and must not surface in the farm list; the platform
    // device-alert views use their own queries without it.
    @Query("SELECT a FROM AlertJpaEntity a WHERE a.farmId = :farmId "
            + "AND a.status IN :statuses AND a.severity IN :severities AND a.type IN :types "
            + "AND (:livestockId IS NULL OR a.livestockId = :livestockId) "
            + "AND (:fenceId IS NULL OR a.fenceId = :fenceId) "
            + "AND (:deviceId IS NULL OR a.deviceId = :deviceId) "
            + "AND (:unreadOnly = false OR a.id NOT IN "
            + "(SELECT ars.alertId FROM AlertReadStatusJpaEntity ars WHERE ars.userId = :readerId)) "
            + "AND (a.status <> 'NEEDS_ON_SITE' OR NOT EXISTS "
            + "(SELECT s.id FROM AlertSuppressionJpaEntity s "
            + "WHERE s.suppressedAlertId = a.id AND s.clearedAt IS NULL)) "
            + "ORDER BY a.id DESC")
    List<AlertJpaEntity> pageByFilters(@Param("farmId") Long farmId,
                                       @Param("statuses") Collection<String> statuses,
                                       @Param("severities") Collection<String> severities,
                                       @Param("types") Collection<String> types,
                                       @Param("livestockId") Long livestockId,
                                       @Param("fenceId") Long fenceId,
                                       @Param("deviceId") Long deviceId,
                                       @Param("unreadOnly") boolean unreadOnly,
                                       @Param("readerId") Long readerId,
                                       Pageable pageable);

    @Query("SELECT COUNT(a) FROM AlertJpaEntity a WHERE a.farmId = :farmId "
            + "AND a.status IN :statuses AND a.severity IN :severities AND a.type IN :types "
            + "AND (:livestockId IS NULL OR a.livestockId = :livestockId) "
            + "AND (:fenceId IS NULL OR a.fenceId = :fenceId) "
            + "AND (:deviceId IS NULL OR a.deviceId = :deviceId) "
            + "AND (:unreadOnly = false OR a.id NOT IN "
            + "(SELECT ars.alertId FROM AlertReadStatusJpaEntity ars WHERE ars.userId = :readerId)) "
            + "AND (a.status <> 'NEEDS_ON_SITE' OR NOT EXISTS "
            + "(SELECT s.id FROM AlertSuppressionJpaEntity s "
            + "WHERE s.suppressedAlertId = a.id AND s.clearedAt IS NULL))")
    long countByFilters(@Param("farmId") Long farmId,
                        @Param("statuses") Collection<String> statuses,
                        @Param("severities") Collection<String> severities,
                        @Param("types") Collection<String> types,
                        @Param("livestockId") Long livestockId,
                        @Param("fenceId") Long fenceId,
                        @Param("deviceId") Long deviceId,
                        @Param("unreadOnly") boolean unreadOnly,
                        @Param("readerId") Long readerId);

    // ── Platform device-alert listing (issue #126, cross-tenant) ──

    @Query("SELECT a FROM AlertJpaEntity a "
            + "WHERE a.status IN :statuses AND a.type IN :types AND a.farmId IN :farmIds "
            + "AND (:deviceId IS NULL OR a.deviceId = :deviceId) "
            + "ORDER BY a.id DESC")
    List<AlertJpaEntity> platformPageByFilters(@Param("statuses") Collection<String> statuses,
                                               @Param("types") Collection<String> types,
                                               @Param("farmIds") Collection<Long> farmIds,
                                               @Param("deviceId") Long deviceId,
                                               Pageable pageable);

    @Query("SELECT COUNT(a) FROM AlertJpaEntity a "
            + "WHERE a.status IN :statuses AND a.type IN :types AND a.farmId IN :farmIds "
            + "AND (:deviceId IS NULL OR a.deviceId = :deviceId)")
    long platformCountByFilters(@Param("statuses") Collection<String> statuses,
                                @Param("types") Collection<String> types,
                                @Param("farmIds") Collection<Long> farmIds,
                                @Param("deviceId") Long deviceId);

    /** Fence-validation window query: RULE + DATAGEN rows of one fence and participant set. */
    @Query("SELECT a FROM AlertJpaEntity a WHERE a.farmId = :farmId AND a.fenceId = :fenceId "
            + "AND a.livestockId IN :livestockIds AND a.type IN :types "
            + "AND a.createdAt >= :from AND a.createdAt <= :to "
            + "ORDER BY a.createdAt ASC, a.id ASC")
    List<AlertJpaEntity> findFenceValidationAlerts(@Param("farmId") Long farmId,
                                                   @Param("fenceId") Long fenceId,
                                                   @Param("livestockIds") Collection<Long> livestockIds,
                                                   @Param("types") Collection<String> types,
                                                   @Param("from") java.time.Instant from,
                                                   @Param("to") java.time.Instant to);

    /**
     * Alerts attributed to one validation session (T3 stamps
     * {@code alerts.validation_session_id}); newest first for the L2 review list.
     */
    List<AlertJpaEntity> findByValidationSessionIdOrderByCreatedAtDesc(Long validationSessionId);

    @Modifying
    @Query("DELETE FROM AlertJpaEntity a WHERE a.fenceId = :fenceId")
    int deleteByFenceId(@Param("fenceId") Long fenceId);

    @Modifying
    @Query("UPDATE AlertJpaEntity a SET a.fenceId = NULL WHERE a.fenceId = :fenceId")
    int clearFenceReference(@Param("fenceId") Long fenceId);
}
