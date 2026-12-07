package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.SiteJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SpringDataSiteRepository extends JpaRepository<SiteJpaEntity, Long> {

    List<SiteJpaEntity> findByFarmId(Long farmId);

    List<SiteJpaEntity> findByFarmIdAndStatus(Long farmId, String status);

    Optional<SiteJpaEntity> findByFarmIdAndNameAndStatus(Long farmId, String name, String status);

    long countByFarmId(Long farmId);
}
