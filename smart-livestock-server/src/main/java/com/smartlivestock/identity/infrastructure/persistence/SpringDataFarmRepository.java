package com.smartlivestock.identity.infrastructure.persistence;

import com.smartlivestock.identity.infrastructure.persistence.entity.FarmJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SpringDataFarmRepository extends JpaRepository<FarmJpaEntity, Long> {
    List<FarmJpaEntity> findByTenantId(Long tenantId);

    /** Non-deleted farms only — used for tenant option farm counts. */
    List<FarmJpaEntity> findByTenantIdAndDeletedAtIsNull(Long tenantId);

    /**
     * Farms of the tenant where the user holds an ACTIVE membership row
     * (#119). Soft-deleted farms and farms without an ACTIVE assignment are
     * excluded, so an owner/worker only sees farms they actually belong to.
     */
    @Query("""
            SELECT f FROM FarmJpaEntity f
            JOIN UserFarmAssignmentJpaEntity u ON u.farmId = f.id
                 AND u.userId = :userId AND u.status = 'ACTIVE'
            WHERE f.tenantId = :tenantId AND f.deletedAt IS NULL
            """)
    List<FarmJpaEntity> findActiveAssignedFarmsForUser(@Param("userId") Long userId,
                                                       @Param("tenantId") Long tenantId);

    boolean existsByIdAndTenantId(Long id, Long tenantId);
}
