package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.AlertSuppression;
import com.smartlivestock.ranch.domain.model.AlertType;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Port for the alert_suppressions table (dismiss = silence until the
 * condition clears). All reads and clears only touch ACTIVE rows
 * ({@code cleared_at IS NULL}); cleared rows are history and never
 * reported back.
 */
public interface AlertSuppressionRepository {

    /**
     * Insert the suppression, or update the ACTIVE row in place when the
     * same (farmId, scopeKey) already has one — suppression never stacks.
     * The native upsert does not return the row id; callers that need it
     * re-read via {@link #findActive(Long, String)} in the same transaction.
     */
    void upsert(AlertSuppression suppression);

    /** The ACTIVE suppression of one exact scope, if any. */
    Optional<AlertSuppression> findActive(Long farmId, String scopeKey);

    /** All ACTIVE suppressions of a livestock on one fence, any scene/phase. */
    List<AlertSuppression> findActiveByLivestockAndFence(Long livestockId, Long fenceId);

    /**
     * Ids of the alerts dismissed via a NEEDS_ON_SITE suppression that is
     * still ACTIVE in the farm — the exclusion set for ranch-side counts.
     */
    Set<Long> findActiveSuppressedAlertIds(Long farmId);

    /**
     * Clear every ACTIVE suppression of the livestock on the fence (all
     * scenes), e.g. when the fence state returns to SAFE. Only rows with
     * cleared_at IS NULL are updated, so repeat calls return 0.
     */
    int clearByLivestockAndFence(Long livestockId, Long fenceId, String reason, Instant at);

    /**
     * Clear every ACTIVE suppression of the fence regardless of livestock,
     * e.g. when the fence geometry changes or is disabled. Idempotent.
     */
    int clearByFence(Long fenceId, String reason, Instant at);

    /**
     * Clear every ACTIVE suppression of the livestock across all fences,
     * e.g. when the livestock moves to another site. Idempotent.
     */
    int clearByLivestock(Long livestockId, String reason, Instant at);

    /**
     * Clear the device's ACTIVE suppression of one alert type, e.g. when
     * the condition recovers (back online, battery ok, tamper/clock ok).
     * Idempotent — only ACTIVE rows are updated, repeat calls return 0.
     */
    int clearByDeviceAndType(Long deviceId, AlertType type, String reason, Instant at);
}
