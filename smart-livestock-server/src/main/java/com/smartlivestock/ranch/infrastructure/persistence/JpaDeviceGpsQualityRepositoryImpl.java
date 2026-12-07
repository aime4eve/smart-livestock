package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.ranch.infrastructure.persistence.mapper.DeviceGpsQualityMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaDeviceGpsQualityRepositoryImpl implements DeviceGpsQualityRepository {

    private final SpringDataDeviceGpsQualityRepository springDataRepo;

    @Override
    public DeviceGpsQuality save(DeviceGpsQuality quality) {
        return springDataRepo.findById(quality.getDeviceId())
                .map(existing -> {
                    DeviceGpsQualityMapper.updateEntity(existing, quality);
                    return DeviceGpsQualityMapper.toDomain(springDataRepo.save(existing));
                })
                .orElseGet(() -> DeviceGpsQualityMapper.toDomain(
                        springDataRepo.save(DeviceGpsQualityMapper.toJpaEntity(quality))));
    }

    @Override
    public Optional<DeviceGpsQuality> findById(Long deviceId) {
        return springDataRepo.findById(deviceId).map(DeviceGpsQualityMapper::toDomain);
    }
}
