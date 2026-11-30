package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Domain port for fence validation session persistence (spec §4.1).
 *
 * <p>The farm-scoped lookup methods are the primary access path: the
 * application layer must never load a session purely by id, otherwise a
 * request for one farm could address another farm's session.</p>
 */
public interface FenceValidationSessionRepository {

    FenceValidationSession save(FenceValidationSession session);

    Optional<FenceValidationSession> findById(Long id);

    Optional<FenceValidationSession> findByIdAndFarmId(Long id, Long farmId);

    /**
     * One page of farm sessions, newest first (1-based {@code page}).
     * {@code status} is an optional filter.
     */
    List<FenceValidationSession> findPageByFarmId(
            Long farmId, ValidationSessionStatus status, int page, int pageSize);

    long countByFarmId(Long farmId, ValidationSessionStatus status);

    /** The farm's in-progress session (RUNNING or NATURAL), if any. */
    Optional<FenceValidationSession> findActiveByFarmId(Long farmId);

    boolean existsByFarmIdAndStatusIn(
            Long farmId, Collection<ValidationSessionStatus> statuses);

    List<FenceValidationSession> findBySiteFenceId(Long siteFenceId);

    /**
     * Never-started sessions (DRAFT/READY) created before {@code cutoff} —
     * candidates for the orphan-session sweeper (wizard abandoned mid-way).
     */
    List<FenceValidationSession> findOrphansCreatedBefore(
            Collection<ValidationSessionStatus> statuses, java.time.Instant cutoff);
}
