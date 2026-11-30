package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.L3Verdict;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.domain.repository.FenceValidationEventRepository;
import com.smartlivestock.ranch.infrastructure.persistence.mapper.FenceValidationEventMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaFenceValidationEventRepositoryImpl implements FenceValidationEventRepository {

    private static final List<ValidationOutcome> VALID_CONTROLLED_OUTCOMES =
            List.of(ValidationOutcome.HIT, ValidationOutcome.MISS);

    private final SpringDataFenceValidationEventRepository springDataRepo;

    @Override
    public FenceValidationEvent save(FenceValidationEvent event) {
        if (event.getId() != null) {
            return springDataRepo.findById(event.getId())
                    .map(existing -> {
                        FenceValidationEventMapper.updateEntity(existing, event);
                        return FenceValidationEventMapper.toDomain(springDataRepo.save(existing));
                    })
                    .orElseGet(() -> saveNew(event));
        }
        return saveNew(event);
    }

    private FenceValidationEvent saveNew(FenceValidationEvent event) {
        return FenceValidationEventMapper.toDomain(
                springDataRepo.save(FenceValidationEventMapper.toJpaEntity(event)));
    }

    @Override
    public Optional<FenceValidationEvent> findById(Long id) {
        return springDataRepo.findById(id).map(FenceValidationEventMapper::toDomain);
    }

    @Override
    public List<FenceValidationEvent> findBySessionId(Long sessionId) {
        return springDataRepo.findBySessionIdOrderByOccurredAtAsc(sessionId).stream()
                .map(FenceValidationEventMapper::toDomain)
                .toList();
    }

    @Override
    public List<FenceValidationEvent> findBySessionIdAndOutcome(
            Long sessionId, ValidationOutcome outcome) {
        return springDataRepo.findBySessionIdAndOutcomeOrderByOccurredAtAsc(sessionId, outcome)
                .stream()
                .map(FenceValidationEventMapper::toDomain)
                .toList();
    }

    @Override
    public long countBySessionIdAndOutcome(Long sessionId, ValidationOutcome outcome) {
        return springDataRepo.countBySessionIdAndOutcome(sessionId, outcome);
    }

    @Override
    public long countBySessionIdAndKindAndOutcomeNot(
            Long sessionId, ValidationEventKind kind, ValidationOutcome outcome) {
        return springDataRepo.countBySessionIdAndKindAndOutcomeNot(sessionId, kind, outcome);
    }

    @Override
    public Optional<FenceValidationEvent> findPendingExitCovering(
            Long sessionId, Long livestockId, Instant alertTime) {
        if (alertTime == null) {
            return Optional.empty();
        }
        return springDataRepo
                .findFirstBySessionIdAndLivestockIdAndKindAndOutcomeAndOccurredAtLessThanEqualAndWindowEndAtGreaterThanEqualOrderByOccurredAtDesc(
                        sessionId, livestockId, ValidationEventKind.EXIT, ValidationOutcome.PENDING,
                        alertTime, alertTime)
                .map(FenceValidationEventMapper::toDomain);
    }

    @Override
    public int markHitIfPending(Long eventId, Long alertId, Instant matchedAt, int latencySeconds) {
        return springDataRepo.markHitIfPending(
                eventId, alertId, matchedAt, latencySeconds,
                ValidationOutcome.PENDING, ValidationOutcome.HIT);
    }

    @Override
    public int markMissIfPending(Long eventId, L3Verdict verdict, String note) {
        return springDataRepo.markMissIfPending(
                eventId, verdict, note, ValidationOutcome.PENDING, ValidationOutcome.MISS);
    }

    @Override
    public List<FenceValidationEvent> findTimedOutPending(Instant now, int limit) {
        return springDataRepo.findTimedOutPending(
                        ValidationOutcome.PENDING, now, ValidationSessionStatus.RUNNING,
                        PageRequest.of(0, Math.max(limit, 1)))
                .stream()
                .map(FenceValidationEventMapper::toDomain)
                .toList();
    }

    @Override
    public List<FenceValidationEvent> findTimedOutPendingBySession(Long sessionId, Instant now) {
        return springDataRepo.findTimedOutPendingBySession(
                        sessionId, ValidationOutcome.PENDING, now)
                .stream()
                .map(FenceValidationEventMapper::toDomain)
                .toList();
    }

    @Override
    public long countValidControlledExits(Long sessionId) {
        return springDataRepo.countValidControlledExits(
                sessionId,
                ValidationEventKind.EXIT,
                VALID_CONTROLLED_OUTCOMES,
                L3Verdict.STRUCTURAL_MISS);
    }
}
