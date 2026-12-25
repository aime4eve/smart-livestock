package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.infrastructure.persistence.mapper.AlertMapper;
import com.smartlivestock.ranch.infrastructure.persistence.entity.AlertJpaEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class JpaAlertRepositoryImpl implements AlertRepository {

    private final SpringDataAlertRepository springDataRepo;
    private final SpringDataAlertReadStatusRepository springDataReadStatusRepo;

    @Override
    public Alert save(Alert alert) {
        AlertJpaEntity saved;
        if (alert.getId() != null) {
            saved = springDataRepo.findById(alert.getId())
                    .map(existing -> {
                        AlertMapper.updateEntity(existing, alert);
                        return springDataRepo.save(existing);
                    })
                    .orElseGet(() -> springDataRepo.save(AlertMapper.toJpaEntity(alert)));
        } else {
            saved = springDataRepo.save(AlertMapper.toJpaEntity(alert));
        }
        alert.setId(saved.getId());
        return AlertMapper.toDomain(saved);
    }

    @Override
    public Optional<Alert> findById(Long id) {
        return springDataRepo.findById(id).map(AlertMapper::toDomain);
    }

    @Override
    public long countByStatus(AlertStatus status) {
        return springDataRepo.countByStatus(status.name());
    }

    @Override
    public AlertPage<Alert> findPlatformDeviceAlertPage(Collection<AlertStatus> statuses,
                                                        Collection<String> types,
                                                        Collection<Long> farmIds,
                                                        Long deviceId,
                                                        int page, int size) {
        List<String> statusNames = statuses.stream().map(AlertStatus::name).toList();
        List<String> typeNames = types == null || types.isEmpty()
                ? Arrays.stream(AlertType.values()).map(AlertType::name).toList()
                : List.copyOf(types);
        Pageable pageable = PageRequest.of(Math.max(page - 1, 0), Math.max(size, 1));
        List<Alert> items = springDataRepo
                .platformPageByFilters(statusNames, typeNames, farmIds, deviceId, pageable)
                .stream()
                .map(AlertMapper::toDomain)
                .toList();
        long total = springDataRepo.platformCountByFilters(statusNames, typeNames, farmIds, deviceId);
        return new AlertPage(items, total);
    }

    @Override
    public List<Alert> findByFarmId(Long farmId) {
        return springDataRepo.findByFarmId(farmId).stream()
                .map(AlertMapper::toDomain)
                .toList();
    }

    @Override
    public List<StatusSeverityTypeCount> countByFarmGrouped(Long farmId, Collection<String> types) {
        List<String> typeNames = resolveTypeNames(types);
        return springDataRepo.countByFarmGrouped(farmId, typeNames).stream()
                .map(p -> new StatusSeverityTypeCount(p.getStatus(), p.getSeverity(), p.getType(), p.getCnt()))
                .toList();
    }

    @Override
    public List<StatusTypePhaseCount> countCurrentGrouped(Long farmId, Collection<String> types) {
        List<String> typeNames = resolveTypeNames(types);
        return springDataRepo.countCurrentGrouped(farmId, typeNames).stream()
                .map(p -> new StatusTypePhaseCount(p.getStatus(), p.getType(), p.getPhase(), p.getCnt()))
                .toList();
    }

    @Override
    public List<TypeCount> countActiveUnreadGroupedByType(Long farmId, Long userId, Collection<String> types) {
        List<String> typeNames = resolveTypeNames(types);
        return springDataRepo.countActiveUnreadGroupedByType(farmId, userId, typeNames).stream()
                .map(p -> new TypeCount(p.getType(), p.getCnt()))
                .toList();
    }

    @Override
    public List<TypeCount> countNeedsOnSiteUnreadGroupedByType(Long farmId, Long userId, Collection<String> types) {
        List<String> typeNames = resolveTypeNames(types);
        return springDataRepo.countNeedsOnSiteUnreadGroupedByType(farmId, userId, typeNames).stream()
                .map(p -> new TypeCount(p.getType(), p.getCnt()))
                .toList();
    }

    private List<String> resolveTypeNames(Collection<String> types) {
        return types == null || types.isEmpty()
                ? Arrays.stream(AlertType.values()).map(AlertType::name).toList()
                : List.copyOf(types);
    }

    @Override
    public AlertPage<Alert> findPageByFilters(Long farmId, Collection<AlertStatus> statuses,
                                              Severity severity, Collection<String> types,
                                              Long livestockId, Long fenceId, Long deviceId,
                                              boolean unreadOnly, Long readerId,
                                              int page, int size) {
        // Always pass full value lists instead of null so the JPQL needs no
        // nullable-parameter handling (Postgres type-inference safe); only the
        // scalar fenceId uses the IS NULL pattern.
        List<String> statusNames = statuses.stream().map(AlertStatus::name).toList();
        List<String> severityNames = severity == null
                ? Arrays.stream(Severity.values()).map(Severity::name).toList()
                : List.of(severity.name());
        List<String> typeNames = types == null || types.isEmpty()
                ? Arrays.stream(AlertType.values()).map(AlertType::name).toList()
                : List.copyOf(types);
        Pageable pageable = PageRequest.of(Math.max(page - 1, 0), Math.max(size, 1));
        List<Alert> items = springDataRepo
                .pageByFilters(farmId, statusNames, severityNames, typeNames, livestockId, fenceId, deviceId,
                        unreadOnly, readerId, pageable)
                .stream()
                .map(AlertMapper::toDomain)
                .toList();
        long total = springDataRepo.countByFilters(farmId, statusNames, severityNames, typeNames, livestockId,
                fenceId, deviceId, unreadOnly, readerId);
        return new AlertPage(items, total);
    }

    @Override
    public List<Alert> findByFenceIdAndStatus(Long fenceId, AlertStatus status) {
        return springDataRepo.findByFenceIdAndStatus(fenceId, status.name()).stream()
                .map(AlertMapper::toDomain)
                .toList();
    }

    @Override
    public List<Alert> findFenceAlertsCreatedSince(Long livestockId, Instant since) {
        return springDataRepo.findFenceAlertsCreatedSince(livestockId, since).stream()
                .map(AlertMapper::toDomain)
                .toList();
    }

    @Override
    public Set<Long> findAssociatedFenceIds(Long livestockId, Instant since) {
        return new HashSet<>(springDataRepo.findAssociatedFenceIds(livestockId, since));
    }

    @Override
    public List<Alert> findActiveFenceAlerts(Long livestockId) {
        return springDataRepo.findActiveFenceAlerts(livestockId).stream()
                .map(AlertMapper::toDomain)
                .toList();
    }

    @Override
    public List<Alert> findByLivestockIdAndFenceId(Long livestockId, Long fenceId) {
        return springDataRepo.findByLivestockIdAndFenceId(livestockId, fenceId).stream()
                .map(AlertMapper::toDomain)
                .toList();
    }

    @Override
    public List<Alert> findRecentlyPushedByLivestockId(Long livestockId, Instant since) {
        return springDataRepo.findRecentlyPushedByLivestockId(livestockId, since).stream()
                .map(AlertMapper::toDomain)
                .toList();
    }

    @Override
    public List<Alert> findByLivestockIdAndTypeAndStatus(Long livestockId, AlertType type, AlertStatus status) {
        return springDataRepo.findByLivestockIdAndTypeAndStatus(livestockId, type.name(), status.name()).stream()
                .map(AlertMapper::toDomain)
                .toList();
    }

    @Override
    public List<Alert> findByDeviceIdAndTypeAndStatus(Long deviceId, AlertType type, AlertStatus status) {
        return springDataRepo.findByDeviceIdAndTypeAndStatus(deviceId, type.name(), status.name()).stream()
                .map(AlertMapper::toDomain)
                .toList();
    }

    @Override
    public List<Alert> findByDeviceIdAndTypeAndStatusIn(Long deviceId, AlertType type,
                                                        Collection<AlertStatus> statuses) {
        List<String> statusNames = statuses.stream().map(AlertStatus::name).toList();
        return springDataRepo.findByDeviceIdAndTypeAndStatusIn(deviceId, type.name(), statusNames).stream()
                .map(AlertMapper::toDomain)
                .toList();
    }

    @Override
    public Optional<Alert> findLatestByDeviceIdAndType(Long deviceId, AlertType type) {
        return springDataRepo.findTopByDeviceIdAndTypeOrderByCreatedAtDescIdDesc(deviceId, type.name())
                .map(AlertMapper::toDomain);
    }

    @Override
    public List<Alert> findByLivestockIdAndStatusAndSource(Long livestockId, AlertStatus status, String source) {
        return springDataRepo.findByLivestockIdAndStatusAndSource(livestockId, status.name(), source).stream()
                .map(AlertMapper::toDomain)
                .toList();
    }

    @Override
    public List<Alert> findByFarmIdAndTypeAndStatus(Long farmId, AlertType type, AlertStatus status) {
        return springDataRepo.findByFarmIdAndTypeAndStatus(farmId, type.name(), status.name()).stream()
                .map(AlertMapper::toDomain)
                .toList();
    }

    @Override
    public List<Alert> findByLivestockIdAndTypeAndCreatedAtBetween(Long livestockId, AlertType type,
                                                                   Instant from, Instant to) {
        return springDataRepo.findByLivestockIdAndTypeAndCreatedAtBetween(livestockId, type.name(), from, to)
                .stream()
                .map(AlertMapper::toDomain)
                .toList();
    }

    @Override
    public List<Alert> findFenceValidationAlerts(Long farmId, Long fenceId, Collection<Long> livestockIds,
                                                 Collection<AlertType> types, Instant from, Instant to) {
        if (farmId == null || fenceId == null || livestockIds == null || livestockIds.isEmpty()
                || types == null || types.isEmpty() || from == null || to == null) {
            return List.of();
        }
        List<String> typeNames = types.stream().map(AlertType::name).toList();
        return springDataRepo
                .findFenceValidationAlerts(farmId, fenceId, livestockIds, typeNames, from, to)
                .stream()
                .map(AlertMapper::toDomain)
                .toList();
    }

    @Override
    public List<Alert> findByValidationSessionId(Long validationSessionId) {
        if (validationSessionId == null) {
            return List.of();
        }
        return springDataRepo.findByValidationSessionIdOrderByCreatedAtDesc(validationSessionId)
                .stream()
                .map(AlertMapper::toDomain)
                .toList();
    }

    @Override
    public int deleteByFenceId(Long fenceId) {
        return springDataRepo.deleteByFenceId(fenceId);
    }

    @Override
    public int deleteReadStatusByFenceId(Long fenceId) {
        return springDataReadStatusRepo.deleteByFenceId(fenceId);
    }

    @Override
    public int clearFenceReference(Long fenceId) {
        return springDataRepo.clearFenceReference(fenceId);
    }
}
