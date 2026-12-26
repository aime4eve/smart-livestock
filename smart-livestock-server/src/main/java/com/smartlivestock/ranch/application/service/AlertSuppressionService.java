package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.application.fence.FenceAlertKeys;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertSuppression;
import com.smartlivestock.ranch.domain.model.AlertSuppressionScope;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.repository.AlertSuppressionRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/**
 * "Dismiss = silence until the condition clears" (alert-count-unification
 * spec §2.2). Three responsibilities:
 * <ul>
 *   <li><b>register</b> — called by the dismiss entry: upserts one ACTIVE
 *       suppression for the dismissed row's scope (never stacks; the active
 *       unique index + upsert keep one row per scope).</li>
 *   <li><b>should-suppress</b> — consulted by the creation paths before a
 *       new alert row is written. Suppression silences repeats and
 *       regressions, never escalations (spec §2.2 rule 3).</li>
 *   <li><b>clear</b> — thin wrappers over the repository clears with the
 *       clock supplied here and the reason supplied by the caller (Task 4).</li>
 * </ul>
 * Fence scene keys: every row of a zone fence shares the fixed {@code ZONE}
 * scene; boundary-fence rows split by message-key base name (escape,
 * siteTransfer, crossSite, unassignedOutside, boundaryApproach); legacy
 * engine rows (no phase) always key by the message-key base name. A missing
 * message key falls back to {@code UNKNOWN} so a dismiss can never fail.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlertSuppressionService {

    /** Fixed scene key for zone (non-boundary) fence rows. */
    private static final String ZONE_SCENE = "ZONE";
    /** Fallback scene when the message key is missing — never fail the dismiss. */
    private static final String UNKNOWN_SCENE = "UNKNOWN";
    /** Fence.fenceType value marking a boundary fence. */
    private static final String FENCE_TYPE_BOUNDARY = "boundary";

    /** Phase rank for legacy approach rows, which carry no phase column. */
    private static final int LEGACY_APPROACH_RANK = FenceState.APPROACHING.ordinal();
    /** Phase rank for legacy breach rows, which carry no phase column. */
    private static final int LEGACY_BREACH_RANK = FenceState.FAR.ordinal();

    // ── Clear reasons (alert_suppressions.cleared_reason, width 30) ──

    public static final String REASON_FENCE_BACK_TO_SAFE = "FENCE_BACK_TO_SAFE";
    public static final String REASON_FENCE_CHANGED = "FENCE_CHANGED";
    public static final String REASON_LIVESTOCK_SITE_CHANGED = "LIVESTOCK_SITE_CHANGED";
    public static final String REASON_DEVICE_RECOVERED = "DEVICE_RECOVERED";
    public static final String REASON_DEVICE_REMOVED = "DEVICE_REMOVED";
    public static final String REASON_BATTERY_RECOVERED = "BATTERY_RECOVERED";
    public static final String REASON_TAMPER_CLEARED = "TAMPER_CLEARED";
    public static final String REASON_CLOCK_SYNCED = "CLOCK_SYNCED";
    public static final String REASON_LINK_STABLE = "LINK_STABLE";

    private final AlertSuppressionRepository suppressionRepository;
    private final FenceRepository fenceRepository;
    private final Clock clock;

    // ── Register on dismiss ──────────────────────────────────────────────

    /**
     * Registers one ACTIVE suppression for the dismissed alert row (upsert —
     * an existing ACTIVE row of the same scope is refreshed, never stacked).
     * Device rows use the device scope; a NEEDS_ON_SITE device row uses the
     * separate needs-on-site scope and records {@code suppressedAlertId} so
     * ranch-side counts can exclude the row. Fence rows use the fence scope;
     * rows without usable locators (fence id missing) or non-fence/non-device
     * types (health, presence) are not registered — the dismiss stays
     * successful either way.
     */
    @Transactional
    public void register(Alert dismissed, Long userId) {
        AlertType type = dismissed.getType();
        if (type == null) {
            return;
        }
        if (dismissed.getDeviceId() != null
                && DeviceAlertLifecycleService.DEVICE_ALERT_TYPES.contains(type)) {
            registerDeviceScope(dismissed, userId);
            return;
        }
        boolean fenceAlertType = type == AlertType.FENCE_APPROACH
                || type == AlertType.FENCE_BREACH
                || type == AlertType.ZONE_APPROACH;
        if (fenceAlertType && dismissed.getLivestockId() != null && dismissed.getFenceId() != null) {
            registerFenceScope(dismissed, userId);
        }
        // Everything else (health, presence, fence row without locators):
        // keep the legacy dismiss behaviour — no suppression to register.
    }

    private void registerDeviceScope(Alert dismissed, Long userId) {
        Long deviceId = dismissed.getDeviceId();
        AlertSuppressionScope scope;
        Long suppressedAlertId = null;
        if (dismissed.getStatus() == AlertStatus.NEEDS_ON_SITE) {
            // The aging state silences separately from DEVICE_OFFLINE so the
            // 7-day escalation is never suppressed by the active-row dismiss.
            scope = AlertSuppressionScope.needsOnSite(deviceId);
            suppressedAlertId = dismissed.getId();
        } else {
            scope = AlertSuppressionScope.device(deviceId, dismissed.getType());
        }
        AlertSuppression suppression = new AlertSuppression(
                dismissed.getFarmId(), dismissed.getType(),
                dismissed.getLivestockId(), dismissed.getFenceId(), deviceId,
                scope.getScene(), scope.getScopeKey(),
                0, dismissed.getSeverity(), suppressedAlertId, userId, clock.instant());
        suppressionRepository.upsert(suppression);
    }

    private void registerFenceScope(Alert dismissed, Long userId) {
        Long livestockId = dismissed.getLivestockId();
        Long fenceId = dismissed.getFenceId();
        Fence fence = fenceRepository.findById(fenceId).orElse(null);
        if (fence == null) {
            // Deleted fence (no FK on purpose): fall back to the message key
            // to tell boundary from zone — the dismiss must not fail.
            log.warn("Registering suppression for missing fence {} (messageKey={})",
                    fenceId, dismissed.getMessageKey());
        }
        String scene = registerScene(dismissed, fence);
        int rank = fencePhaseRank(dismissed);
        AlertSuppressionScope scope = AlertSuppressionScope.fence(livestockId, fenceId, scene);
        AlertSuppression suppression = new AlertSuppression(
                dismissed.getFarmId(), dismissed.getType(), livestockId, fenceId,
                dismissed.getDeviceId(), scope.getScene(), scope.getScopeKey(),
                rank, dismissed.getSeverity(), null, userId, clock.instant());
        suppressionRepository.upsert(suppression);
    }

    /**
     * Scene key of the dismissed fence row. Legacy engine rows (no phase)
     * always key by the message-key base name regardless of the fence type;
     * rows with a phase use the zone/boundary split. A missing message key
     * falls back to {@code UNKNOWN} — the dismiss can never fail.
     */
    private String registerScene(Alert dismissed, Fence fence) {
        String messageKey = dismissed.getMessageKey();
        if (dismissed.getPhase() == null || dismissed.getPhase().isBlank()) {
            return normalizeScene(FenceAlertKeys.baseKey(messageKey));
        }
        return fenceSceneKey(messageKey, fence);
    }

    // ── Pre-creation checks (creation paths, Task 3) ─────────────────────

    /**
     * Three-level engine check: zone vs boundary is read off the fence's
     * {@code fenceType}, the scene from the message-key base, the phase rank
     * from the episode's phase.
     */
    public boolean shouldSuppressFenceEpisode(Long farmId, Long livestockId, Fence fence,
                                              FenceState phase, String messageKey,
                                              Severity severity) {
        if (fence == null || fence.getId() == null || phase == null) {
            // No usable locator: never suppress (prefer an extra alert over a
            // swallowed one).
            return false;
        }
        String scene = fenceSceneKey(messageKey, fence);
        return shouldSuppressFence(livestockId, fence.getId(), scene,
                AlertSuppressionScope.phaseRank(phase), severity);
    }

    /**
     * Legacy engine check: legacy rows carry no phase, so the scene is the
     * message-key base name and the rank comes from the alert type
     * (approach 1, breach 3).
     */
    public boolean shouldSuppressLegacyFenceAlert(Long farmId, Long livestockId, Fence fence,
                                                  AlertType type, String messageKey,
                                                  Severity severity) {
        if (fence == null || fence.getId() == null) {
            return false;
        }
        String scene = normalizeScene(FenceAlertKeys.baseKey(messageKey));
        return shouldSuppressFence(livestockId, fence.getId(), scene,
                legacyRank(type), severity);
    }

    /** Device alert: one active suppression on (device, type) silences the repeat. */
    public boolean shouldSuppressDeviceAlert(Long farmId, Long deviceId, AlertType type) {
        AlertSuppressionScope scope = AlertSuppressionScope.device(deviceId, type);
        return suppressionRepository.findActive(farmId, scope.getScopeKey()).isPresent();
    }

    /** Offline escalation: an active needs-on-site suppression silences the re-escalation. */
    public boolean shouldSuppressNeedsOnSite(Long farmId, Long deviceId) {
        AlertSuppressionScope scope = AlertSuppressionScope.needsOnSite(deviceId);
        return suppressionRepository.findActive(farmId, scope.getScopeKey()).isPresent();
    }

    /**
     * Fence decision matrix (spec §2.2, plan Task 2). Let S be every ACTIVE
     * suppression of the livestock on the fence; the candidate row has phase
     * rank p, severity s, scene c:
     * <ol>
     *   <li>S empty → create.</li>
     *   <li>S has scene c: suppress when p is not above that scene's max rank
     *       AND s is not above its max severity (repeat); otherwise create
     *       (escalation — rank or severity moved up).</li>
     *   <li>S has no scene c: suppress when p is strictly below S's max rank
     *       AND s is not above S's max severity (regression); otherwise
     *       create (different scene).</li>
     * </ol>
     */
    private boolean shouldSuppressFence(Long livestockId, Long fenceId, String scene,
                                        int rank, Severity severity) {
        List<AlertSuppression> active =
                suppressionRepository.findActiveByLivestockAndFence(livestockId, fenceId);
        if (active.isEmpty()) {
            return false;
        }
        int severityOrd = severity.ordinal();
        if (active.stream().anyMatch(s -> scene.equals(s.getScene()))) {
            List<AlertSuppression> sameScene = active.stream()
                    .filter(s -> scene.equals(s.getScene()))
                    .toList();
            int sceneMaxRank = sameScene.stream()
                    .mapToInt(AlertSuppression::getSuppressedPhaseRank)
                    .max().orElse(0);
            int sceneMaxSeverity = sameScene.stream()
                    .mapToInt(s -> s.getSuppressedSeverity().ordinal())
                    .max().orElse(0);
            // Repeat → suppress; rank or severity escalation → create.
            return rank <= sceneMaxRank && severityOrd <= sceneMaxSeverity;
        }
        int maxRank = active.stream()
                .mapToInt(AlertSuppression::getSuppressedPhaseRank)
                .max().orElse(0);
        int maxSeverity = active.stream()
                .mapToInt(s -> s.getSuppressedSeverity().ordinal())
                .max().orElse(0);
        // Strict regression → suppress; different scene at/above the level → create.
        return rank < maxRank && severityOrd <= maxSeverity;
    }

    // ── Clears (Task 4 callers) ──────────────────────────────────────────

    /** Fence back to SAFE: clear the livestock's suppressions on that fence (all scenes). */
    public int clearFenceScopes(Long livestockId, Long fenceId, String reason) {
        return suppressionRepository.clearByLivestockAndFence(livestockId, fenceId, reason, clock.instant());
    }

    /** Fence geometry/status change: clear every suppression of the fence. */
    public int clearFenceScopes(Long fenceId, String reason) {
        return suppressionRepository.clearByFence(fenceId, reason, clock.instant());
    }

    /** Livestock moved to another site: clear its suppressions across all fences. */
    public int clearLivestockFenceScopes(Long livestockId, String reason) {
        return suppressionRepository.clearByLivestock(livestockId, reason, clock.instant());
    }

    /** Device condition recovered / device removed: clear the type's device scope. */
    public int clearDeviceScopes(Long deviceId, AlertType type, String reason) {
        return suppressionRepository.clearByDeviceAndType(deviceId, type, reason, clock.instant());
    }

    // ── Scene / rank resolution ──────────────────────────────────────────

    /**
     * Scene key of a fence alert. Zone fences share the fixed {@code ZONE}
     * scene; boundary fences key by the message-key base name. A missing
     * fence object falls back to the message key (aggregate keys only exist
     * on boundary fences); a missing message key falls back to
     * {@code UNKNOWN} — registration and checks stay consistent and the
     * dismiss can never fail.
     */
    private String fenceSceneKey(String messageKey, Fence fence) {
        boolean boundary = fence != null
                ? FENCE_TYPE_BOUNDARY.equals(fence.getFenceType())
                : FenceAlertKeys.isAggregate(messageKey);
        if (!boundary) {
            return ZONE_SCENE;
        }
        return normalizeScene(FenceAlertKeys.baseKey(messageKey));
    }

    /**
     * Phase rank of a fence row. Rows with a phase (three-level engine, zone
     * and boundary alike) rank by the phase; legacy rows rank by type
     * (approach 1, breach 3). An unparseable phase string falls back to the
     * type-based rank instead of failing the dismiss.
     */
    private int fencePhaseRank(Alert dismissed) {
        String phase = dismissed.getPhase();
        if (phase != null && !phase.isBlank()) {
            try {
                return AlertSuppressionScope.phaseRank(phase);
            } catch (IllegalArgumentException e) {
                log.warn("Unparseable phase '{}' on alert {} — falling back to type rank",
                        phase, dismissed.getId());
            }
        }
        return legacyRank(dismissed.getType());
    }

    private static int legacyRank(AlertType type) {
        return type == AlertType.FENCE_BREACH ? LEGACY_BREACH_RANK : LEGACY_APPROACH_RANK;
    }

    private static String normalizeScene(String scene) {
        return scene == null || scene.isBlank() ? UNKNOWN_SCENE : scene;
    }
}
