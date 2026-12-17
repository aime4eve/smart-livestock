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

    String SOURCE_FENCE_CREATE_INIT = "FENCE_CREATE_INIT";
    String SOURCE_EXIT_HELD = "EXIT_HELD";

    /**
     * Replaces the association rows of one fence with the given livestock
     * ids. Rows for animals no longer listed are removed.
     */
    void replaceForFence(Long farmId, Long fenceId, Collection<Long> livestockIds, String source);

    /**
     * Upsert of an EXIT_HELD row: refreshes {@code source} and
     * {@code created_at} when the (fence, livestock) row already exists —
     * including a stale FENCE_CREATE_INIT row — so the 7-day association
     * window restarts on every held zone-exit attempt (exit-alert grading
     * design §3.2). Idempotent; row count is bounded by the (fence,
     * livestock) unique key.
     */
    void upsertExitHeld(Long farmId, Long fenceId, Long livestockId);

    /** Fence ids associated to the animal at or after {@code since}. */
    Set<Long> findFenceIdsByLivestockSince(Long livestockId, java.time.Instant since);

    /** @return number of rows removed */
    int deleteByFenceId(Long fenceId);
}
