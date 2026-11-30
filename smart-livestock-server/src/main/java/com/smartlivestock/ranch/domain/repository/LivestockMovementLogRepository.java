package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.LivestockMovementLog;

import java.math.BigDecimal;
import java.time.Instant;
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
}
