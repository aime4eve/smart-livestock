package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.infrastructure.persistence.entity.LivestockMovementLogJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SpringDataLivestockMovementLogRepository
        extends JpaRepository<LivestockMovementLogJpaEntity, Long> {

    Optional<LivestockMovementLogJpaEntity> findFirstByLivestockIdAndMovementStateInOrderByRecordedAtDesc(
            Long livestockId, java.util.Collection<MovementState> states);

    // Half-open [from, +inf) bound keeps monthly partition pruning intact.
    @Query("SELECT COALESCE(SUM(m.distanceM), 0) FROM LivestockMovementLogJpaEntity m "
            + "WHERE m.livestockId = :livestockId AND m.recordedAt >= :from")
    BigDecimal sumDistanceMetersSince(@Param("livestockId") Long livestockId,
                                      @Param("from") Instant from);

    String TRUSTED_PAIR = "FROM LivestockMovementLogJpaEntity m "
            + "WHERE m.movementState = com.smartlivestock.ranch.domain.model.MovementState.NORMAL "
            + "AND m.speedMps IS NOT NULL AND m.source NOT IN ('DATAGEN','MANUAL_IMPORT') ";

    /** Trusted-pair samples of one animal since {@code from}, ascending: [recordedAt, speedMps]. */
    @Query("SELECT m.recordedAt, m.speedMps " + TRUSTED_PAIR
            + "AND m.livestockId = :livestockId AND m.recordedAt >= :from ORDER BY m.recordedAt ASC")
    List<Object[]> findTrustedSpeeds(@Param("livestockId") Long livestockId, @Param("from") Instant from);

    /** Livestock with a trusted pair since {@code since} and the time of their latest one. */
    @Query("SELECT m.livestockId, MAX(m.recordedAt) " + TRUSTED_PAIR
            + "AND m.recordedAt >= :since GROUP BY m.livestockId")
    List<Object[]> findLatestTrustedPairPerLivestock(@Param("since") Instant since);

    /** Same, restricted to one farm. */
    @Query("SELECT m.livestockId, MAX(m.recordedAt) " + TRUSTED_PAIR
            + "AND m.farmId = :farmId AND m.recordedAt >= :since GROUP BY m.livestockId")
    List<Object[]> findLatestTrustedPairPerLivestockInFarm(@Param("farmId") Long farmId,
                                                            @Param("since") Instant since);
}
