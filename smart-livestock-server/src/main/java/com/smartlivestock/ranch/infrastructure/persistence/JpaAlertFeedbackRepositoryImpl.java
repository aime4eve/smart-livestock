package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.AlertFeedback;
import com.smartlivestock.ranch.domain.repository.AlertFeedbackRepository;
import com.smartlivestock.ranch.infrastructure.persistence.mapper.AlertFeedbackMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class JpaAlertFeedbackRepositoryImpl implements AlertFeedbackRepository {

    private final SpringDataAlertFeedbackRepository springDataRepo;

    @Override
    public AlertFeedback save(AlertFeedback feedback) {
        return AlertFeedbackMapper.toDomain(
                springDataRepo.save(AlertFeedbackMapper.toJpaEntity(feedback)));
    }

    @Override
    public List<AlertFeedback> findByAlertId(Long alertId) {
        return springDataRepo.findByAlertId(alertId).stream()
                .map(AlertFeedbackMapper::toDomain)
                .toList();
    }
}
