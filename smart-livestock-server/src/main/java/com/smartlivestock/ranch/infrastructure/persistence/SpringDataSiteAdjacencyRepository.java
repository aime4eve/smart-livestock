package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.SiteAdjacencyJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SpringDataSiteAdjacencyRepository
        extends JpaRepository<SiteAdjacencyJpaEntity, Long> {

    @Query("SELECT a FROM SiteAdjacencyJpaEntity a WHERE a.farmId = :farmId "
            + "AND (a.siteAId = :siteId OR a.siteBId = :siteId)")
    List<SiteAdjacencyJpaEntity> findByFarmAndSite(
            @Param("farmId") Long farmId, @Param("siteId") Long siteId);

    @Query("SELECT a FROM SiteAdjacencyJpaEntity a WHERE a.farmId = :farmId ORDER BY a.siteAId, a.siteBId")
    List<SiteAdjacencyJpaEntity> findByFarm(@Param("farmId") Long farmId);

    boolean existsByFarmIdAndSiteAIdAndSiteBId(Long farmId, Long siteAId, Long siteBId);

    @Modifying
    @Query("DELETE FROM SiteAdjacencyJpaEntity a WHERE a.farmId = :farmId "
            + "AND ((a.siteAId = :a AND a.siteBId = :b) OR (a.siteAId = :b AND a.siteBId = :a))")
    int deletePair(@Param("farmId") Long farmId, @Param("a") Long a, @Param("b") Long b);

    @Modifying
    @Query("DELETE FROM SiteAdjacencyJpaEntity a WHERE a.siteAId = :siteId OR a.siteBId = :siteId")
    int deleteBySiteId(@Param("siteId") Long siteId);
}
