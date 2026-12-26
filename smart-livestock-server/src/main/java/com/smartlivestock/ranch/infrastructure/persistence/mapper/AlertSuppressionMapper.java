package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.AlertSuppression;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.infrastructure.persistence.entity.AlertSuppressionJpaEntity;

/**
 * Handwritten mapper for alert_suppressions. Only the JPA → domain
 * direction exists today: writes go through the native upsert
 * (no save() path needs toJpaEntity, so none is provided).
 */
public final class AlertSuppressionMapper {

    private AlertSuppressionMapper() {}

    public static AlertSuppression toDomain(AlertSuppressionJpaEntity jpa) {
        AlertSuppression suppression = new AlertSuppression();
        suppression.setId(jpa.getId());
        suppression.setFarmId(jpa.getFarmId());
        suppression.setAlertType(AlertType.valueOf(jpa.getAlertType()));
        suppression.setLivestockId(jpa.getLivestockId());
        suppression.setFenceId(jpa.getFenceId());
        suppression.setDeviceId(jpa.getDeviceId());
        suppression.setScene(jpa.getScene());
        suppression.setScopeKey(jpa.getScopeKey());
        suppression.setSuppressedPhaseRank(jpa.getSuppressedPhaseRank());
        suppression.setSuppressedSeverity(Severity.valueOf(jpa.getSuppressedSeverity()));
        suppression.setSuppressedAlertId(jpa.getSuppressedAlertId());
        suppression.setSuppressedBy(jpa.getSuppressedBy());
        suppression.setSuppressedAt(jpa.getSuppressedAt());
        suppression.setClearedAt(jpa.getClearedAt());
        suppression.setClearedReason(jpa.getClearedReason());
        return suppression;
    }
}
