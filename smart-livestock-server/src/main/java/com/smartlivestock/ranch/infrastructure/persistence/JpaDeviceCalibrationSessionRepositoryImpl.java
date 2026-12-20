package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.ranch.infrastructure.persistence.entity.DeviceCalibrationSessionJpaEntity;
import com.smartlivestock.ranch.infrastructure.persistence.mapper.DeviceCalibrationSessionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaDeviceCalibrationSessionRepositoryImpl implements DeviceCalibrationSessionRepository {

    private final SpringDataDeviceCalibrationSessionRepository springDataRepo;

    @Override
    public DeviceCalibrationSession save(DeviceCalibrationSession session) {
        if (session.getId() != null) {
            return springDataRepo.findById(session.getId())
                    .map(existing -> {
                        DeviceCalibrationSessionMapper.updateEntity(existing, session);
                        return DeviceCalibrationSessionMapper.toDomain(springDataRepo.save(existing));
                    })
                    .orElseGet(() -> saveNew(session));
        }
        return saveNew(session);
    }

    private DeviceCalibrationSession saveNew(DeviceCalibrationSession session) {
        DeviceCalibrationSessionJpaEntity saved = springDataRepo.save(
                DeviceCalibrationSessionMapper.toJpaEntity(session));
        return DeviceCalibrationSessionMapper.toDomain(saved);
    }

    @Override
    public Optional<DeviceCalibrationSession> findById(Long id) {
        return springDataRepo.findById(id).map(DeviceCalibrationSessionMapper::toDomain);
    }

    @Override
    public Optional<DeviceCalibrationSession>
            findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                    Long deviceId, String status) {
        return springDataRepo
                .findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                        deviceId, status)
                .map(DeviceCalibrationSessionMapper::toDomain);
    }

    @Override
    public Optional<DeviceCalibrationSession> findTopByDeviceIdAndStatusOrderByStartedAtDesc(
            Long deviceId, String status) {
        return springDataRepo.findTopByDeviceIdAndStatusOrderByStartedAtDesc(deviceId, status)
                .map(DeviceCalibrationSessionMapper::toDomain);
    }

    @Override
    public List<DeviceCalibrationSession> findByDeviceIdOrderByStartedAtDesc(Long deviceId, int limit) {
        PageRequest pageable = PageRequest.of(
                0, Math.max(1, limit), Sort.by(Sort.Direction.DESC, "startedAt"));
        return springDataRepo.findByDeviceId(deviceId, pageable).getContent().stream()
                .map(DeviceCalibrationSessionMapper::toDomain)
                .toList();
    }

    @Override
    public boolean existsByDeviceIdAndInvalidatedAtIsNotNull(Long deviceId) {
        return springDataRepo.existsByDeviceIdAndInvalidatedAtIsNotNull(deviceId);
    }

    @Override
    public int invalidateCompletedSessions(Long deviceId, Instant invalidatedAt, String reason) {
        return springDataRepo.invalidateCompletedSessions(deviceId, invalidatedAt, reason);
    }
}
