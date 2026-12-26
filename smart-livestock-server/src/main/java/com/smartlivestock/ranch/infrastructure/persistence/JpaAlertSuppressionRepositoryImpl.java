package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.AlertSuppression;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.repository.AlertSuppressionRepository;
import com.smartlivestock.ranch.infrastructure.persistence.mapper.AlertSuppressionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class JpaAlertSuppressionRepositoryImpl implements AlertSuppressionRepository {

    private final SpringDataAlertSuppressionRepository springDataRepo;

    @Override
    public void upsert(AlertSuppression suppression) {
        // Native upsert keyed by (farm_id, scope_key); the generated id is
        // not returned — callers re-read via findActive in the same transaction.
        springDataRepo.upsertActive(
                suppression.getFarmId(),
                suppression.getAlertType().name(),
                suppression.getLivestockId(),
                suppression.getFenceId(),
                suppression.getDeviceId(),
                suppression.getScene(),
                suppression.getScopeKey(),
                suppression.getSuppressedPhaseRank(),
                suppression.getSuppressedSeverity().name(),
                suppression.getSuppressedAlertId(),
                suppression.getSuppressedBy(),
                suppression.getSuppressedAt());
    }

    @Override
    public Optional<AlertSuppression> findActive(Long farmId, String scopeKey) {
        return springDataRepo.findByFarmIdAndScopeKeyAndClearedAtIsNull(farmId, scopeKey)
                .map(AlertSuppressionMapper::toDomain);
    }

    @Override
    public List<AlertSuppression> findActiveByLivestockAndFence(Long livestockId, Long fenceId) {
        return springDataRepo.findByLivestockIdAndFenceIdAndClearedAtIsNull(livestockId, fenceId)
                .stream()
                .map(AlertSuppressionMapper::toDomain)
                .toList();
    }

    @Override
    public Set<Long> findActiveSuppressedAlertIds(Long farmId) {
        return springDataRepo.findActiveSuppressedAlertIds(farmId);
    }

    @Override
    public int clearByLivestockAndFence(Long livestockId, Long fenceId, String reason, Instant at) {
        return springDataRepo.clearByLivestockAndFence(livestockId, fenceId, reason, at);
    }

    @Override
    public int clearByFence(Long fenceId, String reason, Instant at) {
        return springDataRepo.clearByFence(fenceId, reason, at);
    }

    @Override
    public int clearByLivestock(Long livestockId, String reason, Instant at) {
        return springDataRepo.clearByLivestock(livestockId, reason, at);
    }

    @Override
    public int clearByDeviceAndType(Long deviceId, AlertType type, String reason, Instant at) {
        return springDataRepo.clearByDeviceAndType(deviceId, type.name(), reason, at);
    }
}
