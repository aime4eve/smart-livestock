package com.smartlivestock.ranch.domain.port;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/**
 * ACL query port for Ranch context to read Health context data.
 */
public interface HealthQueryPort {

    /**
     * Health state of one livestock for ranch views. {@code calvingRiskScore}
     * mirrors {@code health_snapshots.calving_risk_score} (NIX-381) and is
     * null when the calving predictor never scored the animal or released it.
     */
    record LivestockHealthState(
            Long livestockId,
            String tempStatus,
            String motilityStatus,
            int estrusScore,
            BigDecimal currentTemp,
            BigDecimal currentMotility,
            String activityStatus,
            Integer calvingRiskScore
    ) {}

    /**
     * Epidemic mark-diseased state of one livestock for the detail view
     * (plan Task 6): the outbound row with the latest {@code markedAt}
     * supplies the disease type / stamp, and {@code contactCount} is the
     * number of marked outbound rows (contacts claimed by this epidemic
     * source). Empty when the livestock is not currently marked.
     */
    record MarkedSourceState(
            String diseaseType,
            Instant markedAt,
            int contactCount
    ) {}

    record HealthOverview(
            int totalLivestock,
            Double healthyRate,
            int alertCount,
            int criticalCount,
            int feverAbnormalCount,
            int feverCriticalCount,
            int digestiveAbnormalCount,
            int digestiveWatchCount,
            int estrusHighScoreCount,
            double epidemicAbnormalRate,
            // NIX-389 calving scene counts, additive at the end: alert band
            // (calving_risk_score >= 70) and watch band (50-69). Livestock
            // without a snapshot row are not counted.
            int calvingHighRiskCount,
            int calvingWatchCount
    ) {}

    /**
     * Step-count summary for the movement view (issue #23). Steps come from
     * the device accelerometer (period-cumulative, reported then reset), so
     * they are an estimate — a stalled animal shaking its head may still add
     * steps. Shown as a trend reference, never used for a business decision.
     *
     * @param todaySteps            sum since the farm-local day start; null when no step was reported today
     * @param baselineDailyAvgSteps mean of the per-day sums over the baseline days that carried steps; null when none
     * @param stepsReported         whether any step was reported in the window (drives "—" versus 0)
     */
    record StepSummary(Long todaySteps, Double baselineDailyAvgSteps, boolean stepsReported) {}

    Optional<LivestockHealthState> findHealthByLivestockId(Long livestockId);
    List<LivestockHealthState> findHealthByFarmId(Long farmId);
    HealthOverview getHealthOverview(Long farmId);
    Optional<MarkedSourceState> findMarkedSourceByLivestockId(Long livestockId);

    /**
     * Today's steps against the animal's own baseline: days are bucketed in
     * the farm's zone, and the baseline covers the {@code baselineDays} days
     * before {@code todayStart} (each compared with itself, so a placid or an
     * active animal is never judged against a herd-wide range).
     */
    StepSummary stepSummary(Long livestockId, Instant todayStart, ZoneId zone, int baselineDays);
}
