package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.infrastructure.persistence.entity.AlertJpaEntity;

public final class AlertMapper {

    private AlertMapper() {}

    public static AlertJpaEntity toJpaEntity(Alert alert) {
        AlertJpaEntity jpa = new AlertJpaEntity();
        jpa.setId(alert.getId());
        jpa.setFarmId(alert.getFarmId());
        jpa.setLivestockId(alert.getLivestockId());
        jpa.setFenceId(alert.getFenceId());
        jpa.setDeviceId(alert.getDeviceId());
        jpa.setValidationSessionId(alert.getValidationSessionId());
        jpa.setType(alert.getType().name());
        jpa.setStatus(alert.getStatus().name());
        jpa.setSeverity(alert.getSeverity().name());
        jpa.setMessage(alert.getMessage());
        jpa.setMessageKey(alert.getMessageKey());
        jpa.setMessageArgs(alert.getMessageArgs());
        jpa.setResolvedType(alert.getResolvedType());
        jpa.setResolvedAt(alert.getResolvedAt());
        // Legacy compatibility
        jpa.setAcknowledgedBy(alert.getAcknowledgedBy());
        jpa.setAcknowledgedAt(alert.getAcknowledgedAt());
        jpa.setHandledBy(alert.getHandledBy());
        jpa.setHandledAt(alert.getHandledAt());
        jpa.setSource(alert.getSource());
        jpa.setPhase(alert.getPhase());
        jpa.setConfidence(alert.getConfidence());
        jpa.setQualitySource(alert.getQualitySource());
        jpa.setLastPushedAt(alert.getLastPushedAt());
        return jpa;
    }

    public static void updateEntity(AlertJpaEntity jpa, Alert alert) {
        jpa.setFarmId(alert.getFarmId());
        jpa.setLivestockId(alert.getLivestockId());
        jpa.setFenceId(alert.getFenceId());
        jpa.setDeviceId(alert.getDeviceId());
        jpa.setValidationSessionId(alert.getValidationSessionId());
        jpa.setType(alert.getType().name());
        jpa.setStatus(alert.getStatus().name());
        jpa.setSeverity(alert.getSeverity().name());
        jpa.setMessage(alert.getMessage());
        jpa.setMessageKey(alert.getMessageKey());
        jpa.setMessageArgs(alert.getMessageArgs());
        jpa.setResolvedType(alert.getResolvedType());
        jpa.setResolvedAt(alert.getResolvedAt());
        // Legacy compatibility
        jpa.setAcknowledgedBy(alert.getAcknowledgedBy());
        jpa.setAcknowledgedAt(alert.getAcknowledgedAt());
        jpa.setHandledBy(alert.getHandledBy());
        jpa.setHandledAt(alert.getHandledAt());
        jpa.setSource(alert.getSource());
        jpa.setPhase(alert.getPhase());
        jpa.setConfidence(alert.getConfidence());
        jpa.setQualitySource(alert.getQualitySource());
        jpa.setLastPushedAt(alert.getLastPushedAt());
    }

    public static Alert toDomain(AlertJpaEntity jpa) {
        Alert alert = new Alert();
        alert.setId(jpa.getId());
        alert.setFarmId(jpa.getFarmId());
        alert.setLivestockId(jpa.getLivestockId());
        alert.setFenceId(jpa.getFenceId());
        alert.setDeviceId(jpa.getDeviceId());
        alert.setValidationSessionId(jpa.getValidationSessionId());
        alert.setType(AlertType.valueOf(jpa.getType()));
        alert.setStatus(AlertStatus.valueOf(jpa.getStatus()));
        alert.setSeverity(Severity.valueOf(jpa.getSeverity()));
        alert.setMessage(jpa.getMessage());
        alert.setMessageKey(jpa.getMessageKey());
        alert.setMessageArgs(jpa.getMessageArgs());
        alert.reconstituteResolved(jpa.getResolvedType(), jpa.getResolvedAt());
        alert.reconstituteAcknowledgement(jpa.getAcknowledgedBy(), jpa.getAcknowledgedAt());
        alert.reconstituteHandled(jpa.getHandledBy(), jpa.getHandledAt());
        alert.setSource(jpa.getSource());
        alert.setPhase(jpa.getPhase());
        alert.setConfidence(jpa.getConfidence());
        alert.setQualitySource(jpa.getQualitySource());
        alert.setLastPushedAt(jpa.getLastPushedAt());
        alert.setCreatedAt(jpa.getCreatedAt());
        return alert;
    }
}
