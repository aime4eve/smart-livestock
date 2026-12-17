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
    @Transactional
    public void upsertExitHeld(Long farmId, Long fenceId, Long livestockId) {
        // The unique key (fence_id, livestock_id) caps the table at one row
        // per pair: a stale FENCE_CREATE_INIT row is refreshed in place, a
        // missing row is inserted. No conditional "skip if recent" — the
        // refresh IS the 7-day window restart (design §3.2, review D1-2).
        FenceLivestockAssociationJpaEntity row = springDataRepo
                .findByFenceIdAndLivestockId(fenceId, livestockId)
                .orElseGet(FenceLivestockAssociationJpaEntity::new);
        if (row.getId() == null) {
            row.setFarmId(farmId);
            row.setFenceId(fenceId);
            row.setLivestockId(livestockId);
        }
        row.setSource(FenceLivestockAssociationRepository.SOURCE_EXIT_HELD);
        row.setCreatedAt(Instant.now());
        springDataRepo.save(row);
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
