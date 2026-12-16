package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.LivestockJpaEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SpringDataLivestockRepository extends JpaRepository<LivestockJpaEntity, Long> {
    /**
     * Serializes GPS fixes per animal: the row lock is held until the
     * surrounding transaction commits, so a second consumer cannot read the
     * same stale credible position.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM LivestockJpaEntity l WHERE l.id = :id")
    Optional<LivestockJpaEntity> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT l FROM LivestockJpaEntity l WHERE l.farmId = :farmId AND l.deletedAt IS NULL")
    List<LivestockJpaEntity> findByFarmId(@Param("farmId") Long farmId);
    List<LivestockJpaEntity> findByFarmIdAndDeletedAtIsNull(@Param("farmId") Long farmId);

    @Query("SELECT l FROM LivestockJpaEntity l WHERE l.id IN :ids AND l.deletedAt IS NULL")
    List<LivestockJpaEntity> findAllByIdIn(@Param("ids") Collection<Long> ids);


    @Query("SELECT l FROM LivestockJpaEntity l WHERE l.farmId = :farmId AND l.deletedAt IS NULL ORDER BY l.id")
    org.springframework.data.domain.Page<LivestockJpaEntity> findByFarmIdPaged(@Param("farmId") Long farmId,
                                                                               org.springframework.data.domain.Pageable pageable);

    @Query("SELECT COUNT(l) FROM LivestockJpaEntity l WHERE l.farmId = :farmId AND l.deletedAt IS NULL")
    long countByFarmIdActive(@Param("farmId") Long farmId);

    Optional<LivestockJpaEntity> findByLivestockCode(String livestockCode);
    long countByFarmId(Long farmId);

    @Query("SELECT l FROM LivestockJpaEntity l WHERE l.farmId = :farmId AND l.deletedAt IS NULL " +
           "AND (LOWER(l.livestockCode) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(l.breed) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR l.breed IN :breedCodes) ORDER BY l.id")
    List<LivestockJpaEntity> findByFarmIdAndKeyword(@Param("farmId") Long farmId,
                                                    @Param("keyword") String keyword,
                                                    @Param("breedCodes") Collection<String> breedCodes,
                                                    org.springframework.data.domain.Pageable pageable);

    @Query("SELECT COUNT(l) FROM LivestockJpaEntity l WHERE l.farmId = :farmId AND l.deletedAt IS NULL " +
           "AND (LOWER(l.livestockCode) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(l.breed) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR l.breed IN :breedCodes)")
    long countByFarmIdAndKeyword(@Param("farmId") Long farmId,
                                 @Param("keyword") String keyword,
                                 @Param("breedCodes") Collection<String> breedCodes);

    @Query("SELECT COUNT(l) FROM LivestockJpaEntity l WHERE l.farmId = :farmId AND l.deletedAt IS NULL AND l.farmId IN (SELECT fm.id FROM com.smartlivestock.identity.infrastructure.persistence.entity.FarmJpaEntity fm WHERE fm.tenantId = :tenantId)")
    long countByFarmIdAndTenantId(@Param("farmId") Long farmId, @Param("tenantId") Long tenantId);

    @Query("SELECT COUNT(l) FROM LivestockJpaEntity l WHERE l.deletedAt IS NULL AND l.farmId IN (SELECT fm.id FROM com.smartlivestock.identity.infrastructure.persistence.entity.FarmJpaEntity fm WHERE fm.tenantId = :tenantId)")
    long countByTenantId(@Param("tenantId") Long tenantId);

    @Query("SELECT DISTINCT l.farmId FROM LivestockJpaEntity l WHERE l.deletedAt IS NULL")
    List<Long> findDistinctFarmIds();

    @Query("SELECT l FROM LivestockJpaEntity l WHERE l.farmId = :farmId AND l.siteId = :siteId AND l.deletedAt IS NULL")
    List<LivestockJpaEntity> findByFarmIdAndSiteId(@Param("farmId") Long farmId, @Param("siteId") Long siteId);

    @Query("SELECT COUNT(l) FROM LivestockJpaEntity l WHERE l.farmId = :farmId AND l.siteId = :siteId AND l.deletedAt IS NULL")
    long countByFarmIdAndSiteId(@Param("farmId") Long farmId, @Param("siteId") Long siteId);

    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE LivestockJpaEntity l SET l.siteId = NULL WHERE l.siteId = :siteId")
    int clearSiteId(@Param("siteId") Long siteId);
}