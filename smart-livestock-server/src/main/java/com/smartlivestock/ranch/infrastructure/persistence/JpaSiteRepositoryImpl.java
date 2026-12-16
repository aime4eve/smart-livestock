package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.Site;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
import com.smartlivestock.ranch.infrastructure.persistence.mapper.SiteMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaSiteRepositoryImpl implements SiteRepository {

    private final SpringDataSiteRepository springDataRepo;

    @Override
    public Site save(Site site) {
        if (site.getId() != null) {
            return springDataRepo.findById(site.getId())
                    .map(existing -> {
                        SiteMapper.updateEntity(existing, site);
                        return SiteMapper.toDomain(springDataRepo.save(existing));
                    })
                    .orElseGet(() -> saveNew(site));
        }
        return saveNew(site);
    }

    private Site saveNew(Site site) {
        return SiteMapper.toDomain(springDataRepo.save(SiteMapper.toJpaEntity(site)));
    }

    @Override
    public Optional<Site> findById(Long id) {
        return springDataRepo.findById(id).map(SiteMapper::toDomain);
    }

    @Override
    public List<Site> findAllById(Collection<Long> ids) {
        return springDataRepo.findAllById(ids).stream()
                .map(SiteMapper::toDomain)
                .toList();
    }

    @Override
    public List<Site> findByFarmId(Long farmId) {
        return springDataRepo.findByFarmId(farmId).stream()
                .map(SiteMapper::toDomain)
                .toList();
    }

    @Override
    public List<Site> findByFarmIdAndStatus(Long farmId, String status) {
        return springDataRepo.findByFarmIdAndStatus(farmId, status).stream()
                .map(SiteMapper::toDomain)
                .toList();
    }

    @Override
    public Optional<Site> findByFarmIdAndNameAndStatus(Long farmId, String name, String status) {
        return springDataRepo.findByFarmIdAndNameAndStatus(farmId, name, status)
                .map(SiteMapper::toDomain);
    }

    @Override
    public void deleteById(Long id) {
        springDataRepo.deleteById(id);
    }

    @Override
    public long countByFarmId(Long farmId) {
        return springDataRepo.countByFarmId(farmId);
    }
}
