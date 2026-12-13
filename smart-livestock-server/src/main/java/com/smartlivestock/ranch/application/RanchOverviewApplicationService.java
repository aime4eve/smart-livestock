package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.dto.RanchOverviewDto;
import com.smartlivestock.ranch.application.dto.RanchOverviewDto.*;
import com.smartlivestock.ranch.application.service.AlertMessageLocalizer;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.port.HealthQueryPort;
import com.smartlivestock.ranch.domain.port.HealthQueryPort.LivestockHealthState;
import com.smartlivestock.ranch.domain.port.HealthQueryPort.HealthOverview;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.LockedTilePolicyPort;
import com.smartlivestock.ranch.domain.port.SceneGatePort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.FenceZoneRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceLivestockCounter;
import com.smartlivestock.ranch.domain.service.HealthStatusDeriver;
import com.smartlivestock.ranch.infrastructure.persistence.SpringDataAlertReadStatusRepository;
import com.smartlivestock.shared.cache.RedisCacheService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RanchOverviewApplicationService {

    /**
     * Calving risk at/above which the map marker turns WARNING (NIX-381 map
     * linkage). Mirrors the default of {@code smartlivestock.calving.alert-threshold};
     * hardcoded like the estrus 70 above it because ranch must not depend on
     * health configuration.
     */
    private static final int CALVING_WARNING_SCORE = HealthStatusDeriver.CALVING_WARNING_SCORE;
    /** NIX-389 calving tile: watch band lower bound (alert band starts at {@link #CALVING_WARNING_SCORE}). */
    private static final int CALVING_WATCH_SCORE = 50;

    /**
     * NIX-389 gating: feature_gates key per health scene tile, in the fixed
     * fever/digestive/estrus/epidemic/ai/calving order of the tiles.
     */
    private static final List<String> SCENE_GATE_KEYS = List.of(
            "temperature_monitor", "peristaltic_monitor", "estrus_detect",
            "epidemic_alert", "health_score", "calving_warning");

    private final FenceRepository fenceRepository;
    private final LivestockRepository livestockRepository;
    private final AlertRepository alertRepository;
    private final HealthQueryPort healthQueryPort;
    private final IoTQueryPort ioTQueryPort;
    private final IdentityQueryPort identityQueryPort;
    private final SpringDataAlertReadStatusRepository readStatusRepository;
    private final FenceZoneRepository fenceZoneRepository;
    private final FenceLivestockCounter fenceLivestockCounter;
    private final RedisCacheService redisCacheService;
    private final ObjectMapper objectMapper;
    private final AlertMessageLocalizer alertMessageLocalizer;
    private final SceneGatePort sceneGatePort;
    private final LockedTilePolicyPort lockedTilePolicyPort;


    @Transactional(readOnly = true)
    public RanchOverviewResponse getOverview(Long farmId, Long userId, Long tenantId) {
        // 0. Short-TTL Redis cache to absorb polling bursts (30s timer) and concurrent viewers.
        String cacheKey = "ranch:overview:" + farmId + ":" + userId + ":"
                + LocaleContextHolder.getLocale().toLanguageTag();
        try {
            String cached = redisCacheService.get(cacheKey);
            if (cached != null) {
                return objectMapper.readValue(cached, RanchOverviewResponse.class);
            }
        } catch (Exception ignored) {
            // Cache miss or deserialization error — fall through to DB query
        }

        // 1. Livestock with health + GPS
        List<Livestock> livestockList = livestockRepository.findByFarmId(farmId);
        Set<Long> trackedLivestockIds = ioTQueryPort
                .findActiveDevicesByLivestockIds(livestockList.stream().map(Livestock::getId).toList())
                .entrySet()
                .stream()
                .filter(entry -> entry.getValue().stream()
                        .anyMatch(device -> "TRACKER".equals(device.deviceType())))
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
        List<Livestock> trackedLivestock = livestockList.stream()
                .filter(livestock -> trackedLivestockIds.contains(livestock.getId()))
                .toList();

        // 2. Fences
        List<Fence> fences = fenceRepository.findByFarmId(farmId);
        List<FenceData> fenceDataList = fences.stream()
                .map(f -> FenceData.from(f, fenceLivestockCounter.countInFence(trackedLivestock, f)))
                .toList();

        List<LivestockHealthState> healthStates = healthQueryPort.findHealthByFarmId(farmId);
        Map<Long, LivestockHealthState> healthMap = healthStates.stream()
                .collect(Collectors.toMap(LivestockHealthState::livestockId, h -> h, (a, b) -> a));

        // 3. Alerts (active only) — fetched before markers so the health-ticket
        // red dot derives from the same list (no extra query)
        List<Alert> allAlerts = alertRepository.findByFarmId(farmId);
        List<Alert> activeAlerts = allAlerts.stream()
                .filter(a -> a.getStatus() == AlertStatus.ACTIVE)
                .toList();
        Set<Long> healthTicketLivestockIds = activeAlerts.stream()
                .filter(a -> a.getLivestockId() != null)
                .filter(a -> a.getType() == AlertType.TEMPERATURE_ABNORMAL
                        || a.getType() == AlertType.DIGESTIVE_ABNORMAL
                        || a.getType() == AlertType.ESTRUS
                        || a.getType() == AlertType.EPIDEMIC
                        || a.getType() == AlertType.AI_ANOMALY
                        || a.getType() == AlertType.CALVING_WARNING)
                .map(Alert::getLivestockId)
                .collect(Collectors.toSet());

        List<LivestockMarker> markers = trackedLivestock.stream()
                .filter(l -> l.getLastLatitude() != null && l.getLastLongitude() != null)
                .map(l -> {
                    var health = healthMap.get(l.getId());
                    String healthStatus = "NORMAL";
                    String primaryAlert = "";
                    if (health != null) {
                        healthStatus = deriveHealthStatus(health);
                        primaryAlert = derivePrimaryAlert(health);
                    }
                    return new LivestockMarker(
                            String.valueOf(l.getId()),
                            l.getLivestockCode(),
                            l.getLastLatitude(),
                            l.getLastLongitude(),
                            healthStatus,
                            primaryAlert,
                            healthTicketLivestockIds.contains(l.getId())
                    );
                })
                .toList();
        Set<Long> readAlertIds = userId != null && !activeAlerts.isEmpty()
                ? readStatusRepository.findReadAlertIdsByUserId(userId,
                        activeAlerts.stream().map(Alert::getId).toList())
                : Set.of();
        // #57 (方案A): livestock ids behind an open breach episode. FENCE_APPROACH
        // is still inside the fence (approach band) and must not count; a
        // livestock with no ACTIVE breach alert is not "outside" however its raw
        // coordinates look, because the alert engine already gated the frame.
        Set<Long> breachedLivestockIds = activeAlerts.stream()
                .filter(a -> a.getType() == AlertType.FENCE_BREACH)
                .filter(a -> a.getLivestockId() != null)
                .map(Alert::getLivestockId)
                .collect(Collectors.toSet());
        // Resolve device serials for device-originated alerts once (batch port call)
        List<Long> alertDeviceIds = activeAlerts.stream()
                .map(Alert::getDeviceId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, String> alertDeviceCodes = ioTQueryPort.findDeviceCodesByIds(alertDeviceIds);

        List<AlertData> alertDataList = activeAlerts.stream()
                .map(a -> new AlertData(
                        a.getId(),
                        a.getType().name(),
                        a.getSeverity().name(),
                        a.getStatus().name(),
                        alertMessageLocalizer.localize(a),
                        a.getLivestockId(),
                        a.getFenceId(),
                        a.getDeviceId(),
                        a.getDeviceId() == null ? null : alertDeviceCodes.get(a.getDeviceId()),
                        a.getCreatedAt(),
                        readAlertIds.contains(a.getId()),
                        a.getResolvedType(),
                        a.getResolvedAt(),
                        null,
                        null
                ))
                .toList();

        // 4. Alert summaries grouped by type (ACTIVE only)
        Map<String, Integer> fenceAlertSummary = buildFenceAlertSummary(allAlerts);
        Map<String, Integer> healthAlertSummary = buildHealthAlertSummary(allAlerts);

        // Reuse the already-loaded livestock/health/alerts data instead of re-querying
        // (getHealthOverview would re-fetch snapshots, livestock, and alerts a second time).
        HealthOverview healthOverview = buildHealthOverview(livestockList, healthStates, activeAlerts);
        // null = 租户无设备（旧实现空租户假显 100%、无租户假显 85%，2026-10-19 语义修正）
        Double deviceOnlineRate = tenantId != null
                ? ioTQueryPort.getDeviceOnlineRate(tenantId)
                : null;

        // 6. Location breakdown: inFenceRate + no-GPS / outside-fence counts.
        // #57 (方案A): outsideFenceCount follows the alert engine's episode
        // caliber — the ACTIVE FENCE_BREACH rows the alert list shows — so the
        // overview reconciles with the alert center by construction instead of
        // re-running an un-gated point-in-polygon that can disagree with the
        // gated engine (SKIP/DRIFT frames, un-associated fences, stale fix).
        // The geometry calibers above (per-fence counts, inFenceRate) keep
        // their direct polygon semantics with the 24h POSITION_MAX_AGE gate.
        // Note: total = inside + outside + noGps no longer holds by design;
        // the three figures now answer different questions.
        LocationBreakdown trackerBreakdown = calculateLocationBreakdown(trackedLivestock, fences);
        int untrackedCount = livestockList.size() - trackedLivestock.size();
        int outsideFenceCount = (int) trackedLivestock.stream()
                .filter(l -> breachedLivestockIds.contains(l.getId()))
                .count();
        LocationBreakdown breakdown = new LocationBreakdown(
                trackerBreakdown.inFenceRate(),
                trackerBreakdown.noGpsCount() + untrackedCount,
                outsideFenceCount
        );

        OverallStats overallStats = new OverallStats(
                healthOverview.totalLivestock(),
                healthOverview.healthyRate(),  // Double (nullable)
                healthOverview.alertCount(),
                healthOverview.criticalCount(),
                deviceOnlineRate,
                breakdown.inFenceRate(),
                breakdown.noGpsCount(),
                breakdown.outsideFenceCount()
        );

        SceneSummary sceneSummary = new SceneSummary(
                new SceneSummaryFever(
                        healthOverview.feverAbnormalCount(),
                        healthOverview.feverCriticalCount()),
                new SceneSummaryDigestive(
                        healthOverview.digestiveAbnormalCount(),
                        healthOverview.digestiveWatchCount()),
                new SceneSummaryEstrus(healthOverview.estrusHighScoreCount()),
                new SceneSummaryEpidemic(healthOverview.epidemicAbnormalRate()),
                new SceneSummaryCalving(
                        healthOverview.calvingHighRiskCount(),
                        healthOverview.calvingWatchCount()),
                buildSceneGating()
        );

        // 7. Pending tasks derived from critical/warning livestock
        List<PendingTask> pendingTasks = new ArrayList<>();
        for (var l : livestockList) {
            var health = healthMap.get(l.getId());
            if (health == null) continue;

            String status = deriveHealthStatus(health);
            if ("CRITICAL".equals(status) || "WARNING".equals(status)) {
                pendingTasks.add(new PendingTask(
                        "task-" + l.getId(),
                        l.getLivestockCode() + " " + buildTaskTitle(health),
                        buildTaskSubtitle(health),
                        buildTaskRoute(health, l.getId()),
                        status
                ));
            }
        }

        RanchOverviewResponse response = new RanchOverviewResponse(
                overallStats,
                sceneSummary,
                pendingTasks,
                fenceDataList,
                markers,
                alertDataList,
                fenceAlertSummary,
                healthAlertSummary,
                fenceZoneRepository.findByFarmId(farmId).stream().map(FenceZoneData::from).toList()
        );

        try {
            redisCacheService.set(cacheKey, objectMapper.writeValueAsString(response),
                    Duration.ofSeconds(10));
        } catch (Exception ignored) {
            // Cache write failure is non-critical
        }

        return response;
    }

    /**
     * Location breakdown of the farm's livestock. Keeps the legacy inFenceRate
     * semantics (null = N/A; no active fences = 1.0) and adds the absolute
     * counts the fence tab needs to reconcile against totalLivestock:
     * total = insideUnion + outsideFenceCount + noGpsCount.
     */
    private LocationBreakdown calculateLocationBreakdown(List<Livestock> livestockList, List<Fence> fences) {
        List<Fence> activeFences = fences.stream().filter(Fence::isActive).toList();

        long withGps = livestockList.stream()
                .filter(fenceLivestockCounter::hasGpsFix)
                .count();
        long insideUnion = activeFences.isEmpty() ? 0 : livestockList.stream()
                .filter(fenceLivestockCounter::hasGpsFix)
                .filter(l -> {
                    GpsCoordinate pos = new GpsCoordinate(l.getLastLatitude(), l.getLastLongitude());
                    return activeFences.stream().anyMatch(f -> f.contains(pos));
                })
                .count();

        Double inFenceRate;
        if (livestockList.isEmpty() || withGps == 0) {
            inFenceRate = null; // N/A
        } else if (activeFences.isEmpty()) {
            inFenceRate = 1.0; // no fences = legacy "all inside"
        } else {
            inFenceRate = (double) insideUnion / withGps;
        }

        return new LocationBreakdown(
                inFenceRate,
                (int) (livestockList.size() - withGps),
                (int) (withGps - insideUnion));
    }

    private record LocationBreakdown(Double inFenceRate, int noGpsCount, int outsideFenceCount) {}

    /**
     * Build HealthOverview from data already loaded by getOverview(), avoiding the
     * duplicate snapshot/livestock/alert queries that getHealthOverview() would issue.
     * Semantics mirror HealthQueryPortAdapter.getHealthOverview().
     */
    private HealthOverview buildHealthOverview(
            List<Livestock> livestockList,
            List<LivestockHealthState> healthStates,
            List<Alert> activeAlerts) {
        Set<Long> activeLivestockIds = livestockList.stream()
                .map(Livestock::getId)
                .collect(Collectors.toSet());
        int total = activeLivestockIds.size();

        List<LivestockHealthState> active = healthStates.stream()
                .filter(h -> activeLivestockIds.contains(h.livestockId()))
                .toList();

        long healthyCount = active.stream()
                .filter(h -> "NORMAL".equals(h.tempStatus()) && "NORMAL".equals(h.motilityStatus()))
                .count();
        Double healthyRate = total > 0 ? (double) healthyCount / total : null;

        int criticalCount = (int) active.stream()
                .filter(h -> "CRITICAL".equals(h.tempStatus()))
                .count();
        int feverAbnormal = (int) active.stream()
                .filter(h -> "FEVER".equals(h.tempStatus()) || "CRITICAL".equals(h.tempStatus()))
                .count();
        int digestiveAbnormal = (int) active.stream()
                .filter(h -> "ABNORMAL".equals(h.motilityStatus()))
                .count();
        int digestiveWatch = (int) active.stream()
                .filter(h -> "LOW".equals(h.motilityStatus()))
                .count();
        int estrusHighScore = (int) active.stream()
                .filter(h -> h.estrusScore() >= 70)
                .count();
        // NIX-389 calving scene bands over the current snapshot score
        // (mirrors HealthQueryPortAdapter.getHealthOverview): >= 70 alert
        // level, 50-69 watch level. A null score (never assessed / released)
        // counts nowhere — a livestock without a snapshot row never enters
        // the health states list in the first place.
        int calvingHighRisk = (int) active.stream()
                .filter(h -> h.calvingRiskScore() != null && h.calvingRiskScore() >= CALVING_WARNING_SCORE)
                .count();
        int calvingWatch = (int) active.stream()
                .filter(h -> h.calvingRiskScore() != null
                        && h.calvingRiskScore() >= CALVING_WATCH_SCORE
                        && h.calvingRiskScore() < CALVING_WARNING_SCORE)
                .count();
        double epidemicAbnormalRate = total > 0
                ? (double) active.stream()
                        .filter(h -> !"NORMAL".equals(h.tempStatus())
                                || !"NORMAL".equals(h.motilityStatus()))
                        .count() / total
                : 0.0;

        return new HealthOverview(
                total,
                healthyRate != null ? Math.round(healthyRate * 1000.0) / 1000.0 : null,
                activeAlerts.size(),
                criticalCount,
                feverAbnormal, criticalCount,
                digestiveAbnormal, digestiveWatch,
                estrusHighScore,
                Math.round(epidemicAbnormalRate * 1000.0) / 1000.0,
                calvingHighRisk, calvingWatch
        );
    }

    /**
     * NIX-389 three-state gating for the six health tiles, in the fixed
     * fever/digestive/estrus/epidemic/ai/calving order:
     * <ul>
     *   <li>OPEN — the tenant's feature gate for the scene is unlocked;</li>
     *   <li>LOCKED — gate locked and the platform policy is SHOW_LOCKED
     *       (client renders the tile with a lock affordance);</li>
     *   <li>HIDDEN — gate locked and the platform policy is HIDE (client
     *       drops the tile).</li>
     * </ul>
     *
     * <p>Scene counts are shipped for every state, HIDDEN included. The
     * overview numbers are farm-level aggregates only — no per-animal
     * identity, detail or position reaches the client here, so hiding the
     * tile costs nothing in confidentiality while keeping the payload shape
     * stable for the client to toggle.</p>
     */
    private SceneSummaryGating buildSceneGating() {
        String policy = lockedTilePolicyPort.getLockedTilePolicy();
        boolean hideLocked = "HIDE".equals(policy);
        String fever = gateState(SCENE_GATE_KEYS.get(0), hideLocked);
        String digestive = gateState(SCENE_GATE_KEYS.get(1), hideLocked);
        String estrus = gateState(SCENE_GATE_KEYS.get(2), hideLocked);
        String epidemic = gateState(SCENE_GATE_KEYS.get(3), hideLocked);
        String ai = gateState(SCENE_GATE_KEYS.get(4), hideLocked);
        String calving = gateState(SCENE_GATE_KEYS.get(5), hideLocked);
        return new SceneSummaryGating(fever, digestive, estrus, epidemic, ai, calving);
    }

    /** Three-state verdict for one scene (see {@link #buildSceneGating()}). */
    private String gateState(String featureKey, boolean hideLocked) {
        if (!sceneGatePort.isLocked(featureKey)) {
            return "OPEN";
        }
        return hideLocked ? "HIDDEN" : "LOCKED";
    }

    private Map<String, Integer> buildFenceAlertSummary(List<Alert> alerts) {
        Map<String, Integer> summary = new java.util.LinkedHashMap<>();
        summary.put("FENCE_BREACH", 0);
        summary.put("FENCE_APPROACH", 0);
        summary.put("ZONE_APPROACH", 0);
        for (Alert alert : alerts) {
            if (alert.getStatus() != AlertStatus.ACTIVE) continue;
            String type = alert.getType().name();
            if (summary.containsKey(type)) {
                summary.merge(type, 1, Integer::sum);
            }
        }
        return summary;
    }

    private Map<String, Integer> buildHealthAlertSummary(List<Alert> alerts) {
        Map<String, Integer> summary = new java.util.LinkedHashMap<>();
        summary.put("TEMPERATURE_ABNORMAL", 0);
        summary.put("DIGESTIVE_ABNORMAL", 0);
        summary.put("ESTRUS", 0);
        summary.put("EPIDEMIC", 0);
        summary.put("CALVING_WARNING", 0);
        for (Alert alert : alerts) {
            if (alert.getStatus() != AlertStatus.ACTIVE) continue;
            String type = alert.getType().name();
            if (summary.containsKey(type)) {
                summary.merge(type, 1, Integer::sum);
            }
        }
        return summary;
    }

    // NIX-198: the derivation rules moved to HealthStatusDeriver (shared
    // with the livestock detail and list surfaces — the static health_status
    // column has no business writer and reported HEALTHY forever).

    private String deriveHealthStatus(LivestockHealthState health) {
        return HealthStatusDeriver.deriveHealthStatus(health);
    }

    private String derivePrimaryAlert(LivestockHealthState health) {
        return HealthStatusDeriver.derivePrimaryAlert(health);
    }

    private String buildTaskTitle(LivestockHealthState health) {
        if ("CRITICAL".equals(health.tempStatus()) || "FEVER".equals(health.tempStatus())) return "发热预警";
        if ("ABNORMAL".equals(health.motilityStatus())) return "消化异常";
        if (health.estrusScore() >= 70) return "发情高分";
        if (health.calvingRiskScore() != null && health.calvingRiskScore() >= CALVING_WARNING_SCORE) return "临产预警";
        return "异常";
    }

    private String buildTaskSubtitle(LivestockHealthState health) {
        if ("CRITICAL".equals(health.tempStatus()) || "FEVER".equals(health.tempStatus())) return "体温异常需关注";
        if ("ABNORMAL".equals(health.motilityStatus())) return "蠕动异常需观察";
        if (health.estrusScore() >= 70) return "发情评分 " + health.estrusScore();
        if (health.calvingRiskScore() != null && health.calvingRiskScore() >= CALVING_WARNING_SCORE) return "临产风险 " + health.calvingRiskScore();
        return "";
    }

    private String buildTaskRoute(LivestockHealthState health, Long livestockId) {
        if ("CRITICAL".equals(health.tempStatus()) || "FEVER".equals(health.tempStatus())) return "/twin/fever/" + livestockId;
        if ("ABNORMAL".equals(health.motilityStatus())) return "/twin/digestive/" + livestockId;
        if (health.estrusScore() >= 70) return "/twin/estrus/" + livestockId;
        // No dedicated calving detail page yet: same empty route as the fallback below.
        if (health.calvingRiskScore() != null && health.calvingRiskScore() >= CALVING_WARNING_SCORE) return "";
        return "";
    }
}
