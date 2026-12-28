package com.smartlivestock.ranch.application.fence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.quality.DeviceQualityProvider;
import com.smartlivestock.ranch.application.quality.QualityEstimate;
import com.smartlivestock.ranch.application.service.AlertSuppressionService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.model.Site;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.SiteAdjacencyRepository;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
import com.smartlivestock.ranch.domain.service.FenceStateClassifier;
import com.smartlivestock.ranch.domain.service.FenceStateMachine;
import com.smartlivestock.ranch.domain.service.SignedDistanceService;
import com.smartlivestock.ranch.domain.service.SmallFenceEvaluator;
import com.smartlivestock.shared.domain.MovementPhysics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Issue #78 three-level fence engine (P2-T9). Per fix it evaluates
 * {@code §4.5.5}'s fence set: the home site boundary, the home site zones and
 * the other sites' boundaries (cross-site attribution). State is stateless —
 * the previous state is derived from the previous credible position (§4.9) —
 * so consumer restart and MQ redelivery are safe.
 *
 * <p>Issue #140: a zone fence's exit episodes (JUST_LEFT / FAR) additionally
 * require location evidence — the animal must have actually entered the
 * fence's current outline (see {@link FenceEntryEvidenceService}). Opens and
 * holds without evidence are dropped; boundary aggregates, APPROACHING rows,
 * {@code alertOnExit=false} zones and dismiss/resolve paths never consult
 * the gate.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ThreeLevelFenceAlertEngine implements FenceAlertEngine {

    static final Duration ASSOCIATION_WINDOW = Duration.ofDays(7);

    /**
     * 〔#141 N1〕frame-quality gate: hdop above this (or fewer satellites
     * than {@link #FRAME_MIN_SATELLITES}) never evaluates fences. The issue
     * #140 entry-evidence service reads the same thresholds for its history
     * filter — one caliber for both consumers.
     */
    static final double FRAME_MAX_HDOP = 5.0;
    static final int FRAME_MIN_SATELLITES = 4;

    private final FenceRepository fenceRepository;
    private final SiteRepository siteRepository;
    private final SiteAdjacencyRepository siteAdjacencyRepository;
    private final AlertRepository alertRepository;
    private final SignedDistanceService signedDistanceService;
    private final FenceStateClassifier classifier;
    private final FenceStateMachine stateMachine;
    private final FenceEvaluationGate gate;
    private final FenceAssociationService associationService;
    private final com.smartlivestock.ranch.domain.repository.FenceLivestockAssociationRepository
            fenceLivestockAssociationRepository;
    private final FenceAggregationService aggregationService;
    private final FenceAlertLifecycleService lifecycleService;
    private final DeviceQualityProvider qualityProvider;
    private final ObjectMapper objectMapper;
    /** Dismiss = silence (spec §2.2): consulted before every episode write. */
    private final AlertSuppressionService suppressionService;
    /** Issue #140: zone-exit opens and holds need location evidence. */
    private final FenceEntryEvidenceService entryEvidenceService;

    @Override
    public String mode() {
        return "THREE_LEVEL";
    }

    @Override
    public void onFix(FenceAlertContext context) {
        if (skipPoorGeometryFrame(context)) {
            return;
        }
        FenceEvaluationMode mode = gate.decide(context.from(), context.to(),
                context.trusted(), context.continuous(), context.hasPrevious(), context.elapsed());
        switch (mode) {
            case NORMAL -> applyFix(context);
            case LONG_GAP -> rebaseline(context, true);
            case RECOVERY -> rebaseline(context, false);
            case FIRST_FIX, SKIP -> {
                // First fix only establishes association (stateless: nothing to write).
            }
        }
    }

    @Override
    public void onRebaseline(FenceAlertContext context) {
        if (skipPoorGeometryFrame(context)) {
            return;
        }
        FenceEvaluationMode mode = gate.decide(context.from(), context.to(),
                context.trusted(), context.continuous(), context.hasPrevious(), context.elapsed());
        switch (mode) {
            case LONG_GAP -> rebaseline(context, true);
            case RECOVERY -> rebaseline(context, false);
            case NORMAL -> applyFix(context);
            case FIRST_FIX, SKIP -> {
                // Nothing to re-establish.
            }
        }
    }

    /**
     * 〔#141 N1/P3〕frame-quality gate, shared by both engine entries: a fix
     * with poor GNSS geometry (hdop &gt; 5 or satelliteCount &lt; 4) never
     * evaluates fences and never re-baselines. Per the P3 ruling the frame's
     * state-machine behaviour is untouched — movementState / driftStreak /
     * lastFix stay the consumer's business — only fence evaluation is skipped.
     * Null indicators (legacy firmware) mean "unknown", never "bad": no gate.
     */
    private boolean skipPoorGeometryFrame(FenceAlertContext context) {
        boolean poor = context.hdop() != null && context.hdop().doubleValue() > FRAME_MAX_HDOP
                || context.satelliteCount() != null && context.satelliteCount() < FRAME_MIN_SATELLITES;
        if (poor) {
            log.info("audit.gps.frameGate livestock={} hdop={} satellites={} result=SKIPPED",
                    context.livestock().getId(), context.hdop(), context.satelliteCount());
        }
        return poor;
    }

    // ── normal fix ───────────────────────────────────────────────────────

    private void applyFix(FenceAlertContext context) {
        Fences fences = loadFences(context);
        Set<Long> associated = associate(context, fences);
        for (Fence fence : fences.evaluable()) {
            if (associated.contains(fence.getId())) {
                advanceFence(context, fence);
            }
        }
        applyAggregate(context, fences, false);
    }

    private void advanceFence(FenceAlertContext context, Fence fence) {
        boolean boundary = isBoundary(fence);
        FenceState from = stateAt(fence, context.previous());
        FenceState to = stateAt(fence, context.position());
        if (from == null || to == null) {
            return;
        }
        // Boundary fences keep the pre-grading predicate: their outside rows
        // are owned by applyAggregate (review H3/R1). Zone fences use the
        // graded predicate (exit-alert grading design §3.0).
        boolean confirmed = boundary
                ? exitConfirmed(context, fence, from, to)
                : zoneExitConfirmed(context, fence, from, to);
        if (!confirmed) {
            holdZoneExit(context, fence, boundary, to);
            return;
        }
        FenceStateMachine.Decision decision = stateMachine.decide(
                from, to, boundary, fence.isAlertOnExit());
        if (!decision.toResolve().isEmpty()) {
            lifecycleService.resolvePhases(
                    context.livestock().getId(), fence.getId(), decision.toResolve());
        }
        if (to == FenceState.SAFE) {
            // Task 4 (spec §2.2): only the return to SAFE clears the episode's
            // suppressions, all scenes at once. Falling back to APPROACHING
            // clears nothing and re-opens nothing (spec M2).
            suppressionService.clearFenceScopes(context.livestock().getId(), fence.getId(),
                    AlertSuppressionService.REASON_FENCE_BACK_TO_SAFE);
        }
        if (boundary && to != FenceState.APPROACHING
                && !decision.toResolve().contains(FenceState.APPROACHING)) {
            // Issue #132: decide() only reports the from-phase, so a boundary
            // NORMAL fix that leaves the approach band (typically FAR -> SAFE
            // on return) must retire the stale boundaryApproaching row here —
            // same semantics as the rebaseline branch below.
            lifecycleService.resolvePhases(context.livestock().getId(), fence.getId(),
                    List.of(FenceState.APPROACHING));
        }
        for (FenceState phase : decision.toCreate()) {
            createEpisode(context, fence, phase, messageKey(fence, phase),
                    zoneType(), Severity.WARNING);
        }
        if (from == to && to != FenceState.SAFE && decision.toCreate().isEmpty()) {
            if (!openPersistentOutsideEpisode(context, fence, to)) {
                // No open episode while the state holds: re-create the
                // dismissed one — unless the farm's suppression still covers
                // this phase/severity (dismiss = silence until the condition
                // clears, spec §2.2); escalation still creates.
                recreateIfDismissed(context, fence, to);
            }
        }
    }

    /**
     * A held zone exit must not orphan the fence: without a fresh association
     * row the following fixes fall out of the association window (both the
     * previous and the current credible fix are outside) and the exit episode
     * can never open — gap B2. The upsert refreshes the 7-day window on every
     * held attempt; the table stays bounded by the (fence, livestock) unique
     * key (design §3.2). Holds need the same location evidence as opens
     * (issue #140): without it no association row is written.
     */
    private void holdZoneExit(FenceAlertContext context, Fence fence,
                              boolean boundary, FenceState to) {
        if (boundary || !fence.isAlertOnExit()
                || (to != FenceState.JUST_LEFT && to != FenceState.FAR)) {
            return;
        }
        FenceEntryEvidenceService.Evidence evidence =
                entryEvidenceService.evaluate(context, fence);
        log.info("audit.fence.zoneExitEvidence livestock={} fence={} phase={} path=HOLD result={} source={}",
                context.livestock().getId(), fence.getId(), to.name(),
                evidence == FenceEntryEvidenceService.Evidence.NONE ? "DENIED" : "GRANTED",
                evidence.name());
        if (evidence == FenceEntryEvidenceService.Evidence.NONE) {
            return;
        }
        fenceLivestockAssociationRepository.upsertExitHeld(
                fence.getFarmId(), fence.getId(), context.livestock().getId());
    }

    /**
     * Design §3.1: on a zone fence, a confirmed persistent-outside fix
     * (from == to) with no active phase row opens the episode — this is the
     * "second consecutive outside frame" confirmation. Phase-level check on
     * purpose: a coexisting {@code .rebased} variant row must not read as
     * "no row" (review M1). A {@code true} return only means the open was
     * attempted — whether a row is created is decided by the evidence gate
     * inside {@link #createEpisode} (issue #140).
     */
    private boolean openPersistentOutsideEpisode(
            FenceAlertContext context, Fence fence, FenceState phase) {
        if (phase != FenceState.JUST_LEFT && phase != FenceState.FAR) {
            return false;
        }
        if (isBoundary(fence) || !fence.isAlertOnExit()) {
            return false;
        }
        Long livestockId = context.livestock().getId();
        boolean hasActivePhase = alertRepository
                .findByLivestockIdAndFenceId(livestockId, fence.getId()).stream()
                .anyMatch(alert -> alert.getStatus() == com.smartlivestock.ranch.domain.model.AlertStatus.ACTIVE
                        && phase.name().equals(alert.getPhase()));
        if (hasActivePhase) {
            return false;
        }
        createEpisode(context, fence, phase, messageKey(fence, phase),
                zoneType(), Severity.WARNING);
        return true;
    }

    private void recreateIfDismissed(FenceAlertContext context, Fence fence, FenceState phase) {
        if (isBoundary(fence) && phase != FenceState.APPROACHING) {
            // Boundary JUST_LEFT/FAR are aggregate rows owned by applyAggregate;
            // re-creating them here produced a ghost boundaryApproach row (N1).
            return;
        }
        // Pre-check before the history lookup: a suppressed phase is never
        // re-created, so the latest-row query below would be wasted work.
        if (suppressionService.shouldSuppressFenceEpisode(context.farmId(),
                context.livestock().getId(), fence, phase, messageKey(fence, phase),
                Severity.WARNING)) {
            return;
        }
        Alert latest = alertRepository
                .findByLivestockIdAndFenceId(context.livestock().getId(), fence.getId()).stream()
                .filter(alert -> phase.name().equals(alert.getPhase()))
                .max(java.util.Comparator.comparing(Alert::getCreatedAt,
                        java.util.Comparator.nullsLast(Instant::compareTo))
                        .thenComparing(Alert::getId, java.util.Comparator.nullsLast(Long::compareTo)))
                .orElse(null);
        if (latest != null && latest.getStatus() == com.smartlivestock.ranch.domain.model.AlertStatus.DISMISSED) {
            createEpisode(context, fence, phase, messageKey(fence, phase),
                    zoneType(), Severity.WARNING);
        }
    }

    // ── rebaseline ───────────────────────────────────────────────────────

    /**
     * Long gap ({@code rebased=true}) or a drift/transport recovery frame
     * ({@code rebased=false}). Outside, the current phase is persisted; a long
     * gap labels it {@code .rebased}, a recovery frame keeps the normal key
     * (spec §4.8 R3/R9). Inside, no-longer-valid exits are resolved.
     */
    private void rebaseline(FenceAlertContext context, boolean rebased) {
        Fences fences = loadFences(context);
        Set<Long> associated = associate(context, fences);
        for (Fence fence : fences.evaluable()) {
            if (!associated.contains(fence.getId())) {
                continue;
            }
            FenceState to = stateAt(fence, context.position());
            if (to == null) {
                continue;
            }
            if (isBoundary(fence)) {
                // Boundary exits surface through the aggregate decision; a
                // stale boundary APPROACHING is no longer valid on rebaseline.
                if (to != FenceState.APPROACHING) {
                    lifecycleService.resolvePhases(context.livestock().getId(), fence.getId(),
                            List.of(FenceState.APPROACHING));
                    if (to == FenceState.SAFE) {
                        // Task 4: rebaseline landing SAFE counts as back-to-safe;
                        // suppressions (incl. the aggregate scenes that live on
                        // the home boundary) clear with the resolved rows.
                        suppressionService.clearFenceScopes(context.livestock().getId(), fence.getId(),
                                AlertSuppressionService.REASON_FENCE_BACK_TO_SAFE);
                    }
                }
                continue;
            }
            if (to == FenceState.JUST_LEFT || to == FenceState.FAR) {
                if (fence.isAlertOnExit()) {
                    String key = FenceAlertKeys.withRebased(messageKey(fence, to), rebased);
                    lifecycleService.resolveEpisode(context.livestock().getId(), fence.getId(),
                            to, FenceAlertKeys.withRebased(messageKey(fence, to), !rebased));
                    lifecycleService.resolvePhases(context.livestock().getId(), fence.getId(),
                            List.of(opposite(to)));
                    createEpisode(context, fence, to, key,
                            zoneType(), Severity.WARNING);
                }
            } else {
                lifecycleService.resolvePhases(context.livestock().getId(), fence.getId(),
                        List.of(FenceState.JUST_LEFT, FenceState.FAR));
                if (to == FenceState.SAFE) {
                    // Zone rebaseline landing SAFE (the else branch also covers
                    // APPROACHING — a fallback there must NOT clear, spec M2).
                    suppressionService.clearFenceScopes(context.livestock().getId(), fence.getId(),
                            AlertSuppressionService.REASON_FENCE_BACK_TO_SAFE);
                }
            }
        }
        applyAggregate(context, fences, rebased);
    }

    // ── aggregation ──────────────────────────────────────────────────────

    private void applyAggregate(FenceAlertContext context, Fences fences, boolean rebased) {
        Long livestockId = context.livestock().getId();
        List<Fence> boundaries = fences.boundaries();
        if (boundaries.isEmpty()) {
            // No safety boundary on the farm: the §4.5.2 table does not apply (N2/R1).
            lifecycleService.resolveAggregates(livestockId, FenceAlertKeys.AGGREGATE,
                    fences.boundaryIds(), null, null, null);
            return;
        }
        Map<Long, Fence> bySite = boundaries.stream()
                .filter(fence -> fence.getSiteId() != null)
                .collect(Collectors.toMap(Fence::getSiteId, fence -> fence,
                        (first, second) -> first));
        Long homeSiteId = context.livestock().getSiteId();
        Set<Long> adjacent = homeSiteId == null
                ? Set.of()
                : siteAdjacencyRepository.findAdjacentSiteIds(context.farmId(), homeSiteId);

        FenceAggregationService.AggregateDecision decision = aggregationService.evaluate(
                homeSiteId, bySite, adjacent, context.position());
        switch (decision.scenario()) {
            case SAFE, NONE, UNASSIGNED_SITE -> lifecycleService.resolveAggregates(
                    livestockId, FenceAlertKeys.AGGREGATE, fences.boundaryIds(),
                    null, null, null);
            case SITE_TRANSFER, CROSS_SITE_ANOMALY, ESCAPE, UNASSIGNED_OUTSIDE ->
                    createAggregate(context, fences, decision, rebased);
        }
    }

    private void createAggregate(FenceAlertContext context, Fences fences,
                                 FenceAggregationService.AggregateDecision decision,
                                 boolean rebased) {
        Fence fence = fences.boundaries().stream()
                .filter(candidate -> Objects.equals(candidate.getId(), decision.fenceId()))
                .findFirst()
                .orElse(null);
        if (fence != null && decision.phase() != null
                && !exitConfirmed(context, fence,
                        stateAt(fence, context.previous()), decision.phase())) {
            return;
        }
        if (fence == null || decision.phase() == null) {
            lifecycleService.resolveAggregates(
                    context.livestock().getId(), FenceAlertKeys.AGGREGATE,
                    fences.boundaryIds(), null, null, null);
            return;
        }
        String key = FenceAlertKeys.withRebased(decision.messageKey(), rebased);
        // Keep the current episode only; everything else (other scenario, phase,
        // fence or rebased variant) on a boundary fence is auto-resolved — the
        // timeline is append-only. Zone rows never participate (review H1).
        lifecycleService.resolveAggregates(context.livestock().getId(),
                FenceAlertKeys.AGGREGATE, fences.boundaryIds(),
                fence.getId(), decision.phase(), key);
        AlertType type = typeForPhase(decision.phase());
        createEpisode(context, fence, decision.phase(), key, type, decision.severity());
    }

    // ── episode creation ─────────────────────────────────────────────────

    private void createEpisode(FenceAlertContext context, Fence fence, FenceState phase,
                               String messageKey, AlertType type, Severity severity) {
        Long livestockId = context.livestock().getId();
        if (phase == null || phase == FenceState.SAFE) {
            return;
        }
        // Issue #140 location evidence: a zone fence may open JUST_LEFT / FAR
        // only when the animal actually entered its current outline. Boundary
        // aggregates (always boundary fences) and APPROACHING rows never
        // consult the gate.
        if (!isBoundary(fence) && (phase == FenceState.JUST_LEFT || phase == FenceState.FAR)) {
            FenceEntryEvidenceService.Evidence evidence =
                    entryEvidenceService.evaluate(context, fence);
            log.info("audit.fence.zoneExitEvidence livestock={} fence={} phase={} path=CREATE result={} source={}",
                    livestockId, fence.getId(), phase.name(),
                    evidence == FenceEntryEvidenceService.Evidence.NONE ? "DENIED" : "GRANTED",
                    evidence.name());
            if (evidence == FenceEntryEvidenceService.Evidence.NONE) {
                return;
            }
        }
        // Dismiss = silence (spec §2.2): every creation path funnels through
        // here, so one check covers state transitions, persistent-outside
        // opens, dismissed re-creations, rebaseline opens and aggregate rows.
        // The service suppresses repeats and regressions only — a higher
        // phase or severity (escalation) still creates.
        if (suppressionService.shouldSuppressFenceEpisode(
                context.farmId(), livestockId, fence, phase, messageKey, severity)) {
            return;
        }
        Confidence confidence = confidence(fence, context.deviceId());
        lifecycleService.createIfAbsent(new FenceAlertLifecycleService.AlertSpec(
                context.farmId(), livestockId, fence.getId(), context.deviceId(),
                phase, messageKey, messageArgs(context, fence),
                messageKey, confidence.value(), confidence.source(),
                alertSource(context), type, severity));
    }

    // ── fence set / association ──────────────────────────────────────────

    private Fences loadFences(FenceAlertContext context) {
        Set<Long> activeSiteIds = siteRepository
                .findByFarmIdAndStatus(context.farmId(), "ACTIVE").stream()
                .map(Site::getId)
                .collect(Collectors.toSet());
        List<Fence> farmFences = fenceRepository.findByFarmId(context.farmId());
        // Aggregate reconciliation may need to clean rows of a boundary that is
        // no longer active, so keep every boundary id, not just the scoped set.
        Set<Long> boundaryIds = farmFences.stream()
                .filter(this::isBoundary)
                .map(Fence::getId)
                .collect(Collectors.toSet());
        List<Fence> scoped = farmFences.stream()
                .filter(Fence::isActive)
                .filter(fence -> fence.getSiteId() != null)
                .filter(fence -> activeSiteIds.contains(fence.getSiteId()))
                .toList();
        Long homeSiteId = context.livestock().getSiteId();
        List<Fence> boundaries = scoped.stream().filter(this::isBoundary).toList();
        Set<Long> zoneSiteIds = zoneSiteIds(context, homeSiteId, boundaries, scoped);
        List<Fence> zones = scoped.stream()
                .filter(fence -> !isBoundary(fence))
                .filter(fence -> zoneSiteIds.contains(fence.getSiteId()))
                .toList();
        List<Fence> evaluable = new ArrayList<>(zones);
        evaluable.addAll(boundaries);
        return new Fences(boundaries, boundaryIds, zones, evaluable);
    }

    /**
     * §4.5.5 (review M2): an unassigned animal is evaluated against the zones
     * of the site containing the current fix, the site containing the previous
     * fix and the site of any ACTIVE zone alert. Switching sites must not orphan
     * the zone row of the site just left.
     */
    private Set<Long> zoneSiteIds(FenceAlertContext context, Long homeSiteId,
                                  List<Fence> boundaries, List<Fence> scoped) {
        Set<Long> siteIds = new HashSet<>();
        if (homeSiteId != null) {
            siteIds.add(homeSiteId);
            return siteIds;
        }
        Long current = containingSiteId(context, boundaries);
        if (current != null) {
            siteIds.add(current);
        }
        if (context.previous() != null) {
            Long previous = containingSiteIdFor(context, boundaries, context.previous());
            if (previous != null) {
                siteIds.add(previous);
            }
        }
        Set<Long> activeZoneFenceIds = alertRepository
                .findActiveFenceAlerts(context.livestock().getId()).stream()
                .map(Alert::getFenceId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        for (Fence fence : scoped) {
            if (!isBoundary(fence) && activeZoneFenceIds.contains(fence.getId())) {
                siteIds.add(fence.getSiteId());
            }
        }
        return siteIds;
    }

    private Long containingSiteIdFor(FenceAlertContext context, List<Fence> boundaries,
                                     GpsCoordinate point) {
        Map<Long, Fence> bySite = boundaries.stream()
                .filter(fence -> fence.getSiteId() != null)
                .collect(Collectors.toMap(Fence::getSiteId, fence -> fence,
                        (first, second) -> first));
        return aggregationService.evaluate(null, bySite, Set.of(), point).targetSiteId();
    }

    private Long containingSiteId(FenceAlertContext context, List<Fence> boundaries) {
        return containingSiteIdFor(context, boundaries, context.position());
    }

    /**
     * §4.8/R2 (review M3): association = recent (7 d) FENCE_* alerts plus every
     * still-ACTIVE fence alert, so an episode older than the window can still
     * advance to FAR instead of freezing.
     */
    private Set<Long> associate(FenceAlertContext context, Fences fences) {
        Instant since = Instant.now().minus(ASSOCIATION_WINDOW);
        Set<Long> alertedFenceIds = new HashSet<>(
                alertRepository.findAssociatedFenceIds(context.livestock().getId(), since));
        // Issue #53: initialization rows written when the fence was created
        // around the animal share the same 7-day window, so they expire like
        // alert-based associations instead of fanning out forever.
        alertedFenceIds.addAll(fenceLivestockAssociationRepository
                .findFenceIdsByLivestockSince(context.livestock().getId(), since));
        return associationService.associate(context.previous(), context.position(),
                fences.evaluable(), alertedFenceIds);
    }

    // ── geometry / classification ────────────────────────────────────────

    /** Null when the fence is malformed or has no positive buffer band. */
    private FenceState stateAt(Fence fence, GpsCoordinate point) {
        if (point == null || fence.getBufferDistance() <= 0) {
            return FenceState.SAFE;
        }
        SignedDistanceService.FenceDistance distance = signedDistanceService.evaluate(fence, point);
        if (!distance.valid()) {
            log.warn("Skipping malformed fence {} during three-level evaluation", fence.getId());
            return null;
        }
        if (distance.inside() && SmallFenceEvaluator.evaluateStatic(fence).small()) {
            // §4.3: a small fence has no usable approach band; inside is SAFE.
            return FenceState.SAFE;
        }
        return classifier.classify(distance.signedDistance(), fence.getBufferDistance());
    }

    /**
     * P1.6 E-aware exit confirmation: an inside -> outside transition needs
     * both a distance beyond the device's own error envelope and a second
     * consecutive raw frame outside. A single 3 m flap or a one-frame spike
     * cannot open an exit episode on its own.
     */
    static final double MIN_EXIT_METERS = 10.0;

    /** Graded first-frame exit floor (design §3.0): excursion > max(2E, 30 m). */
    static final double GRADED_EXIT_MIN_METERS = 30.0;

    /** Graded first-frame exits need a usable fix accuracy (design §3.0). */
    static final double GRADED_ACCURACY_MAX = 100.0;

    /** 〔spec §2〕the fast path accepts interval-implied speed ≥ this. */
    static final double GRADED_MIN_SPEED_MPS = 0.3;

    /**
     * 〔spec §2〕speed evidence is only read inside a 5–30 min fix interval:
     * below 5 min GPS jitter over-states the speed, above 30 min a sparse
     * average under-states the instantaneous movement.
     */
    static final Duration SPEED_EVIDENCE_MIN_INTERVAL = Duration.ofMinutes(5);
    static final Duration SPEED_EVIDENCE_MAX_INTERVAL = Duration.ofMinutes(30);

    /**
     * 〔spec §2〕zone-threshold multiplier by GNSS geometry quality:
     * null (legacy firmware) → 1.0; ≤ 2 → 1.0; (2, 4] → 1.5; (4, 5] → 3.0.
     * hdop &gt; 5 never reaches the thresholds — the frame gate (N1) already
     * returned. Zone-only by design: the boundary/aggregate predicate keeps
     * the pre-grading threshold shape (reviews H3/R1).
     */
    static double hdopFactor(java.math.BigDecimal hdop) {
        if (hdop == null) {
            return 1.0;
        }
        double h = hdop.doubleValue();
        if (h <= 2.0) {
            return 1.0;
        }
        return h <= 4.0 ? 1.5 : 3.0;
    }

    /**
     * 〔spec §2〕interval-implied speed between the previous credible fix and
     * the current one: ≥ {@link #GRADED_MIN_SPEED_MPS} over a
     * {@link #SPEED_EVIDENCE_MIN_INTERVAL}–{@link #SPEED_EVIDENCE_MAX_INTERVAL}
     * gap. No previous fix, or an interval outside the window, is no evidence.
     */
    private boolean intervalSpeedEvidence(FenceAlertContext context) {
        if (context.previous() == null || context.previousAt() == null
                || context.recordedAt() == null) {
            return false;
        }
        Duration interval = Duration.between(context.previousAt(), context.recordedAt());
        if (interval.compareTo(SPEED_EVIDENCE_MIN_INTERVAL) < 0
                || interval.compareTo(SPEED_EVIDENCE_MAX_INTERVAL) > 0) {
            return false;
        }
        double meters = MovementPhysics.haversineMeters(
                context.previous().latitude().doubleValue(),
                context.previous().longitude().doubleValue(),
                context.position().latitude().doubleValue(),
                context.position().longitude().doubleValue());
        // Nanos, not millis, so a boundary interval never truncates to zero.
        double seconds = interval.toNanos() / 1_000_000_000.0;
        return meters / seconds >= GRADED_MIN_SPEED_MPS;
    }

    /**
     * Graded exit confirmation for <b>zone fences only</b> (design §3.0) —
     * boundary fences keep {@link #exitConfirmed}, whose behaviour the
     * aggregate path depends on (reviews H3/R1).
     *
     * <ul>
     *   <li><b>A</b> — first opening ({@code from} SAFE/APPROACHING) and
     *       <b>C</b> — persistent outside ({@code from == to}): condition (a)
     *       ({@code excursion > max(10, E, min(accuracy,100)) × hdopFactor},
     *       spec §2 / B3) is mandatory on the current frame — the old "from
     *       already outside" bypass would let a shallow persistent excursion
     *       open an episode (review B1). The second consecutive raw outside
     *       frame satisfies (b); the graded clause (deep excursion + motion
     *       evidence + quality admission) opens on the first frame instead.</li>
     *   <li><b>B</b> — state migration while already confirmed outside
     *       (JUST_LEFT→FAR): (a) is NOT re-checked; a large E must not pin the
     *       episode at JUST_LEFT (review R2).</li>
     * </ul>
     */
    private boolean zoneExitConfirmed(FenceAlertContext context, Fence fence,
                                      FenceState from, FenceState to) {
        if (to != FenceState.JUST_LEFT && to != FenceState.FAR) {
            return true;
        }
        if (context.previousRaw() == null) {
            // Legacy/test contexts; the live consumer always supplies the raw fix.
            return true;
        }
        if (from != to && (from == FenceState.JUST_LEFT || from == FenceState.FAR)) {
            return true;
        }
        SignedDistanceService.FenceDistance distance =
                signedDistanceService.evaluate(fence, context.position());
        if (!distance.valid()) {
            return false;
        }
        double excursion = Math.abs(distance.signedDistance());
        double deviceE = 0;
        QualityEstimate estimate = qualityProvider.estimate(context.deviceId());
        if (estimate != null && estimate.eMeters() != null) {
            deviceE = estimate.eMeters().doubleValue();
        }
        double accuracy = context.accuracy() == null ? 0 : context.accuracy().doubleValue();
        // 〔B3/spec §2〕accuracy participates capped at 100 m so firmware-
        // inflated accuracy cannot silence the threshold, then the zone-only
        // HDOP multiplier widens it for mediocre geometry.
        double accuracyCapped = Math.min(accuracy, GRADED_ACCURACY_MAX);
        double threshold = Math.max(MIN_EXIT_METERS, Math.max(deviceE, accuracyCapped))
                * hdopFactor(context.hdop());
        if (excursion <= threshold) {
            return false;
        }
        FenceState previousRawState = stateAt(fence, context.previousRaw());
        if (previousRawState == FenceState.JUST_LEFT || previousRawState == FenceState.FAR) {
            return true;
        }
        double gradedDistance = Math.max(2 * deviceE, GRADED_EXIT_MIN_METERS);
        // 〔spec §2〕motion evidence: the frame's own step count, or the
        // interval-implied speed for frames without a counter. The quality
        // admission is deliberately a separate conjunct from the (a)
        // participation cap above 〔B3〕: raw accuracy ≤ 100 m, or HDOP ≤ 4
        // when accuracy is unusable. Do not merge the two.
        boolean motionEvidence = context.stepNumber() != null && context.stepNumber() > 0
                || intervalSpeedEvidence(context);
        boolean qualityAdmission =
                (context.accuracy() != null && accuracy <= GRADED_ACCURACY_MAX)
                || (context.hdop() != null && context.hdop().doubleValue() <= 4);
        boolean gradedEvidence = motionEvidence && qualityAdmission;
        if (excursion > gradedDistance && gradedEvidence) {
            log.info("audit.gps.exitGrading livestock={} fence={} excursion={}m e={}m step={} accuracy={}m result=FIRST_FRAME",
                    context.livestock().getId(), fence.getId(),
                    fmt1(excursion), fmt1(deviceE), context.stepNumber(), fmt1(accuracy));
            return true;
        }
        if (excursion > gradedDistance) {
            log.info("audit.gps.exitGrading livestock={} fence={} excursion={}m e={}m step={} accuracy={}m result=DEGRADED_TO_SECOND_FRAME",
                    context.livestock().getId(), fence.getId(),
                    fmt1(excursion), fmt1(deviceE), context.stepNumber(),
                    context.accuracy() == null ? "null" : fmt1(accuracy));
        }
        return false;
    }

    private static String fmt1(double meters) {
        return String.format("%.1f", meters);
    }

    private boolean exitConfirmed(FenceAlertContext context, Fence fence,
                                  FenceState from, FenceState to) {
        if (to != FenceState.JUST_LEFT && to != FenceState.FAR) {
            return true;
        }
        if (context.previousRaw() == null) {
            // Legacy/test contexts and the first fix carry no raw predecessor;
            // the consumer always supplies it for live frames.
            return true;
        }
        if (from == FenceState.JUST_LEFT || from == FenceState.FAR) {
            // Already outside on the previous credible fix: not a new exit.
            return true;
        }
        SignedDistanceService.FenceDistance distance =
                signedDistanceService.evaluate(fence, context.position());
        if (!distance.valid()) {
            return false;
        }
        double excursion = Math.abs(distance.signedDistance());
        double deviceE = 0;
        QualityEstimate estimate = qualityProvider.estimate(context.deviceId());
        if (estimate != null && estimate.eMeters() != null) {
            deviceE = estimate.eMeters().doubleValue();
        }
        double accuracy = context.accuracy() == null ? 0 : context.accuracy().doubleValue();
        // 〔B3/spec §2〕same participation cap as the zone predicate for
        // consistency; the HDOP multiplier stays zone-only — the aggregate
        // path keeps the pre-grading threshold shape (reviews H3/R1).
        double threshold = Math.max(MIN_EXIT_METERS,
                Math.max(deviceE, Math.min(accuracy, GRADED_ACCURACY_MAX)));
        if (excursion <= threshold) {
            return false;
        }
        FenceState previousRawState = stateAt(fence, context.previousRaw());
        return previousRawState == FenceState.JUST_LEFT || previousRawState == FenceState.FAR;
    }

    private String messageKey(Fence fence, FenceState phase) {
        if (isBoundary(fence)) {
            return FenceAlertKeys.BOUNDARY_APPROACH;
        }
        return switch (phase) {
            case APPROACHING -> FenceAlertKeys.BOUNDARY_APPROACH;
            case JUST_LEFT -> FenceAlertKeys.ZONE_EXIT;
            case FAR -> FenceAlertKeys.ESCAPE;
            case SAFE -> FenceAlertKeys.ZONE_EXIT;
        };
    }

    private static FenceState opposite(FenceState phase) {
        return phase == FenceState.JUST_LEFT ? FenceState.FAR : FenceState.JUST_LEFT;
    }

    private boolean isBoundary(Fence fence) {
        return "boundary".equals(fence.getFenceType());
    }

    private static AlertType zoneType() {
        return AlertType.FENCE_APPROACH;
    }

    private static AlertType typeForPhase(FenceState phase) {
        return phase == FenceState.FAR ? AlertType.FENCE_BREACH : AlertType.FENCE_APPROACH;
    }

    private static String alertSource(FenceAlertContext context) {
        return "DATAGEN".equals(context.source()) ? "DATAGEN" : "RULE";
    }

    /** First four args stay backward compatible; the fifth is the s snapshot. */
    private String messageArgs(FenceAlertContext context, Fence fence) {
        Double signed = signedDistance(fence, context.position());
        try {
            List<Object> args = new ArrayList<>();
            args.add(context.livestock().getLivestockCode());
            args.add(fence.getName());
            args.add(context.position().latitude().toPlainString());
            args.add(context.position().longitude().toPlainString());
            args.add(signed);
            return objectMapper.writeValueAsString(args);
        } catch (Exception e) {
            log.warn("Failed to serialize fence alert args for fence {}: {}",
                    fence.getId(), e.toString());
            return "[]";
        }
    }

    private Double signedDistance(Fence fence, GpsCoordinate point) {
        SignedDistanceService.FenceDistance distance = signedDistanceService.evaluate(fence, point);
        if (!distance.valid()) {
            return null;
        }
        return BigDecimal.valueOf(distance.signedDistance())
                .setScale(1, RoundingMode.HALF_UP)
                .doubleValue();
    }

    // ── confidence ───────────────────────────────────────────────────────

    private record Confidence(String value, String source) {
    }

    /**
     * Spec §4.6: E is device-level. UNCALIBRATED → LOW (the 30 m default never
     * upgrades it); E ≥ D → LOW; E ≥ 0.5D → MARGINAL; else OK. A device LOW
     * caps the alert at MARGINAL.
     */
    private Confidence confidence(Fence fence, Long deviceId) {
        QualityEstimate estimate = qualityProvider.estimate(deviceId);
        String deviceConfidence = estimate == null || estimate.confidence() == null
                ? "UNCALIBRATED" : estimate.confidence();
        // T1-A2: a COMPLETED calibration session records its statically
        // calibrated E in e_static even when the passive rest estimate is
        // still UNCALIBRATED (e.g. bound mid-session). Grade the alert on
        // that calibrated E against the fence buffer instead of forcing LOW.
        boolean useSessionStatic = "UNCALIBRATED".equals(deviceConfidence)
                && estimate != null
                && "CALIBRATION_SESSION".equals(estimate.staticSource())
                && estimate.eStaticM() != null;
        String value;
        if ("UNCALIBRATED".equals(deviceConfidence) && !useSessionStatic) {
            value = "LOW";
        } else {
            double e = useSessionStatic
                    ? estimate.eStaticM().doubleValue()
                    : (estimate.eMeters() == null ? 0 : estimate.eMeters().doubleValue());
            int d = Math.max(fence.getBufferDistance(), 1);
            if (e >= d) {
                value = "LOW";
            } else if (e >= 0.5 * d) {
                value = "MARGINAL";
            } else {
                value = "OK";
            }
            if ("LOW".equals(deviceConfidence) && "OK".equals(value)) {
                value = "MARGINAL";
            }
        }
        // §4.3 D7: a small fence has no usable approach band, so its exits are
        // at best MARGINAL, never a confident OK.
        if ("OK".equals(value) && SmallFenceEvaluator.evaluateStatic(fence).small()) {
            value = "MARGINAL";
        }
        return new Confidence(value, qualitySource(estimate == null ? null : estimate.source()));
    }

    private static String qualitySource(String source) {
        if (source == null) {
            return "DEFAULT";
        }
        return switch (source) {
            case "REPORTED_ACCURACY" -> "REPORTED";
            case "HISTORICAL_REST" -> "HISTORICAL";
            default -> "DEFAULT";
        };
    }

    private record Fences(List<Fence> boundaries, Set<Long> boundaryIds,
                          List<Fence> zones, List<Fence> evaluable) {
    }
}
