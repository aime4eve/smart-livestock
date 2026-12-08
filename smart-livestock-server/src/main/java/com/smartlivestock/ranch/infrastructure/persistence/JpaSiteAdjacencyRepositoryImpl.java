package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.repository.SiteAdjacencyRepository;
import com.smartlivestock.ranch.infrastructure.persistence.entity.SiteAdjacencyJpaEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.HashSet;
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
}
