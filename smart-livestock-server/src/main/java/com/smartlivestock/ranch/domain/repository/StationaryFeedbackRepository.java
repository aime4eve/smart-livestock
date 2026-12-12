package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.StationaryFeedback;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface StationaryFeedbackRepository {

    StationaryFeedback save(StationaryFeedback feedback);

    List<StationaryFeedback> findByDeviceIdAndWindow(Long deviceId, Instant windowStart, Instant windowEnd);

    Optional<StationaryFeedback> findByDeviceIdAndWindowStartAndWindowEndAndUserId(
            Long deviceId, Instant windowStart, Instant windowEnd, Long userId);
}
