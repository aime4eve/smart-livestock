package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.MovementProfile;
import com.smartlivestock.ranch.domain.repository.MovementProfileRepository;
import com.smartlivestock.ranch.infrastructure.persistence.entity.MovementProfileJpaEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaMovementProfileRepositoryImpl implements MovementProfileRepository {

    private final SpringDataMovementProfileRepository springDataRepo;

    @Override
    public Optional<MovementProfile> findById(Long livestockId) {
        return springDataRepo.findById(livestockId).map(JpaMovementProfileRepositoryImpl::toDomain);
    }

    @Override
    public MovementProfile save(MovementProfile profile) {
        MovementProfileJpaEntity entity = springDataRepo.findById(profile.getLivestockId())
                .orElseGet(MovementProfileJpaEntity::new);
        // Natural key: livestock_id is the @Id without generation — the fresh
        // entity path must carry it or the first insert dies on a null PK and
        // the learned movement threshold is never persisted (#29 follow-up).
        entity.setLivestockId(profile.getLivestockId());
        entity.setFarmId(profile.getFarmId());
        entity.setSource(profile.getSource());
        entity.setSpeedP50Mps(profile.getSpeedP50Mps());
        entity.setSpeedP95Mps(profile.getSpeedP95Mps());
        entity.setSpeedMaxMps(profile.getSpeedMaxMps());
        entity.setThresholdMps(profile.getThresholdMps());
        entity.setSampleCount(profile.getSampleCount());
        entity.setQualifiedDays(profile.getQualifiedDays());
        entity.setWindowStart(profile.getWindowStart());
        entity.setComputedAt(profile.getComputedAt());
        entity.setAlgorithmVersion(profile.getAlgorithmVersion());
        return toDomain(springDataRepo.save(entity));
    }

    private static MovementProfile toDomain(MovementProfileJpaEntity e) {
        MovementProfile p = new MovementProfile();
        p.setLivestockId(e.getLivestockId());
        p.setFarmId(e.getFarmId());
        p.setSource(e.getSource());
        p.setSpeedP50Mps(e.getSpeedP50Mps());
        p.setSpeedP95Mps(e.getSpeedP95Mps());
        p.setSpeedMaxMps(e.getSpeedMaxMps());
        p.setThresholdMps(e.getThresholdMps());
        p.setSampleCount(e.getSampleCount() != null ? e.getSampleCount() : 0);
        p.setQualifiedDays(e.getQualifiedDays() != null ? e.getQualifiedDays() : 0);
        p.setWindowStart(e.getWindowStart());
        p.setComputedAt(e.getComputedAt());
        p.setAlgorithmVersion(e.getAlgorithmVersion());
        return p;
    }
}
