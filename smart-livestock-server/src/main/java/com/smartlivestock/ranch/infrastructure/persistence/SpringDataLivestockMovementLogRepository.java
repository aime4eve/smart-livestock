package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.infrastructure.persistence.entity.LivestockMovementLogJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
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
}
