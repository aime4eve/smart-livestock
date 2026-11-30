package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.LivestockMovementLog;
import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository;
import com.smartlivestock.ranch.infrastructure.persistence.entity.LivestockMovementLogJpaEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaLivestockMovementLogRepositoryImpl implements LivestockMovementLogRepository {

    private final SpringDataLivestockMovementLogRepository springDataRepo;

    /** RECOVERING is a trusted fix too (first normal fix after a transport). */
    private static final List<MovementState> TRUSTED_STATES =
            List.of(MovementState.NORMAL, MovementState.RECOVERING);

    @Override
    public LivestockMovementLog save(LivestockMovementLog log) {
        return toDomain(springDataRepo.save(toJpa(log)));
    }

    @Override
    public Optional<LivestockMovementLog> findLatestTrustedByLivestockId(Long livestockId) {
        return springDataRepo
                .findFirstByLivestockIdAndMovementStateInOrderByRecordedAtDesc(
                        livestockId, TRUSTED_STATES)
                .map(JpaLivestockMovementLogRepositoryImpl::toDomain);
    }

    @Override
    public BigDecimal sumDistanceMetersSince(Long livestockId, Instant from) {
        BigDecimal sum = springDataRepo.sumDistanceMetersSince(livestockId, from);
        return sum != null ? sum : BigDecimal.ZERO;
    }

    // Append-only table: rows are only ever inserted, never updated.

    private static LivestockMovementLogJpaEntity toJpa(LivestockMovementLog log) {
        LivestockMovementLogJpaEntity jpa = new LivestockMovementLogJpaEntity();
        jpa.setLivestockId(log.getLivestockId());
        jpa.setDeviceId(log.getDeviceId());
        jpa.setFarmId(log.getFarmId());
        jpa.setPrevRecordedAt(log.getPrevRecordedAt());
        jpa.setRecordedAt(log.getRecordedAt());
        jpa.setDistanceM(log.getDistanceM());
        jpa.setSpeedMps(log.getSpeedMps());
        jpa.setMovementState(log.getMovementState());
        jpa.setSource(log.getSource());
        return jpa;
    }

    private static LivestockMovementLog toDomain(LivestockMovementLogJpaEntity jpa) {
        LivestockMovementLog log = new LivestockMovementLog(
                jpa.getLivestockId(), jpa.getDeviceId(), jpa.getFarmId(),
                jpa.getPrevRecordedAt(), jpa.getRecordedAt(),
                jpa.getDistanceM(), jpa.getSpeedMps(),
                jpa.getMovementState(), jpa.getSource());
        log.setId(jpa.getId());
        log.setCreatedAt(jpa.getCreatedAt());
        return log;
    }
}
