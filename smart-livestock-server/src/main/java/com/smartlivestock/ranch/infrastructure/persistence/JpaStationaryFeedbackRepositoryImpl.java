package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.StationaryFeedback;
import com.smartlivestock.ranch.domain.repository.StationaryFeedbackRepository;
import com.smartlivestock.ranch.infrastructure.persistence.mapper.StationaryFeedbackMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaStationaryFeedbackRepositoryImpl implements StationaryFeedbackRepository {

    private final SpringDataStationaryFeedbackRepository springDataRepo;

    @Override
    public StationaryFeedback save(StationaryFeedback feedback) {
        return StationaryFeedbackMapper.toDomain(
                springDataRepo.save(StationaryFeedbackMapper.toJpaEntity(feedback)));
    }

    @Override
    public Optional<StationaryFeedback> findByDeviceIdAndWindowStartAndWindowEndAndUserId(
            Long deviceId, Instant windowStart, Instant windowEnd, Long userId) {
        return springDataRepo
                .findByDeviceIdAndWindowStartAndWindowEndAndUserId(
                        deviceId, windowStart, windowEnd, userId)
                .map(StationaryFeedbackMapper::toDomain);
    }

    @Override
    public List<StationaryFeedback> findByDeviceIdAndWindow(Long deviceId, Instant windowStart, Instant windowEnd) {
        return springDataRepo.findByDeviceIdAndWindowStartAndWindowEnd(deviceId, windowStart, windowEnd)
                .stream()
                .map(StationaryFeedbackMapper::toDomain)
                .toList();
    }
}
