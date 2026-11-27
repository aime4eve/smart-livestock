package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.L3Verdict;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;
import com.smartlivestock.ranch.domain.repository.FenceValidationEventRepository;
import com.smartlivestock.ranch.infrastructure.persistence.mapper.FenceValidationEventMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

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
    public long countValidControlledExits(Long sessionId) {
        return springDataRepo.countValidControlledExits(
                sessionId,
                ValidationEventKind.EXIT,
                VALID_CONTROLLED_OUTCOMES,
                L3Verdict.STRUCTURAL_MISS);
    }
}
