package com.smartlivestock.ranch.domain.repository;

import java.util.List;
import java.util.Set;

/**
 * Read side of the explicit site adjacency configuration (issue #78 D3-2-3).
 * The P4 management API owns writes; the alert engine only needs "who is
 * adjacent to the animal's home site".
 */
public interface SiteAdjacencyRepository {

    /** Other site ids explicitly adjacent to {@code siteId} inside the farm. */
    Set<Long> findAdjacentSiteIds(Long farmId, Long siteId);

    /** All explicit pairs of a farm (site_a_id &lt; site_b_id). */
    List<SiteAdjacency> findPairs(Long farmId);

    /** Idempotent insert; callers validate farm and distinct sites. */
    void add(Long farmId, Long siteAId, Long siteBId);

    /** Remove one pair, regardless of argument order. */
    void remove(Long farmId, Long siteAId, Long siteBId);

    /** Remove every pair touching a site (site delete cascade). */
    void deleteBySiteId(Long siteId);

    record SiteAdjacency(Long siteAId, Long siteBId) {
    }
}
