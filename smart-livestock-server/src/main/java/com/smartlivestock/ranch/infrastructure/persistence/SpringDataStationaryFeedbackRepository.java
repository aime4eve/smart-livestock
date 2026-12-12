package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.StationaryFeedbackJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SpringDataStationaryFeedbackRepository
        extends JpaRepository<StationaryFeedbackJpaEntity, Long> {

    List<StationaryFeedbackJpaEntity> findByDeviceIdAndWindowStartAndWindowEnd(
            Long deviceId, Instant windowStart, Instant windowEnd);

    Optional<StationaryFeedbackJpaEntity> findByDeviceIdAndWindowStartAndWindowEndAndUserId(
            Long deviceId, Instant windowStart, Instant windowEnd, Long userId);
}
