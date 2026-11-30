package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.LivestockMovementLog;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Per-fix movement records of installed animals (issue #23). Written by the
 * fence-alert consumer, read by the livestock movement summary.
 */
public interface LivestockMovementLogRepository {

    LivestockMovementLog save(LivestockMovementLog log);

    /**
     * Most recent TRUSTED fix of the animal (drives "current speed"). A
     * suspect or transport row is skipped: its speed is the implied speed of a
     * jump or a vehicle, not of the animal.
     */
    Optional<LivestockMovementLog> findLatestTrustedByLivestockId(Long livestockId);

    /** Sum of credible segment distances since {@code from}; 0 when no row. */
    BigDecimal sumDistanceMetersSince(Long livestockId, Instant from);

    /** One trusted (NORMAL) fix pair: when it was recorded and its implied speed. */
    record TrustedPair(Instant recordedAt, double speedMps) {}

    /**
     * Trusted pairs of one animal since {@code from}, ascending. Synthetic
     * (DATAGEN) and imported (MANUAL_IMPORT) fixes are excluded: they are
     * never learned into a movement profile (AGENTS.md §2).
     */
    List<TrustedPair> findTrustedPairs(Long livestockId, Instant from);

    /** Livestock with a trusted pair since {@code since} → time of their latest one. */
    Map<Long, Instant> findLatestTrustedPairPerLivestock(Long farmId, Instant since);
}
