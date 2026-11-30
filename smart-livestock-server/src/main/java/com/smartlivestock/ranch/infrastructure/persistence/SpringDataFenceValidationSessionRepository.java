package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.infrastructure.persistence.entity.FenceValidationSessionJpaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data access to {@code fence_validation_sessions}. The partial unique
 * index {@code uq_fvs_active_per_farm} (one RUNNING/NATURAL session per farm)
 * is enforced by PostgreSQL; callers translate the constraint violation into
 * the FENCE_VALIDATION_ALREADY_ACTIVE error (spec §5.4).
 */
public interface SpringDataFenceValidationSessionRepository
        extends JpaRepository<FenceValidationSessionJpaEntity, Long> {

    List<FenceValidationSessionJpaEntity> findByFarmIdOrderByCreatedAtDesc(Long farmId);

    /** Farm-scoped lookup — guards against cross-farm access by id. */
    Optional<FenceValidationSessionJpaEntity> findByIdAndFarmId(Long id, Long farmId);

    /** The farm's in-progress session, if any (RUNNING/NATURAL). */
    Optional<FenceValidationSessionJpaEntity> findFirstByFarmIdAndStatusInOrderByCreatedAtDesc(
            Long farmId, Collection<ValidationSessionStatus> statuses);

    boolean existsByFarmIdAndStatusIn(Long farmId, Collection<ValidationSessionStatus> statuses);

    List<FenceValidationSessionJpaEntity> findByFarmIdAndStatusOrderByCreatedAtDesc(
            Long farmId, ValidationSessionStatus status);

    /** Sessions bound to one fence — fence list badge + cross-session comparison. */
    List<FenceValidationSessionJpaEntity> findBySiteFenceIdOrderByCreatedAtDesc(Long siteFenceId);

    /** Never-started sessions older than the cutoff — orphan sweeper input. */
    List<FenceValidationSessionJpaEntity> findByStatusInAndCreatedAtBefore(
            Collection<ValidationSessionStatus> statuses, java.time.Instant cutoff);

    Page<FenceValidationSessionJpaEntity> findByFarmId(Long farmId, Pageable pageable);

    Page<FenceValidationSessionJpaEntity> findByFarmIdAndStatus(
            Long farmId, ValidationSessionStatus status, Pageable pageable);

    long countByFarmId(Long farmId);

    long countByFarmIdAndStatus(Long farmId, ValidationSessionStatus status);
}
