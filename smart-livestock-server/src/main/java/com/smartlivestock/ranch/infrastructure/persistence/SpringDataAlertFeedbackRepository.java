package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.AlertFeedbackJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

import java.util.List;
import java.util.Optional;

public interface SpringDataAlertFeedbackRepository
        extends JpaRepository<AlertFeedbackJpaEntity, Long> {

    List<AlertFeedbackJpaEntity> findByAlertId(Long alertId);

    Optional<AlertFeedbackJpaEntity> findByAlertIdAndUserId(Long alertId, Long userId);

    @Query("SELECT f.verdict, COUNT(f) FROM AlertFeedbackJpaEntity f, "
            + "com.smartlivestock.ranch.infrastructure.persistence.entity.AlertJpaEntity a "
            + "WHERE f.alertId = a.id AND a.deviceId = :deviceId "
            + "AND f.createdAt >= :since GROUP BY f.verdict")
    List<Object[]> countByDeviceSince(
            @Param("deviceId") Long deviceId, @Param("since") Instant since);
}
