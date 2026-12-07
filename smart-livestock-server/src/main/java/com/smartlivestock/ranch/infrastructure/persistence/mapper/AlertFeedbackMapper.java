package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.AlertFeedback;
import com.smartlivestock.ranch.infrastructure.persistence.entity.AlertFeedbackJpaEntity;

public final class AlertFeedbackMapper {

    private AlertFeedbackMapper() {
    }

    public static AlertFeedbackJpaEntity toJpaEntity(AlertFeedback feedback) {
        AlertFeedbackJpaEntity jpa = new AlertFeedbackJpaEntity();
        jpa.setId(feedback.getId());
        jpa.setAlertId(feedback.getAlertId());
        jpa.setUserId(feedback.getUserId());
        jpa.setVerdict(feedback.getVerdict());
        jpa.setNote(feedback.getNote());
        jpa.setCreatedAt(feedback.getCreatedAt());
        return jpa;
    }

    public static AlertFeedback toDomain(AlertFeedbackJpaEntity jpa) {
        AlertFeedback feedback = new AlertFeedback();
        feedback.setId(jpa.getId());
        feedback.setAlertId(jpa.getAlertId());
        feedback.setUserId(jpa.getUserId());
        feedback.setVerdict(jpa.getVerdict());
        feedback.setNote(jpa.getNote());
        feedback.setCreatedAt(jpa.getCreatedAt());
        return feedback;
    }
}
