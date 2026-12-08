package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.AlertFeedbackJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SpringDataAlertFeedbackRepository
        extends JpaRepository<AlertFeedbackJpaEntity, Long> {

    List<AlertFeedbackJpaEntity> findByAlertId(Long alertId);
}
