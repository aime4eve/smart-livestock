package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.AlertFeedback;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AlertFeedbackRepository {

    AlertFeedback save(AlertFeedback feedback);

    List<AlertFeedback> findByAlertId(Long alertId);

    Optional<AlertFeedback> findByAlertIdAndUserId(Long alertId, Long userId);

    Map<String, Long> countByDeviceSince(Long deviceId, java.time.Instant since);
}
