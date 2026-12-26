package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface AlertRepository {
    Alert save(Alert alert);
    Optional<Alert> findById(Long id);
    List<Alert> findByFarmId(Long farmId);

    /** Alerts of one fence in the given status (invalidation sweeps, §4.9). */
    List<Alert> findByFenceIdAndStatus(Long fenceId, AlertStatus status);
    List<Alert> findByLivestockIdAndTypeAndStatus(Long livestockId, AlertType type, AlertStatus status);
    List<Alert> findByDeviceIdAndTypeAndStatus(Long deviceId, AlertType type, AlertStatus status);

    /**
     * Alerts of one device and type in any of the given statuses — the
     * offline scheduler's "open rows" set (ACTIVE + NEEDS_ON_SITE, #126).
     */
    List<Alert> findByDeviceIdAndTypeAndStatusIn(Long deviceId, AlertType type,
                                                 Collection<AlertStatus> statuses);

    /**
     * Most recent alert of one device and type regardless of status — the
     * offline scheduler's episode boundary (#126): a new DEVICE_OFFLINE
     * ticket may open only when the device reported after that row was
     * created, or when no row exists at all. Empty when the device has no
     * such alert yet.
     */
    Optional<Alert> findLatestByDeviceIdAndType(Long deviceId, AlertType type);
    List<Alert> findByLivestockIdAndStatusAndSource(Long livestockId, AlertStatus status, String source);

    /**
     * FENCE_APPROACH / FENCE_BREACH alerts of one animal created since the
     * instant, any status — the 7-day association window of the three-level
     * engine (issue #78 §4.8 / R2).
     */
    List<Alert> findFenceAlertsCreatedSince(Long livestockId, Instant since);

    /**
     * Association set (§4.8/R2): fence ids with a FENCE_* alert created since
     * the instant OR still ACTIVE (an old open episode must keep advancing).
     */
    Set<Long> findAssociatedFenceIds(Long livestockId, Instant since);

    /** ACTIVE FENCE_APPROACH / FENCE_BREACH rows of one animal. */
    List<Alert> findActiveFenceAlerts(Long livestockId);

    /** Full alert history of one animal on one fence (DISMISS re-creation, M1). */
    List<Alert> findByLivestockIdAndFenceId(Long livestockId, Long fenceId);

    /**
     * Alerts of one animal pushed since {@code since} — the push merge window
     * (P2-T8b) uses the persisted {@code last_pushed_at}, so it survives a
     * restart and a RocketMQ redelivery.
     */
    List<Alert> findRecentlyPushedByLivestockId(Long livestockId, Instant since);
    List<Alert> findByFarmIdAndTypeAndStatus(Long farmId, AlertType type, AlertStatus status);

    /**
     * Alerts of one animal and type created in the inclusive window
     * {@code [from, to]} — the BREEDING_DERIVED linking window of NIX-286
     * (estrus alerts raised 48h before a breeding record).
     */
    List<Alert> findByLivestockIdAndTypeAndCreatedAtBetween(Long livestockId, AlertType type,
                                                            Instant from, Instant to);

    /** One aggregated row per (status, severity, type) combination of the farm. */
    List<StatusSeverityTypeCount> countByFarmGrouped(Long farmId, Collection<String> types);

    /**
     * Current-alert rows (ACTIVE + NEEDS_ON_SITE, ranch-suppressed rows
     * excluded) grouped by (status, type, phase). {@code phase} is null for
     * legacy-engine fence rows — callers fall back by type.
     */
    List<StatusTypePhaseCount> countCurrentGrouped(Long farmId, Collection<String> types);

    /** Active alerts the user has NOT read, grouped by type (legacy clients). */
    List<TypeCount> countActiveUnreadGroupedByType(Long farmId, Long userId, Collection<String> types);

    /**
     * NEEDS_ON_SITE alerts the user has NOT read, grouped by type; suppressed
     * rows excluded. The ACTIVE-only unread query stays untouched for old
     * clients.
     */
    List<TypeCount> countNeedsOnSiteUnreadGroupedByType(Long farmId, Long userId, Collection<String> types);

    /**
     * Paged alert listing, id descending. Empty filter collections mean "all";
     * {@code fenceId} null means no fence filter; {@code unreadOnly} keeps only
     * alerts the reader ({@code readerId}) has no read-status row for.
     *
     * @param page 1-based page index
     */
    AlertPage<Alert> findPageByFilters(Long farmId, Collection<AlertStatus> statuses,
                                       Severity severity, Collection<String> types,
                                       Long livestockId, Long fenceId, Long deviceId,
                                       boolean unreadOnly, Long readerId,
                                       int page, int size);

    /** Platform-wide alert count with the given status (admin dashboard, NIX-202). */
    long countByStatus(AlertStatus status);

    /**
     * Platform-admin device-alert listing across tenants (issue #126),
     * id descending. All collections are always fully bound (Postgres
     * type-inference safe, same pattern as {@link #findPageByFilters}): the
     * caller resolves the status set, the device-level type set and the farm
     * scope (tenant filter → farm ids; unfiltered → every farm id) up front —
     * an empty farm scope is answered by the caller without hitting the DB.
     *
     * @param deviceId null = any device
     * @param page     1-based page index
     */
    AlertPage<Alert> findPlatformDeviceAlertPage(Collection<AlertStatus> statuses,
                                                 Collection<String> types,
                                                 Collection<Long> farmIds,
                                                 Long deviceId,
                                                 int page, int size);

    record StatusSeverityTypeCount(String status, String severity, String type, long count) {}
    record StatusTypePhaseCount(String status, String type, String phase, long count) {}
    record TypeCount(String type, long count) {}
    record AlertPage<T>(List<T> items, long total) {}

    /**
     * Deletes every alert referencing the given fence.
     * Used when a fence is deleted together with its alert history.
     *
     * @return number of alerts removed
     */
    int deleteByFenceId(Long fenceId);

    /**
     * Deletes per-user read-status rows of the alerts referencing the given
     * fence. Must run before {@link #deleteByFenceId} — alert_read_status
     * holds a non-cascading FK on alerts.id.
     *
     * @return number of read-status rows removed
     */
    int deleteReadStatusByFenceId(Long fenceId);

    /**
     * Alerts of one fence and livestock set created in the inclusive window
     * {@code [from, to]}, regardless of {@code source}. Fence-validation reports
     * need the RULE rows for the metrics and the DATAGEN rows for the exclusion
     * counter (spec §6.6 / §7.1).
     */
    List<Alert> findFenceValidationAlerts(Long farmId, Long fenceId, Collection<Long> livestockIds,
                                          Collection<AlertType> types, Instant from, Instant to);

    /**
     * Alerts attributed to one validation session, newest first. Backs the L2
     * review list so the client no longer has to re-filter farm alerts.
     */
    List<Alert> findByValidationSessionId(Long validationSessionId);

    /**
     * Keeps alert rows but detaches them from the given fence
     * (alerts.fence_id = NULL) so the fence can be removed.
     *
     * @return number of alerts detached
     */
    int clearFenceReference(Long fenceId);
}
