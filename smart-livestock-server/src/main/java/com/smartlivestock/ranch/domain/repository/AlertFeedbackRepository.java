package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.AlertFeedback;

import java.util.List;

public interface AlertFeedbackRepository {

    AlertFeedback save(AlertFeedback feedback);

    List<AlertFeedback> findByAlertId(Long alertId);
}
