package com.smartlivestock.ranch.domain.repository;

import java.util.Collection;
import java.util.Set;

/**
 * Initialization associations written at fence creation (issue #53): the set
 * of animals already inside a newly created fence. The alert engine reads
 * them through the same 7-day window it applies to FENCE_* alerts, so stale
 * rows expire instead of fanning out.
 */
public interface FenceLivestockAssociationRepository {

    /**
     * Replaces the association rows of one fence with the given livestock
     * ids. Rows for animals no longer listed are removed.
     */
    void replaceForFence(Long farmId, Long fenceId, Collection<Long> livestockIds, String source);

    /** Fence ids associated to the animal at or after {@code since}. */
    Set<Long> findFenceIdsByLivestockSince(Long livestockId, java.time.Instant since);

    /** @return number of rows removed */
    int deleteByFenceId(Long fenceId);
}
