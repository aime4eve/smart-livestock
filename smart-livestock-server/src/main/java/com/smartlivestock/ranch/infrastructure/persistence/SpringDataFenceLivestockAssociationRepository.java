package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.FenceLivestockAssociationJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Set;

public interface SpringDataFenceLivestockAssociationRepository
        extends JpaRepository<FenceLivestockAssociationJpaEntity, Long> {

    @Query("""
            select a.fenceId from FenceLivestockAssociationJpaEntity a
            where a.livestockId = :livestockId and a.createdAt >= :since
            """)
    Set<Long> findFenceIdsByLivestockIdAndCreatedAtGreaterThanEqual(
            @Param("livestockId") Long livestockId, @Param("since") Instant since);

    List<FenceLivestockAssociationJpaEntity> findByFenceId(Long fenceId);

    java.util.Optional<FenceLivestockAssociationJpaEntity> findByFenceIdAndLivestockId(
            Long fenceId, Long livestockId);

    long deleteByFenceId(Long fenceId);
}
