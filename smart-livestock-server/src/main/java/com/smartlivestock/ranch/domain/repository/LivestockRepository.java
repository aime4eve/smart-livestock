package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.Livestock;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LivestockRepository {
    Livestock save(Livestock livestock);
    Optional<Livestock> findById(Long id);

    /**
     * Loads the animal with a row lock for the current transaction. GPS fixes
     * for the same animal must serialize: without it, concurrent consumers
     * read the same previous position and the last commit wins
     * (docs/superpowers/specs/2026-12-16-gps-ingest-serialization-design.md).
     */
    Optional<Livestock> findByIdForUpdate(Long id);

    List<Livestock> findByFarmId(Long farmId);
    /** Excludes soft-deleted rows (deleted_at IS NULL) — export and admin surfaces. */
    List<Livestock> findActiveByFarmId(Long farmId);

    /** Batch lookup by ids, soft-deleted rows excluded. */
    List<Livestock> findAllByIdIn(Collection<Long> ids);

    Optional<Livestock> findByLivestockCode(String livestockCode);
    void deleteById(Long id);
    long countByFarmId(Long farmId);
    long countByFarmIdAndTenantId(Long farmId, Long tenantId);

    /** Count non-deleted livestock for a tenant (across all its farms). */
    long countByTenantId(Long tenantId);

    /** Paginated query without keyword filter. */
    List<Livestock> findByFarmIdPaged(Long farmId, int offset, int limit);

    /**
     * Paginated query matching livestockCode/breed by keyword, or any of the
     * canonical breeds resolved from localized breed names in breedCodes.
     */
    List<Livestock> findByFarmIdAndKeyword(Long farmId, String keyword,
                                           Collection<String> breedCodes, int offset, int limit);

    /** Count non-deleted livestock for a farm. */
    long countByFarmIdPaged(Long farmId);

    /** Count non-deleted livestock matching keyword or breedCodes for a farm. */
    long countByFarmIdAndKeyword(Long farmId, String keyword, Collection<String> breedCodes);

    /** Farms that have at least one active (not deleted) livestock. */
    List<Long> findDistinctFarmIds();

    /** Active livestock assigned to one site. */
    List<Livestock> findByFarmIdAndSiteId(Long farmId, Long siteId);

    /** Count active livestock assigned to one site. */
    long countByFarmIdAndSiteId(Long farmId, Long siteId);

    /** Clear site assignment for a site (site disable/delete cascade). */
    int clearSiteId(Long siteId);
}