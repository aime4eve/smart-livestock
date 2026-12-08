package com.smartlivestock.ranch.domain.repository;

import java.util.Set;

/**
 * Read side of the explicit site adjacency configuration (issue #78 D3-2-3).
 * The P4 management API owns writes; the alert engine only needs "who is
 * adjacent to the animal's home site".
 */
public interface SiteAdjacencyRepository {

    /** Other site ids explicitly adjacent to {@code siteId} inside the farm. */
    Set<Long> findAdjacentSiteIds(Long farmId, Long siteId);
}
