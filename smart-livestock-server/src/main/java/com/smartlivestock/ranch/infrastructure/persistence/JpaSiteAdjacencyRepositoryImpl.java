package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.repository.SiteAdjacencyRepository;
import com.smartlivestock.ranch.infrastructure.persistence.entity.SiteAdjacencyJpaEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class JpaSiteAdjacencyRepositoryImpl implements SiteAdjacencyRepository {

    private final SpringDataSiteAdjacencyRepository springDataRepo;

    @Override
    public Set<Long> findAdjacentSiteIds(Long farmId, Long siteId) {
        if (farmId == null || siteId == null) {
            return Set.of();
        }
        Set<Long> adjacent = new HashSet<>();
        for (SiteAdjacencyJpaEntity row : springDataRepo.findByFarmAndSite(farmId, siteId)) {
            Long other = siteId.equals(row.getSiteAId()) ? row.getSiteBId() : row.getSiteAId();
            if (other != null) {
                adjacent.add(other);
            }
        }
        return adjacent;
    }

    @Override
    public List<SiteAdjacency> findPairs(Long farmId) {
        return springDataRepo.findByFarm(farmId).stream()
                .map(row -> new SiteAdjacency(row.getSiteAId(), row.getSiteBId()))
                .toList();
    }

    @Override
    public void add(Long farmId, Long siteAId, Long siteBId) {
        long a = Math.min(siteAId, siteBId);
        long b = Math.max(siteAId, siteBId);
        if (springDataRepo.existsByFarmIdAndSiteAIdAndSiteBId(farmId, a, b)) {
            return;
        }
        SiteAdjacencyJpaEntity row = new SiteAdjacencyJpaEntity();
        row.setFarmId(farmId);
        row.setSiteAId(a);
        row.setSiteBId(b);
        springDataRepo.save(row);
    }

    @Override
    public void remove(Long farmId, Long siteAId, Long siteBId) {
        springDataRepo.deletePair(farmId, siteAId, siteBId);
    }

    @Override
    public void deleteBySiteId(Long siteId) {
        springDataRepo.deleteBySiteId(siteId);
    }
}
