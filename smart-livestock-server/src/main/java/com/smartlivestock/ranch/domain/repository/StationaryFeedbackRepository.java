package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.StationaryFeedback;

import java.time.Instant;
import java.util.List;

public interface StationaryFeedbackRepository {

    StationaryFeedback save(StationaryFeedback feedback);

    List<StationaryFeedback> findByDeviceIdAndWindow(Long deviceId, Instant windowStart, Instant windowEnd);
}
