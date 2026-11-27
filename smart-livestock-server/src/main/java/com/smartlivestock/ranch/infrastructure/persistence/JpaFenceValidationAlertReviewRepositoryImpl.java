package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.FenceValidationAlertReview;
import com.smartlivestock.ranch.domain.model.ReviewVerdict;
import com.smartlivestock.ranch.domain.repository.FenceValidationAlertReviewRepository;
import com.smartlivestock.ranch.infrastructure.persistence.mapper.FenceValidationAlertReviewMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaFenceValidationAlertReviewRepositoryImpl
        implements FenceValidationAlertReviewRepository {

    private final SpringDataFenceValidationAlertReviewRepository springDataRepo;

    @Override
    public FenceValidationAlertReview save(FenceValidationAlertReview review) {
        if (review.getId() != null) {
            return springDataRepo.findById(review.getId())
                    .map(existing -> {
                        FenceValidationAlertReviewMapper.updateEntity(existing, review);
                        return FenceValidationAlertReviewMapper.toDomain(
                                springDataRepo.save(existing));
                    })
                    .orElseGet(() -> saveNew(review));
        }
        return saveNew(review);
    }

    private FenceValidationAlertReview saveNew(FenceValidationAlertReview review) {
        return FenceValidationAlertReviewMapper.toDomain(springDataRepo.save(
                FenceValidationAlertReviewMapper.toJpaEntity(review)));
    }

    @Override
    public Optional<FenceValidationAlertReview> findById(Long id) {
        return springDataRepo.findById(id).map(FenceValidationAlertReviewMapper::toDomain);
    }

    @Override
    public List<FenceValidationAlertReview> findBySessionId(Long sessionId) {
        return springDataRepo.findBySessionIdOrderByReviewedAtAsc(sessionId).stream()
                .map(FenceValidationAlertReviewMapper::toDomain)
                .toList();
    }

    @Override
    public Optional<FenceValidationAlertReview> findBySessionIdAndAlertId(
            Long sessionId, Long alertId) {
        return springDataRepo.findBySessionIdAndAlertId(sessionId, alertId)
                .map(FenceValidationAlertReviewMapper::toDomain);
    }

    @Override
    public long countBySessionId(Long sessionId) {
        return springDataRepo.countBySessionId(sessionId);
    }

    @Override
    public long countBySessionIdAndVerdict(Long sessionId, ReviewVerdict verdict) {
        return springDataRepo.countBySessionIdAndVerdict(sessionId, verdict);
    }
}
