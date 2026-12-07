package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.StationaryFeedbackJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface SpringDataStationaryFeedbackRepository
        extends JpaRepository<StationaryFeedbackJpaEntity, Long> {

    List<StationaryFeedbackJpaEntity> findByDeviceIdAndWindowStartAndWindowEnd(
            Long deviceId, Instant windowStart, Instant windowEnd);
}
