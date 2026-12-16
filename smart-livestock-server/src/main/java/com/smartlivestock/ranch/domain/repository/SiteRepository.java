package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.Site;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SiteRepository {

    Site save(Site site);

    Optional<Site> findById(Long id);

    /** Batch lookup used to resolve site names without N+1 (issue #131). */
    List<Site> findAllById(Collection<Long> ids);

    List<Site> findByFarmId(Long farmId);

    List<Site> findByFarmIdAndStatus(Long farmId, String status);

    Optional<Site> findByFarmIdAndNameAndStatus(Long farmId, String name, String status);

    void deleteById(Long id);

    long countByFarmId(Long farmId);
}
