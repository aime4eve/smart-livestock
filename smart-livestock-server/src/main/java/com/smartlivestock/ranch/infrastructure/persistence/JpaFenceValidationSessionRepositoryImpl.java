package com.smartlivestock.ranch.infrastructure.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.domain.repository.FenceValidationSessionRepository;
import com.smartlivestock.ranch.infrastructure.persistence.entity.FenceValidationSessionJpaEntity;
import com.smartlivestock.ranch.infrastructure.persistence.mapper.FenceValidationSessionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaFenceValidationSessionRepositoryImpl implements FenceValidationSessionRepository {

    private static final List<ValidationSessionStatus> ACTIVE_STATUSES =
            List.of(ValidationSessionStatus.RUNNING, ValidationSessionStatus.NATURAL);

    private final SpringDataFenceValidationSessionRepository springDataRepo;
    private final ObjectMapper objectMapper;

    @Override
    public FenceValidationSession save(FenceValidationSession session) {
        if (session.getId() != null) {
            return springDataRepo.findById(session.getId())
                    .map(existing -> {
                        FenceValidationSessionMapper.updateEntity(existing, session, objectMapper);
                        return FenceValidationSessionMapper.toDomain(
                                springDataRepo.save(existing), objectMapper);
                    })
                    .orElseGet(() -> saveNew(session));
        }
        return saveNew(session);
    }

    private FenceValidationSession saveNew(FenceValidationSession session) {
        FenceValidationSessionJpaEntity saved = springDataRepo.save(
                FenceValidationSessionMapper.toJpaEntity(session, objectMapper));
        return FenceValidationSessionMapper.toDomain(saved, objectMapper);
    }

    @Override
    public Optional<FenceValidationSession> findById(Long id) {
        return springDataRepo.findById(id)
                .map(jpa -> FenceValidationSessionMapper.toDomain(jpa, objectMapper));
    }

    @Override
    public Optional<FenceValidationSession> findByIdAndFarmId(Long id, Long farmId) {
        return springDataRepo.findByIdAndFarmId(id, farmId)
                .map(jpa -> FenceValidationSessionMapper.toDomain(jpa, objectMapper));
    }

    @Override
    public List<FenceValidationSession> findPageByFarmId(
            Long farmId, ValidationSessionStatus status, int page, int pageSize) {
        PageRequest pageable = PageRequest.of(
                Math.max(0, page - 1), pageSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        List<FenceValidationSessionJpaEntity> rows = status == null
                ? springDataRepo.findByFarmId(farmId, pageable).getContent()
                : springDataRepo.findByFarmIdAndStatus(farmId, status, pageable).getContent();
        return rows.stream()
                .map(jpa -> FenceValidationSessionMapper.toDomain(jpa, objectMapper))
                .toList();
    }

    @Override
    public long countByFarmId(Long farmId, ValidationSessionStatus status) {
        return status == null
                ? springDataRepo.countByFarmId(farmId)
                : springDataRepo.countByFarmIdAndStatus(farmId, status);
    }

    @Override
    public Optional<FenceValidationSession> findActiveByFarmId(Long farmId) {
        return springDataRepo
                .findFirstByFarmIdAndStatusInOrderByCreatedAtDesc(farmId, ACTIVE_STATUSES)
                .map(jpa -> FenceValidationSessionMapper.toDomain(jpa, objectMapper));
    }

    @Override
    public boolean existsByFarmIdAndStatusIn(
            Long farmId, Collection<ValidationSessionStatus> statuses) {
        return springDataRepo.existsByFarmIdAndStatusIn(farmId, statuses);
    }

    @Override
    public List<FenceValidationSession> findBySiteFenceId(Long siteFenceId) {
        return springDataRepo.findBySiteFenceIdOrderByCreatedAtDesc(siteFenceId).stream()
                .map(jpa -> FenceValidationSessionMapper.toDomain(jpa, objectMapper))
                .toList();
    }

    @Override
    public List<FenceValidationSession> findOrphansCreatedBefore(
            Collection<ValidationSessionStatus> statuses, Instant cutoff) {
        return springDataRepo.findByStatusInAndCreatedAtBefore(statuses, cutoff).stream()
                .map(jpa -> FenceValidationSessionMapper.toDomain(jpa, objectMapper))
                .toList();
    }
}
