package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.AlertFeedback;
import com.smartlivestock.ranch.domain.repository.AlertFeedbackRepository;
import com.smartlivestock.ranch.infrastructure.persistence.mapper.AlertFeedbackMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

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
    public Optional<AlertFeedback> findByAlertIdAndUserId(Long alertId, Long userId) {
        return springDataRepo.findByAlertIdAndUserId(alertId, userId)
                .map(AlertFeedbackMapper::toDomain);
    }

    @Override
    public Map<String, Long> countByDeviceSince(Long deviceId, java.time.Instant since) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (Object[] row : springDataRepo.countByDeviceSince(deviceId, since)) {
            counts.put((String) row[0], ((Number) row[1]).longValue());
        }
        return counts;
    }

    @Override
    public List<AlertFeedback> findByAlertId(Long alertId) {
        return springDataRepo.findByAlertId(alertId).stream()
                .map(AlertFeedbackMapper::toDomain)
                .toList();
    }
}
