package com.smartlivestock.health.application.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class HealthDtos {

    private HealthDtos() {}

    // ── Temperature ─────────────────────────────────────────────

    public record TemperatureReading(
            BigDecimal temperature,
            Instant timestamp
    ) {}

    public record FeverListItem(
            String livestockId,
            String livestockCode,
            String breed,
            BigDecimal baselineTemp,
            BigDecimal currentTemp,
            BigDecimal delta,
            String status,
            String conclusion
    ) {}

   public record FeverDetail(
           String livestockId,
           String livestockCode,
           BigDecimal baselineTemp,
           BigDecimal threshold,
           String status,
           String conclusion,
           List<TemperatureReading> recent72h,
           // Individual baseline learning provenance (plan 2026-11-03):
           // all seven fields come straight from the health snapshot and
           // stay null when no snapshot exists or the baseline is DEFAULT
           // except baselineSource, which reads "DEFAULT".
           String baselineSource,
           Integer baselineSampleCount,
           Integer baselineQualifiedDays,
           Instant baselineWindowStart,
           Instant baselineComputedAt,
           BigDecimal baselineBandLow,
           BigDecimal baselineBandHigh,
           AiAnomalySummary aiAnomaly
   ) {}

    public record FeverListResponse(
            List<FeverListItem> items
    ) {}

    // ── Digestive ───────────────────────────────────────────────

    public record MotilityReading(
            BigDecimal frequency,
            BigDecimal intensity,
            Long rawCounter,
            Long counterDelta,
            String source,
            Instant timestamp
    ) {}

    public record DeviceHealthSeries(
            String deviceId,
            List<TemperatureReading> temperature72h,
            List<MotilityReading> motility24h
    ) {}

    public record DigestiveListItem(
            String livestockId,
            String livestockCode,
            String breed,
            BigDecimal motilityBaseline,
            BigDecimal currentFrequency,
            String status,
            String advice
    ) {}

   public record DigestiveDetail(
           String livestockId,
           String livestockCode,
           BigDecimal motilityBaseline,
           String status,
           String advice,
           List<MotilityReading> recent24h,
           AiAnomalySummary aiAnomaly
   ) {}

    public record DigestiveListResponse(
            List<DigestiveListItem> items
    ) {}

    // ── Estrus ──────────────────────────────────────────────────

    public record EstrusTrendPoint(
            int score,
            Instant timestamp
    ) {}

    public record EstrusListItem(
            String livestockId,
            String livestockCode,
            String breed,
            String gender,
            int score,
            Integer stepIncreasePercent,
            BigDecimal tempDelta,
            BigDecimal distanceDelta,
            Instant timestamp,
            String advice
    ) {}

   public record EstrusDetail(
           String livestockId,
           String livestockCode,
           int score,
           Integer stepIncreasePercent,
           BigDecimal tempDelta,
           BigDecimal distanceDelta,
           Instant timestamp,
           String advice,
           List<EstrusTrendPoint> trend7d,
           // Baseline audit from the latest estrus score row (plan 2026-11-03):
           // what baseline the score was computed against and its provenance.
           // Null on legacy rows written before learning existed.
           BigDecimal baselineUsed,
           String baselineSource,
           AiAnomalySummary aiAnomaly,
           // ── Score explanation (NIX-390 Task 2), all nullable so old
           // clients ignore them and unexplainable rows degrade to the plain
           // score card. Flat style matches the rest of this file. scoredAt is
           // already exposed as `timestamp` above (same column), not repeated.
           Instant baselineComputedAt,
           // Which formula produced the row: LEGACY | NORMALIZED-V2; null when
           // no row exists at all.
           String featureVersion,
           // Display-only level ratios of the NORMALIZED path; null on LEGACY
           // rows (their step column is a short-window increase percent).
           BigDecimal activityRatio,
           BigDecimal distanceRatio,
           // Component breakdown behind the score (0-100 per feature + the
           // weight each actually carried). Null when featureVersion is
           // missing/unknown — the frontend then degrades to static help.
           Double activityScore,
           Double temperatureScore,
           Double distanceScore,
           Double weightActivity,
           Double weightTemperature,
           Double weightDistance,
           // Whether the channel actually fed the weighted sum (null = row not
           // explainable; false = e.g. CAPSULE-only fixture without distance).
           Boolean distanceParticipated,
           Boolean temperatureParticipated
   ) {}

    public record EstrusListResponse(
            List<EstrusListItem> items
    ) {}

    // ── Calving predictions (subscription-gated, NIX-389) ───────

    /**
     * One row of the calving prediction list: the latest calving_predictions
     * row per livestock, joined with the livestock code. Baseline audit
     * columns (baseline_used / source / computed_at / algorithm_version) are
     * deliberately withheld — internal provenance, not user-facing data.
     * {@code riskScore} itself distinguishes the alert band (>= 70) from the
     * watch band (50-69); the list only contains heads whose current snapshot
     * score is >= 50.
     */
    public record CalvingPredictionItem(
            String livestockId,
            String livestockCode,
            int riskScore,
            Instant predictedAt,
            Instant expectedWindowStart,
            Instant expectedWindowEnd,
            BigDecimal tempDropCelsius,
            BigDecimal activityRatio,
            Boolean priorEnabled
    ) {}

    public record CalvingPredictionListResponse(
            List<CalvingPredictionItem> items
    ) {}

    // ── Epidemic ────────────────────────────────────────────────

    public record HerdHealthMetrics(
            BigDecimal avgTemperature,
            BigDecimal avgActivity,
            BigDecimal abnormalRate,
            int totalLivestock,
            int abnormalCount
    ) {}

    public record ContactTraceItem(
            String fromId,
            String fromCode,
            String toId,
            String toCode,
            BigDecimal proximity,
            Instant lastContact
    ) {}

    public record EpidemicResponse(
            HerdHealthMetrics metrics,
            List<ContactTraceItem> contacts,
            String riskLevel
    ) {}

    // ── Overview ────────────────────────────────────────────────

    public record HealthOverviewStats(
            int totalLivestock,
            Double healthyRate,
            int alertCount,
            int criticalCount,
            Double deviceOnlineRate,
            String healthTrend,
            String livestockTrend,
            int aiAnomalyCount,
            double avgAiAnomalyScore
    ) {}

    public record SceneSummaryFever(int abnormalCount, int criticalCount, int elevatedCount, int activeAlertCount) {}
    public record SceneSummaryDigestive(int abnormalCount, int watchCount, int activeAlertCount) {}
    public record SceneSummaryEstrus(int highScoreCount, boolean breedingAdvice, int activeAlertCount) {}
    public record SceneSummaryEpidemic(String status, double abnormalRate, int activeAlertCount,
                                       boolean hasMarkedSource) {}
    public record SceneSummaryAi(int anomalyCount, int highScoreCount, double avgScore, int activeAlertCount) {}

    public record SceneSummary(
            SceneSummaryFever fever,
            SceneSummaryDigestive digestive,
            SceneSummaryEstrus estrus,
            SceneSummaryEpidemic epidemic,
            SceneSummaryAi ai
    ) {}

    // ── Health episodes (NIX-245 workbenches) ────────────────────

    /**
     * One workbench row: current scene state + its open ticket + AI view.
     * Severity/band values are codes — the frontend maps them to localized
     * plain-language labels (spec §6, "界面说人话").
     */
    public record EpisodeRow(
            Long livestockId,
            String livestockCode,
            String statusLevel,        // critical | warning | watch | normal
            Double currentValue,       // °C / motility freq / estrus score per scene
            Double baseline,
            Double durationHours,      // from the open ticket's createdAt
            String trend,              // up | down | flat (fever scene only)
            double aiScore,
            String aiBand,             // calm | watch | alarm (AiHealthBands)
            String aiFindingCode,      // temp_spike | rhythm_off | multi_shift | none
            java.time.Instant aiAssessedAt,
            int activeAlertCount,
            String alertSeverity,      // CRITICAL | WARNING | null
            boolean unread
    ) {}

    public record EpisodeBoard(
            String scene,              // fever | digestive | estrus | epidemic
            int totalLivestock,
            int abnormalCount,
            int activeAlertCount,
            boolean reconciled,        // abnormalCount == activeAlertCount
            double epidemicRate,       // epidemic scene only, else 0
            List<EpisodeRow> abnormal,
            List<EpisodeRow> recoveredToday,
            List<EpisodeRow> normal
    ) {}

    public record PendingTask(
            String id,
            String title,
            String subtitle,
            String routePath,
            String severity
    ) {}

    public record HealthOverviewResponse(
            HealthOverviewStats stats,
            SceneSummary sceneSummary,
            List<PendingTask> pendingTasks
    ) {}

    // ── Health Detail Charts (subscription-gated) ──────────────

    public record DailyFeverHour(String date, double hours) {}

    public record IntensityCell(int hour, double intensity, boolean abnormal) {}

    public record ActivityComparisonData(
            int recentSteps, int baselineSteps,
            double recentDistance, double baselineDistance,
            double recentActivityIndex, double baselineActivityIndex
    ) {}

    public record ContactNode(
            String livestockId, String livestockCode,
            double proximityMeters, int contactDurationMinutes,
            Instant lastContactAt, int hoursAgo,
            int timeScore, int distanceScore, int durationScore,
            int totalRiskScore, String riskLevel
    ) {}

    public record ContactNetworkResponse(
            String sourceLivestockId, String sourceLivestockCode,
            String diseaseType, Instant markedAt,
            List<ContactNode> contacts
    ) {}

    public record MarkDiseaseRequest(
            Long livestockId, String diseaseType, Integer windowHours
    ) {}

    /**
     * Mark-diseased response (spec §4.2/§4.3): how many contact rows the
     * instant analysis track generated or refreshed, plus a machine-readable
     * warning code when no GPS trajectory existed in the window
     * ({@code error.epidemicNoGpsWindow}); HTTP stays 200 either way.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record MarkDiseaseResponse(
            int contactsGenerated, String warning
    ) {}

    // ── Epidemic workbench (three-view contact tracing) ─────────

    public record EpidemicAnimalRef(
            String livestockId,
            String livestockCode
    ) {}

    public record EpidemicSourceData(
            String livestockId,
            String livestockCode,
            String diseaseType,
            Instant markedAt,
            String status
    ) {}

    public record EpidemicHerdMetricsData(
            BigDecimal avgTemperature,
            double abnormalRate,
            int totalLivestock,
            int abnormalCount,
            String riskLevel
    ) {}

    public record EpidemicWorkbenchContext(
            EpidemicSourceData source,
            int windowHours,
            Instant generatedAt,
            Instant syncedAt,
            EpidemicHerdMetricsData herdMetrics,
            Integer lastContactAgeMinutes
    ) {}

    public record EpidemicTierSummary(
            String key,
            int rank,
            int count
    ) {}

    public record EpidemicHealthSignal(
            BigDecimal currentTemp,
            String tempStatus,
            String motilityStatus,
            boolean hasActiveHealthAlert,
            BigDecimal aiAnomalyScore
    ) {}

    public record EpidemicLivestockWorkbenchItem(
            String livestockId,
            String livestockCode,
            String fenceName,
            String dispositionTier,
            int rank,
            String recommendedAction,
            String actionStatus,
            Long dispositionId,
            Instant dueAt,
            boolean directSourceContact,
            int shortestDepth,
            int directContactCount,
            int maxRiskScore,
            String maxRiskLevel,
            Instant lastContactAt,
            Integer lastContactAgeMinutes,
            EpidemicHealthSignal health,
            List<String> reasonCodes,
            List<Long> eventIds,
            List<String> pathIds
    ) {}

    public record EpidemicEventItem(
            Long eventId,
            EpidemicAnimalRef from,
            EpidemicAnimalRef to,
            double proximityMeters,
            int durationMinutes,
            Instant lastContactAt,
            long hoursAgo,
            int timeScore,
            int distanceScore,
            int durationScore,
            int riskScore,
            String riskLevel,
            List<String> factorCodes
    ) {}

    public record EpidemicGraphNode(
            String livestockId,
            String livestockCode,
            String kind,
            String dispositionTier
    ) {}

    public record EpidemicGraphEdge(
            String edgeId,
            String fromLivestockId,
            String toLivestockId,
            Long eventId,
            int depth,
            int riskScore,
            String riskLevel
    ) {}

    public record EpidemicGraphPath(
            String pathId,
            List<String> livestockIds,
            List<String> edgeIds,
            int depth,
            int riskScore,
            String riskLevel
    ) {}

    public record EpidemicNetworkGraph(
            String sourceLivestockId,
            int maxDepth,
            List<EpidemicGraphNode> nodes,
            List<EpidemicGraphEdge> edges,
            List<EpidemicGraphPath> paths
    ) {}

    public record EpidemicWorkbenchResponse(
            EpidemicWorkbenchContext context,
            List<EpidemicTierSummary> tiers,
            List<EpidemicLivestockWorkbenchItem> livestock,
            List<EpidemicEventItem> events,
            EpidemicNetworkGraph network
    ) {}

    public record EpidemicDispositionRequest(
            Long livestockId,
            Long sourceLivestockId,
            String actionCode,
            Long eventId,
            // The window/depth the client is currently displaying. The create
            // path recomputes the workbench to classify the item, so it must
            // use the same view — otherwise an item only visible under a wider
            // window can never be registered (GitLab #94). Omitted by older
            // clients, which keeps the previous 72h/2 defaults.
            Integer windowHours,
            Integer maxDepth
    ) {}

    public record EpidemicDispositionResponse(
            Long id,
            String livestockId,
            String sourceLivestockId,
            String tier,
            String actionCode,
            String status,
            List<String> reasonCodes,
            Instant dueAt,
            Instant completedAt,
            // False when an active disposition already existed and was
            // returned as-is (idempotent create) — the client uses it to
            // phrase the toast correctly ("registered" vs "already running").
            boolean created
    ) {}

// ── Stats / Trends ─────────────────────────────────────────

    public record StatsTrendPoint(String date, double value) {}

    public record StatsSummary(
            int totalLivestock,
            Double healthyRate,
            int alertCount,
            int criticalCount,
            double avgTemperature,
            double avgMotility
    ) {}

    public record StatsResponse(
            StatsSummary summary,
            List<StatsTrendPoint> temperatureTrend,
            List<StatsTrendPoint> healthRateTrend,
            List<StatsTrendPoint> alertTrend,
           Map<String, Integer> healthDistribution
   ) {}

   public record AiAnomalySummary(
           Double anomalyScore,
           String anomalyType,
           Integer nEff,
           String capabilityUsed,
           Instant assessedAt
   ) {}
}
