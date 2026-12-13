package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.repository.FenceLivestockAssociationRepository;
import com.smartlivestock.ranch.infrastructure.persistence.entity.FenceLivestockAssociationJpaEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class JpaFenceLivestockAssociationRepositoryImpl
        implements FenceLivestockAssociationRepository {

    private final SpringDataFenceLivestockAssociationRepository springDataRepo;

    @Override
    @Transactional
    public void replaceForFence(Long farmId, Long fenceId,
                                Collection<Long> livestockIds, String source) {
        List<FenceLivestockAssociationJpaEntity> existing =
                springDataRepo.findByFenceId(fenceId);
        List<Long> wanted = livestockIds.stream().distinct().toList();
        // Remove rows for animals no longer inside.
        springDataRepo.deleteAll(existing.stream()
                .filter(row -> !wanted.contains(row.getLivestockId()))
                .toList());
        java.util.Set<Long> already = existing.stream()
                .map(FenceLivestockAssociationJpaEntity::getLivestockId)
                .collect(java.util.stream.Collectors.toSet());
        Instant now = Instant.now();
        for (Long livestockId : wanted) {
            if (already.contains(livestockId)) {
                continue;
            }
            FenceLivestockAssociationJpaEntity row = new FenceLivestockAssociationJpaEntity();
            row.setFarmId(farmId);
            row.setFenceId(fenceId);
            row.setLivestockId(livestockId);
            row.setSource(source);
            row.setCreatedAt(now);
            springDataRepo.save(row);
        }
    }

    @Override
    public Set<Long> findFenceIdsByLivestockSince(Long livestockId, Instant since) {
        return springDataRepo
                .findFenceIdsByLivestockIdAndCreatedAtGreaterThanEqual(livestockId, since);
    }

    @Override
    @Transactional
    public int deleteByFenceId(Long fenceId) {
        return (int) springDataRepo.deleteByFenceId(fenceId);
    }
}
