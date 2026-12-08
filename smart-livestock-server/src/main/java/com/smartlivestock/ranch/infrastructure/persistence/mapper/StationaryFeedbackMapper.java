package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.StationaryFeedback;
import com.smartlivestock.ranch.infrastructure.persistence.entity.StationaryFeedbackJpaEntity;

public final class StationaryFeedbackMapper {

    private StationaryFeedbackMapper() {
    }

    public static StationaryFeedbackJpaEntity toJpaEntity(StationaryFeedback feedback) {
        StationaryFeedbackJpaEntity jpa = new StationaryFeedbackJpaEntity();
        jpa.setId(feedback.getId());
        jpa.setDeviceId(feedback.getDeviceId());
        jpa.setLivestockId(feedback.getLivestockId());
        jpa.setWindowStart(feedback.getWindowStart());
        jpa.setWindowEnd(feedback.getWindowEnd());
        jpa.setUserId(feedback.getUserId());
        jpa.setVerdict(feedback.getVerdict());
        jpa.setNote(feedback.getNote());
        jpa.setCreatedAt(feedback.getCreatedAt());
        return jpa;
    }

    public static StationaryFeedback toDomain(StationaryFeedbackJpaEntity jpa) {
        StationaryFeedback feedback = new StationaryFeedback();
        feedback.setId(jpa.getId());
        feedback.setDeviceId(jpa.getDeviceId());
        feedback.setLivestockId(jpa.getLivestockId());
        feedback.setWindowStart(jpa.getWindowStart());
        feedback.setWindowEnd(jpa.getWindowEnd());
        feedback.setUserId(jpa.getUserId());
        feedback.setVerdict(jpa.getVerdict());
        feedback.setNote(jpa.getNote());
        feedback.setCreatedAt(jpa.getCreatedAt());
        return feedback;
    }
}
