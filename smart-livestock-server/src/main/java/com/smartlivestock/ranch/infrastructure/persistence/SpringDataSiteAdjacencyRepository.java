package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.SiteAdjacencyJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SpringDataSiteAdjacencyRepository
        extends JpaRepository<SiteAdjacencyJpaEntity, Long> {

    @Query("SELECT a FROM SiteAdjacencyJpaEntity a WHERE a.farmId = :farmId "
            + "AND (a.siteAId = :siteId OR a.siteBId = :siteId)")
    List<SiteAdjacencyJpaEntity> findByFarmAndSite(
            @Param("farmId") Long farmId, @Param("siteId") Long siteId);
}
