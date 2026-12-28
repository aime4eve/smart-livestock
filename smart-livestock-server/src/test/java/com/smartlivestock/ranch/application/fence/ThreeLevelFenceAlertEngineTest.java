package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.application.quality.DeviceQualityProvider;
import com.smartlivestock.ranch.application.quality.QualityEstimate;
import com.smartlivestock.ranch.application.service.AlertSuppressionService;
import com.smartlivestock.ranch.domain.model.AlertSuppression;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.model.Site;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.GpsFixSample;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.AlertSuppressionRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.SiteAdjacencyRepository;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
import com.smartlivestock.ranch.domain.service.FenceStateClassifier;
import com.smartlivestock.ranch.domain.service.FenceStateMachine;
import com.smartlivestock.ranch.domain.service.LocalMetricProjection;
import com.smartlivestock.ranch.domain.service.SignedDistanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Issue #78 §4.5/§4.7/§4.8: the three-level engine's observable decisions.
 * Geometry is real (JTS projection); only the repositories and the alert
 * lifecycle are mocked, and every created {@code AlertSpec} is captured.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ThreeLevelFenceAlertEngineTest {

    private static final double LAT = 28.240;
    private static final double LNG = 112.840;
    private static final long FARM = 1L;
    private static final long HOME_SITE = 1L;
    private static final long OTHER_SITE = 2L;

    @Mock private FenceRepository fenceRepository;
    @Mock private SiteRepository siteRepository;
    @Mock private SiteAdjacencyRepository adjacencyRepository;
    @Mock private AlertRepository alertRepository;
    @Mock private FenceAlertLifecycleService lifecycleService;
    @Mock private DeviceQualityProvider qualityProvider;
    @Mock private com.smartlivestock.ranch.domain.repository.FenceLivestockAssociationRepository flaRepo;
    @Mock private AlertSuppressionRepository suppressionRepository;
    @Mock private IoTQueryPort ioTQueryPort;

    private ThreeLevelFenceAlertEngine engine;
    private Livestock livestock;
    private final java.util.List<FenceAlertLifecycleService.AlertSpec> specs =
            new java.util.ArrayList<>();

    private Fence homeBoundary;

    @BeforeEach
    void setUp() {
        // Real suppression service over a mocked repository so the Task 3
        // tests exercise the fence decision matrix the engine now consults.
        AlertSuppressionService suppressionService = new AlertSuppressionService(
                suppressionRepository, fenceRepository,
                java.time.Clock.fixed(Instant.parse("2026-12-08T00:30:00Z"),
                        java.time.ZoneOffset.UTC));
        // Real evidence service (issue #140) over the shared alertRepository
        // mock; Mockito returns empty lists by default, i.e. no history fixes.
        FenceEntryEvidenceService evidenceService = new FenceEntryEvidenceService(
                new FenceAssociationService(new SignedDistanceService(), new FenceStateClassifier()),
                alertRepository, ioTQueryPort);
        engine = new ThreeLevelFenceAlertEngine(
                fenceRepository, siteRepository, adjacencyRepository, alertRepository,
                new SignedDistanceService(), new FenceStateClassifier(), new FenceStateMachine(),
                new FenceEvaluationGate(),
                new FenceAssociationService(new SignedDistanceService(), new FenceStateClassifier()),
                flaRepo,
                new FenceAggregationService(new SignedDistanceService(), new FenceStateClassifier()),
                lifecycleService, qualityProvider, new com.fasterxml.jackson.databind.ObjectMapper(),
                suppressionService, evidenceService);

        livestock = new Livestock(FARM, "C001", "ANGUS", "FEMALE", null, null);
        livestock.setId(10L);
        livestock.setSiteId(HOME_SITE);

        homeBoundary = boundary(100L, HOME_SITE, LAT, LNG, 200);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary));
        when(siteRepository.findByFarmIdAndStatus(FARM, "ACTIVE"))
                .thenReturn(List.of(site(HOME_SITE), site(OTHER_SITE)));
        when(alertRepository.findFenceAlertsCreatedSince(eq(10L), any())).thenReturn(List.of());
        when(adjacencyRepository.findAdjacentSiteIds(eq(FARM), eq(HOME_SITE)))
                .thenReturn(Set.of(OTHER_SITE));
        when(qualityProvider.estimate(30L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(10), "HIGH", "HISTORICAL_REST", 100, Instant.now()));
        lenient().when(lifecycleService.createIfAbsent(any())).thenAnswer(invocation -> {
            specs.add(invocation.getArgument(0));
            return null;
        });
    }

    @Test
    void leavingAZoneCreatesJustLeftButNotAggregateInsideHome() {
        Fence zone = zone(200L, 40, 40, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(normal(at(0, 0), at(0, 30), Duration.ofMinutes(30)));

        assertThat(specs).hasSize(1);
        assertThat(specs.get(0).fenceId()).isEqualTo(200L);
        assertThat(specs.get(0).phase()).isEqualTo(FenceState.JUST_LEFT);
        assertThat(specs.get(0).messageKey()).isEqualTo("alert.fence.zoneExit");
        assertThat(specs.get(0).type()).isEqualTo(AlertType.FENCE_APPROACH);
        assertThat(specs.get(0).severity()).isEqualTo(Severity.WARNING);
        // 40×40 m has D = 50 ≥ R = 20, so D7 caps the confidence at MARGINAL.
        assertThat(specs.get(0).confidence()).isEqualTo("MARGINAL");
        assertThat(specs.get(0).qualitySource()).isEqualTo("HISTORICAL");
        assertThat(specs.get(0).messageArgs()).contains(",10.0]")
                .contains("\"C001\"");
    }

    @Test
    void approachingTheZoneCreatesApproach() {
        // 120 m square: R = 60 m > D = 50 m, so the approach band is usable.
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(normal(at(0, 0), at(0, 18), Duration.ofMinutes(30)));

        assertThat(specs).hasSize(1);
        assertThat(specs.get(0).phase()).isEqualTo(FenceState.APPROACHING);
        assertThat(specs.get(0).messageKey()).isEqualTo("alert.fence.boundaryApproach");
        assertThat(specs.get(0).severity()).isEqualTo(Severity.WARNING);
    }

    @Test
    void smallZoneNeverRaisesApproaching() {
        Fence small = zone(200L, 43, 37, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, small));

        engine.onFix(normal(at(0, 0), at(0, 19), Duration.ofMinutes(30)));

        assertThat(specs).isEmpty();
    }

    @Test
    void alertOnExitFalseAdvancesStateWithoutAnAlert() {
        Fence silent = zone(200L, 40, 40, false);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, silent));

        engine.onFix(normal(at(0, 0), at(0, 30), Duration.ofMinutes(30)));

        assertThat(specs).isEmpty();
    }

    @Test
    void leavingHomeBoundaryCreatesEscapeOnTheHomeBoundary() {
        Fence zone = zone(200L, 40, 40, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(normal(at(0, 0), at(0, 120), Duration.ofMinutes(30)));

        FenceAlertLifecycleService.AlertSpec aggregate = specOnFence(100L);
        assertThat(aggregate.messageKey()).isEqualTo("alert.fence.escape");
        assertThat(aggregate.phase()).isEqualTo(FenceState.JUST_LEFT);
        assertThat(aggregate.type()).isEqualTo(AlertType.FENCE_APPROACH);
        assertThat(aggregate.severity()).isEqualTo(Severity.CRITICAL);

        FenceAlertLifecycleService.AlertSpec zoneSpec = specOnFence(200L);
        assertThat(zoneSpec.phase()).isEqualTo(FenceState.FAR);
        // Zone FAR is not rendered as a breach (R11).
        assertThat(zoneSpec.type()).isEqualTo(AlertType.FENCE_APPROACH);
        assertThat(zoneSpec.severity()).isEqualTo(Severity.WARNING);
    }

    @Test
    void enteringAnAdjacentSiteIsTransfer() {
        Fence otherBoundary = boundary(300L, OTHER_SITE, LAT, offsetLng(150), 100);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, otherBoundary));

        engine.onFix(normal(at(0, 0), at(0, 110), Duration.ofMinutes(30)));

        // The entered boundary also raises its own APPROACHING; the aggregate
        // rides on the home boundary.
        FenceAlertLifecycleService.AlertSpec aggregate = specOnFence(100L);
        assertThat(aggregate.messageKey()).isEqualTo("alert.fence.siteTransfer");
        assertThat(aggregate.severity()).isEqualTo(Severity.WARNING);
        assertThat(aggregate.phase()).isEqualTo(FenceState.JUST_LEFT);
    }

    @Test
    void enteringANonAdjacentSiteIsCritical() {
        Fence otherBoundary = boundary(300L, OTHER_SITE, LAT, offsetLng(150), 100);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, otherBoundary));
        when(adjacencyRepository.findAdjacentSiteIds(FARM, HOME_SITE)).thenReturn(Set.of());

        engine.onFix(normal(at(0, 0), at(0, 110), Duration.ofMinutes(30)));

        FenceAlertLifecycleService.AlertSpec aggregate = specOnFence(100L);
        assertThat(aggregate.messageKey()).isEqualTo("alert.fence.crossSite");
        assertThat(aggregate.severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test
    void unassignedAnimalOutsideWarnsOnTheNearestBoundary() {
        livestock.setSiteId(null);
        Fence otherBoundary = boundary(300L, OTHER_SITE, LAT, offsetLng(150), 100);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, otherBoundary));

        engine.onFix(normal(at(0, 0), at(0, 300), Duration.ofMinutes(30)));

        FenceAlertLifecycleService.AlertSpec spec = specOnFence(300L);
        assertThat(spec.messageKey()).isEqualTo("alert.fence.unassignedOutside");
        assertThat(spec.phase()).isEqualTo(FenceState.FAR);
        assertThat(spec.type()).isEqualTo(AlertType.FENCE_BREACH);
        assertThat(spec.severity()).isEqualTo(Severity.WARNING);
    }

    @Test
    void longGapOutsideEmitsARebasedAggregateOnly() {
        engine.onRebaseline(new FenceAlertContext(
                livestock, FARM, 30L, at(0, 200), at(0, 0),
                MovementState.NORMAL, MovementState.NORMAL, true, false,
                Instant.parse("2026-12-08T00:00:00Z"),
                Instant.parse("2026-12-08T13:00:00Z"), "AGENTIC_PLATFORM"));

        assertThat(specs).hasSize(1);
        assertThat(specs.get(0).messageKey()).isEqualTo("alert.fence.escape.rebased");
        assertThat(specs.get(0).phase()).isEqualTo(FenceState.FAR);
        assertThat(specs.get(0).type()).isEqualTo(AlertType.FENCE_BREACH);
        assertThat(specs.get(0).severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test
    void farmWithoutBoundariesStillRunsZoneAlerts() {
        Fence zone = zone(200L, 40, 40, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(zone));

        engine.onFix(normal(at(0, 0), at(0, 30), Duration.ofMinutes(30)));

        assertThat(specs).hasSize(1);
        assertThat(specs.get(0).fenceId()).isEqualTo(200L);
        assertThat(specs.get(0).messageKey()).isEqualTo("alert.fence.zoneExit");
    }

    @Test
    void unassignedSiteInsideBoundaryIsStateOnly() {
        livestock.setSiteId(null);

        engine.onFix(normal(at(0, 0), at(0, 10), Duration.ofMinutes(30)));

        assertThat(specs).isEmpty();
    }

    @Test
    void unassignedAnimalIsEvaluatedAgainstTheContainingSitesZones() {
        livestock.setSiteId(null);
        Fence zone = zone(200L, 40, 40, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(normal(at(0, 0), at(0, 30), Duration.ofMinutes(30)));

        assertThat(specs).hasSize(1);
        assertThat(specs.get(0).fenceId()).isEqualTo(200L);
        assertThat(specs.get(0).messageKey()).isEqualTo("alert.fence.zoneExit");
    }

    @Test
    void dismissedEpisodeIsRecreatedOnTheNextCredibleFix() {
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        com.smartlivestock.ranch.domain.model.Alert dismissed =
                new com.smartlivestock.ranch.domain.model.Alert(
                        FARM, 10L, 200L,
                        com.smartlivestock.ranch.domain.model.AlertType.FENCE_APPROACH,
                        Severity.WARNING, "msg");
        dismissed.setId(900L);
        dismissed.setPhase(FenceState.JUST_LEFT.name());
        dismissed.setStatus(com.smartlivestock.ranch.domain.model.AlertStatus.DISMISSED);
        when(alertRepository.findByLivestockIdAndFenceId(10L, 200L))
                .thenReturn(List.of(dismissed));
        when(alertRepository.findAssociatedFenceIds(eq(10L), any()))
                .thenReturn(java.util.Set.of(200L));
        // Issue #140: both credible fixes sit outside, so the re-creation is
        // licensed by the recent inside history (HISTORY evidence).
        grantHistoryEvidence(10L);

        engine.onFix(normal(at(0, 70), at(0, 80), Duration.ofMinutes(30)));

        FenceAlertLifecycleService.AlertSpec zoneSpec = specOnFence(200L);
        assertThat(zoneSpec.phase()).isEqualTo(FenceState.JUST_LEFT);
        assertThat(zoneSpec.messageKey()).isEqualTo("alert.fence.zoneExit");
    }

    // ── dismiss = silence (plan Task 3, spec §2.2) ───────────────────────

    @Test
    void aSilencedZoneEpisodeIsNotRecreatedOnTheNextFix() {
        Fence zone = zone(200L, 40, 40, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        // The ranch dismissed the JUST_LEFT episode; the dismiss entry
        // registered this scope. The same-phase fix must stay silent.
        when(suppressionRepository.findActiveByLivestockAndFence(10L, 200L))
                .thenReturn(List.of(zoneSuppression(FenceState.JUST_LEFT, Severity.WARNING)));

        engine.onFix(normal(at(0, 0), at(0, 30), Duration.ofMinutes(30)));

        assertThat(zoneSpecs()).isEmpty();
        verify(lifecycleService, never()).createIfAbsent(any());
        // The silenced re-creation path must also skip the history query.
        verify(alertRepository, never()).findByLivestockIdAndFenceId(any(), any());
    }

    @Test
    void anEscalationPastTheSilencedPhaseStillCreates() {
        Fence zone = zone(200L, 40, 40, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        // JUST_LEFT is silenced, but this fix reaches FAR: escalation —
        // suppression never suppresses an escalation (spec §2.2 rule 3).
        when(suppressionRepository.findActiveByLivestockAndFence(10L, 200L))
                .thenReturn(List.of(zoneSuppression(FenceState.JUST_LEFT, Severity.WARNING)));

        engine.onFix(normal(at(0, 0), at(0, 120), Duration.ofMinutes(30)));

        FenceAlertLifecycleService.AlertSpec zoneSpec = specOnFence(200L);
        assertThat(zoneSpec.phase()).isEqualTo(FenceState.FAR);
        assertThat(zoneSpec.messageKey()).isEqualTo("alert.fence.escape");
    }

    @Test
    void aPhaseBelowTheSilencedRankIsSilenced() {
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        // FAR is silenced; the animal drifts back into the approach band:
        // the lower phase must not re-alert.
        when(suppressionRepository.findActiveByLivestockAndFence(10L, 200L))
                .thenReturn(List.of(zoneSuppression(FenceState.FAR, Severity.WARNING)));

        engine.onFix(normal(at(0, 0), at(0, 18), Duration.ofMinutes(30)));

        assertThat(zoneSpecs()).isEmpty();
        verify(lifecycleService, never()).createIfAbsent(any());
    }

    // ── back to SAFE clears the silence (plan Task 4, spec §2.2) ─────────

    @Test
    void returningToSafeClearsTheSilenceAndTheNextApproachReAlerts() {
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        // Frame 1 (FAR→SAFE) only resolves — the first creation consult
        // happens on frame 2. The empty store below stands for the post-clear
        // state; frame 1's clear is verified explicitly right after it runs.
        // (A silenced APPROACHING regression is covered by the Task 3 case
        // aPhaseBelowTheSilencedRankIsSilenced — the pair proves the clear
        // is what re-enables the alert.)
        when(suppressionRepository.findActiveByLivestockAndFence(10L, 200L))
                .thenReturn(List.of());

        engine.onFix(normal(at(0, 120), at(0, 0), Duration.ofMinutes(30)));

        verify(suppressionRepository).clearByLivestockAndFence(
                eq(10L), eq(200L), eq(AlertSuppressionService.REASON_FENCE_BACK_TO_SAFE), any());

        engine.onFix(normal(at(0, 0), at(0, 18), Duration.ofMinutes(30)));

        assertThat(specOnFence(200L).phase()).isEqualTo(FenceState.APPROACHING);
    }

    @Test
    void fallingBackToApproachingNeitherClearsNorReAlerts() {
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        // Spec M2: FAR silenced, the animal slips back into the approach band.
        // No clear (only SAFE clears) and no make-up APPROACHING alert either.
        when(suppressionRepository.findActiveByLivestockAndFence(10L, 200L))
                .thenReturn(List.of(zoneSuppression(FenceState.FAR, Severity.WARNING)));

        engine.onFix(normal(at(0, 120), at(0, 18), Duration.ofMinutes(30)));

        // The zone fence must NOT clear; the home boundary legitimately lands
        // SAFE on this fix (the animal is deep inside the 200 m boundary) and
        // its own clear is expected — scope the negative assertion to fence 200.
        verify(suppressionRepository, never()).clearByLivestockAndFence(
                eq(10L), eq(200L), any(), any());
        assertThat(zoneSpecs()).isEmpty();
    }

    @Test
    void rebaselineBackInsideTheBoundaryClearsItsSuppressions() {
        // Aggregate rows (escape / siteTransfer / ...) live on the HOME
        // boundary; a long-gap fix landing back inside must clear them.
        engine.onRebaseline(new FenceAlertContext(
                livestock, FARM, 30L, at(0, 0), at(0, 200),
                MovementState.NORMAL, MovementState.NORMAL, true, false,
                Instant.parse("2026-12-08T00:00:00Z"),
                Instant.parse("2026-12-08T13:00:00Z"), "AGENTIC_PLATFORM"));

        verify(suppressionRepository).clearByLivestockAndFence(
                eq(10L), eq(100L), eq(AlertSuppressionService.REASON_FENCE_BACK_TO_SAFE), any());
    }

    @Test
    void rebaselineBackInsideTheZoneClearsItsSuppressions() {
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onRebaseline(new FenceAlertContext(
                livestock, FARM, 30L, at(0, 0), at(0, 200),
                MovementState.NORMAL, MovementState.NORMAL, true, false,
                Instant.parse("2026-12-08T00:00:00Z"),
                Instant.parse("2026-12-08T13:00:00Z"), "AGENTIC_PLATFORM"));

        verify(suppressionRepository).clearByLivestockAndFence(
                eq(10L), eq(200L), eq(AlertSuppressionService.REASON_FENCE_BACK_TO_SAFE), any());
    }

    @Test
    void rebaselineFallingBackToApproachingDoesNotClear() {
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        // The rebaseline else-branch covers APPROACHING and SAFE; only the
        // SAFE landing may clear (spec M2 — same rule as the NORMAL path).
        engine.onRebaseline(new FenceAlertContext(
                livestock, FARM, 30L, at(0, 18), at(0, 200),
                MovementState.NORMAL, MovementState.NORMAL, true, false,
                Instant.parse("2026-12-08T00:00:00Z"),
                Instant.parse("2026-12-08T13:00:00Z"), "AGENTIC_PLATFORM"));

        // Same scope rule as the NORMAL path: the zone fence at APPROACHING
        // must not clear (the home boundary legitimately lands SAFE here).
        verify(suppressionRepository, never()).clearByLivestockAndFence(
                eq(10L), eq(200L), any(), any());
    }

    @Test
    void unassignedAnimalLeavingEveryBoundaryStillAdvancesTheZone() {
        livestock.setSiteId(null);
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        com.smartlivestock.ranch.domain.model.Alert active =
                new com.smartlivestock.ranch.domain.model.Alert(
                        FARM, 10L, 200L,
                        com.smartlivestock.ranch.domain.model.AlertType.FENCE_APPROACH,
                        Severity.WARNING, "msg");
        active.setId(901L);
        active.setPhase(FenceState.JUST_LEFT.name());
        when(alertRepository.findActiveFenceAlerts(10L)).thenReturn(List.of(active));

        engine.onFix(normal(at(0, 0), at(0, 300), Duration.ofMinutes(30)));

        assertThat(specOnFence(200L).phase()).isEqualTo(FenceState.FAR);
    }

    @Test
    void anActiveEpisodeOlderThanSevenDaysStillAdvances() {
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        when(alertRepository.findAssociatedFenceIds(eq(10L), any()))
                .thenReturn(java.util.Set.of(200L));
        // Issue #140: the older episode is still ACTIVE on this fence — the
        // JUST_LEFT → FAR upgrade needs no new proof (ACTIVE_EPISODE evidence).
        when(alertRepository.findByLivestockIdAndFenceId(10L, 200L))
                .thenReturn(List.of(activeEpisodeOnZone(902L, FenceState.JUST_LEFT)));

        engine.onFix(normal(at(0, 70), at(0, 130), Duration.ofMinutes(30)));

        assertThat(specOnFence(200L).phase()).isEqualTo(FenceState.FAR);
    }

    @Test
    void uncalibratedDeviceYieldsLowConfidenceRegardlessOfDefaultE() {
        when(qualityProvider.estimate(30L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(30), "UNCALIBRATED", "DEFAULT", 0, Instant.now()));
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(normal(at(0, 0), at(0, 70), Duration.ofMinutes(30)));

        assertThat(specs.get(0).confidence()).isEqualTo("LOW");
        assertThat(specs.get(0).qualitySource()).isEqualTo("DEFAULT");
    }

    /**
     * T1-A2: an UNCALIBRATED device whose static layer is a completed
     * calibration session uses its static error in the confidence bands
     * instead of being forced to LOW by the default 30 m estimate.
     * e_static 9.73 m vs buffer 50 m -> below the 25 m marginal band -> OK.
     */
    @Test
    void uncalibratedDeviceWithCompletedSessionStaticUsesStaticErrorForConfidence() {
        when(qualityProvider.estimate(30L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(30), "UNCALIBRATED", "DEFAULT", 0, Instant.now(),
                BigDecimal.valueOf(25), 0, new BigDecimal("9.73"), "CALIBRATION_SESSION"));
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(normal(at(0, 0), at(0, 70), Duration.ofMinutes(30)));

        assertThat(specs.get(0).confidence()).isEqualTo("OK");
        assertThat(specs.get(0).qualitySource()).isEqualTo("DEFAULT");
    }

    /** T1-A2: the static error still lands in the marginal band when it is large. */
    @Test
    void uncalibratedDeviceWithCompletedSessionStaticInMarginalBandIsMarginal() {
        when(qualityProvider.estimate(30L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(30), "UNCALIBRATED", "DEFAULT", 0, Instant.now(),
                BigDecimal.valueOf(25), 0, new BigDecimal("30.00"), "CALIBRATION_SESSION"));
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(normal(at(0, 0), at(0, 70), Duration.ofMinutes(30)));

        assertThat(specs.get(0).confidence()).isEqualTo("MARGINAL");
    }

    /** T1-A2: only CALIBRATION_SESSION bypasses the UNCALIBRATED-LOW rule. */
    @Test
    void uncalibratedDeviceWithModelDefaultStaticStillYieldsLowConfidence() {
        when(qualityProvider.estimate(30L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(30), "UNCALIBRATED", "DEFAULT", 0, Instant.now(),
                BigDecimal.valueOf(25), 0, new BigDecimal("9.73"), "MODEL_DEFAULT"));
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(normal(at(0, 0), at(0, 70), Duration.ofMinutes(30)));

        assertThat(specs.get(0).confidence()).isEqualTo("LOW");
        assertThat(specs.get(0).qualitySource()).isEqualTo("DEFAULT");
    }

    @Test
    void eAtHalfTheBandIsMarginal() {
        when(qualityProvider.estimate(30L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(30), "HIGH", "HISTORICAL_REST", 100, Instant.now()));
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(normal(at(0, 0), at(0, 70), Duration.ofMinutes(30)));

        assertThat(specs.get(0).confidence()).isEqualTo("MARGINAL");
        assertThat(specs.get(0).qualitySource()).isEqualTo("HISTORICAL");
    }

    @Test
    void aLowConfidenceDeviceCapsTheAlertAtMarginal() {
        when(qualityProvider.estimate(30L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(5), "LOW", "HISTORICAL_REST", 60, Instant.now()));
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(normal(at(0, 0), at(0, 70), Duration.ofMinutes(30)));

        assertThat(specs.get(0).confidence()).isEqualTo("MARGINAL");
    }

    @Test
    void oneFrameOutsideWithoutRawPredecessorIsNotAConfirmedExit() {
        Fence zone = zone(200L, 40, 40, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(normalWithRaw(at(0, 0), at(0, 0), at(0, 30), Duration.ofMinutes(5)));

        assertThat(specs).isEmpty();
    }

    @Test
    void twoConsecutiveRawFramesOutsideConfirmTheExit() {
        Fence zone = zone(200L, 40, 40, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(normalWithRaw(at(0, 0), at(0, 25), at(0, 35), Duration.ofMinutes(5)));

        assertThat(specs).hasSize(1);
        assertThat(specs.get(0).fenceId()).isEqualTo(200L);
        assertThat(specs.get(0).phase()).isEqualTo(FenceState.JUST_LEFT);
    }

    @Test
    void excursionInsideTheDeviceEnvelopeIsNotAConfirmedExit() {
        Fence zone = zone(200L, 40, 40, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        // 1 m outside the zone: two raw frames outside, but the 10 m floor
        // (and the mocked device E) says this is still noise.
        engine.onFix(normalWithRaw(at(0, 0), at(0, 21), at(0, 21.5), Duration.ofMinutes(5)));

        assertThat(specs).isEmpty();
    }

    @Test
    void reportedAccuracyMapsToTheReportedSource() {
        when(qualityProvider.estimate(30L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(5), "HIGH", "REPORTED_ACCURACY", 100, Instant.now()));
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(normal(at(0, 0), at(0, 70), Duration.ofMinutes(30)));

        assertThat(specs.get(0).confidence()).isEqualTo("OK");
        assertThat(specs.get(0).qualitySource()).isEqualTo("REPORTED");
    }

    @Test
    void boundaryApproachUsesTheBoundaryKey() {
        engine.onFix(normal(at(0, 0), at(0, 90), Duration.ofMinutes(30)));

        assertThat(specs).hasSize(1);
        assertThat(specs.get(0).fenceId()).isEqualTo(100L);
        assertThat(specs.get(0).phase()).isEqualTo(FenceState.APPROACHING);
        assertThat(specs.get(0).messageKey()).isEqualTo("alert.fence.boundaryApproach");
    }

    @Test
    void returningToSafeResolvesTheStaleBoundaryApproaching() {
        // Issue #132: FAR -> SAFE on a boundary fence is a NORMAL fix; decide()
        // only reports the from-phase (FAR), so the engine itself must retire
        // the leftover boundaryApproaching row (was ACTIVE until manual dismiss).
        engine.onFix(normal(at(-160, 0), at(0, 0), Duration.ofMinutes(30)));

        verify(lifecycleService).resolvePhases(eq(10L), eq(100L),
                eq(List.of(FenceState.APPROACHING)));
        verify(lifecycleService).resolvePhases(eq(10L), eq(100L),
                eq(List.of(FenceState.FAR)));
        assertThat(specs).isEmpty();
    }

    @Test
    void approachingToFarResolvesTheApproachExactlyOnce() {
        // from=APPROACHING is already part of toResolve; the #132 guard must
        // not add a duplicate resolution, and the escape aggregate stays intact.
        engine.onFix(normal(at(-80, 0), at(-160, 0), Duration.ofMinutes(30)));

        verify(lifecycleService, times(1)).resolvePhases(eq(10L), eq(100L), any());
        verify(lifecycleService).resolvePhases(eq(10L), eq(100L),
                eq(List.of(FenceState.APPROACHING)));
        FenceAlertLifecycleService.AlertSpec aggregate = specOnFence(100L);
        assertThat(aggregate.messageKey()).isEqualTo("alert.fence.escape");
        assertThat(aggregate.phase()).isEqualTo(FenceState.FAR);
    }

    @Test
    void approachCanBeRaisedAgainAfterAReturnResolvedIt() {
        engine.onFix(normal(at(-160, 0), at(0, 0), Duration.ofMinutes(30)));
        engine.onFix(normal(at(0, 0), at(-80, 0), Duration.ofMinutes(30)));

        verify(lifecycleService).resolvePhases(eq(10L), eq(100L),
                eq(List.of(FenceState.APPROACHING)));
        assertThat(specs).hasSize(1);
        assertThat(specs.get(0).phase()).isEqualTo(FenceState.APPROACHING);
        assertThat(specs.get(0).messageKey()).isEqualTo("alert.fence.boundaryApproach");
    }

    @Test
    void zoneFarToSafeStillResolvesOnlyTheZonePhase() {
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(normal(at(0, 120), at(0, 0), Duration.ofMinutes(30)));

        // Zone behaviour is untouched by the #132 guard: the zone resolves FAR
        // through the decide() contract and never sees an APPROACHING sweep.
        verify(lifecycleService).resolvePhases(eq(10L), eq(200L), eq(List.of(FenceState.FAR)));
        verify(lifecycleService, never()).resolvePhases(eq(10L), eq(200L),
                eq(List.of(FenceState.APPROACHING)));
        assertThat(specs).isEmpty();
    }

    @Test
    void firstFixNeverAlerts() {
        engine.onFix(new FenceAlertContext(
                livestock, FARM, 30L, at(0, 120), null,
                MovementState.NORMAL, MovementState.NORMAL, true, true,
                null, Instant.parse("2026-12-08T00:00:00Z"), "AGENTIC_PLATFORM"));

        assertThat(specs).isEmpty();
    }

    @Test
    void untrustedFixNeverAlerts() {
        engine.onFix(new FenceAlertContext(
                livestock, FARM, 30L, at(0, 120), at(0, 0),
                MovementState.NORMAL, MovementState.DRIFT, false, true,
                Instant.parse("2026-12-08T00:00:00Z"),
                Instant.parse("2026-12-08T00:01:00Z"), "AGENTIC_PLATFORM"));

        assertThat(specs).isEmpty();
    }

    // ── fixtures ────────────────────────────────────────────────────────

    /**
     * Issue #140 evidence fixture: a quality-blind fix inside the fixture zone
     * (every zone() sits on LAT/LNG, so at(0,0) is its centre), within the
     * evidence look-back of the 2026-12-08 frame times.
     */
    private GpsFixSample insideHistoryFix() {
        GpsCoordinate inside = at(0, 0);
        return new GpsFixSample(inside.latitude(), inside.longitude(), null, null, null,
                Instant.parse("2026-12-08T00:00:00Z"));
    }

    /** Issue #140 evidence 3: the port returns the animal's recent inside fix. */
    private void grantHistoryEvidence(long livestockId) {
        when(ioTQueryPort.findGpsFixesInBoxForLivestock(eq(livestockId), any(), any(),
                any(), any(), any(), any()))
                .thenReturn(List.of(insideHistoryFix()));
    }

    /** Issue #140 evidence 2: an ACTIVE episode row on the fixture zone. */
    private com.smartlivestock.ranch.domain.model.Alert activeEpisodeOnZone(long id,
                                                                           FenceState phase) {
        com.smartlivestock.ranch.domain.model.Alert alert =
                new com.smartlivestock.ranch.domain.model.Alert(
                        FARM, 10L, 200L,
                        com.smartlivestock.ranch.domain.model.AlertType.FENCE_APPROACH,
                        Severity.WARNING, "msg");
        alert.setId(id);
        alert.setPhase(phase.name());
        return alert;
    }

    // ── exit-alert grading (design 2026-12-16 §3, v3 + spec §2 evolution) ──
    // Fixture: E = 10 m (setUp stub), so (a) threshold =
    // max(10, E, min(accuracy, 100)) × hdopFactor (1.0 at null hdop) and the
    // graded distance = max(2E, 30) = 30 m. Big zone = 160×160 m: centre
    // is SAFE (80 m from every edge), buffer 50 m → edge at 80, FAR beyond 130.

    @Test
    void gradedFirstExitOpensOnTheFirstFrameWithMotionEvidence() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        // 120 m beyond the edge, deep excursion > 30 m, steps > 0, accuracy valid,
        // previous raw fix still inside: the graded clause must open immediately.
        engine.onFix(graded(at(0, 0), at(0, 0), at(0, 200),
                Duration.ofMinutes(10), 12.5, 50));

        assertThat(zoneSpecs()).hasSize(1);
        assertThat(zoneSpecs().get(0).phase()).isEqualTo(FenceState.FAR);
        assertThat(zoneSpecs().get(0).messageKey()).isEqualTo("alert.fence.escape");
        verify(flaRepo, never()).upsertExitHeld(any(), any(), any());
    }

    @Test
    void boundaryFenceNeverTakesTheGradedFirstFramePath() {
        Fence boundaryInstead = boundary(200L, HOME_SITE, LAT, LNG, 160);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(boundaryInstead));

        engine.onFix(graded(at(0, 0), at(0, 0), at(0, 200),
                Duration.ofMinutes(10), 12.5, 50));

        // Boundary outside rows belong to the aggregate path: no zoneExit spec
        // and no EXIT_HELD row (reviews H3/R4).
        assertThat(specs.stream().map(AlertSpecMessageKey::new)).isEmpty();
        assertThat(specs).noneMatch(spec -> "alert.fence.zoneExit".equals(spec.messageKey()));
        verify(flaRepo, never()).upsertExitHeld(any(), any(), any());
    }

    @Test
    void deepExitWithoutStepsIsHeldThenOpensOnTheSecondFrame() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        // Frame 1: no motion evidence at all — no step count, and the 200 m in
        // 45 min interval (0.07 m/s, and out of the 5–30 min speed-evidence
        // window) yields no speed evidence either → held, EXIT_HELD written.
        engine.onFix(graded(at(0, 0), at(0, 0), at(0, 200),
                Duration.ofMinutes(45), 12.5, null));
        assertThat(zoneSpecs()).isEmpty();
        verify(flaRepo, times(1)).upsertExitHeld(FARM, 200L, 10L);

        // Frame 2: previous credible and previous raw are both the outside fix —
        // association comes from the EXIT_HELD row frame 1 just wrote, and the
        // persistent-outside branch opens the FAR episode (§3.1).
        when(flaRepo.findFenceIdsByLivestockSince(eq(10L), any()))
                .thenReturn(java.util.Set.of(200L));
        when(alertRepository.findByLivestockIdAndFenceId(10L, 200L)).thenReturn(List.of());
        // Issue #140: the EXIT_HELD row alone no longer opens the episode —
        // the recent inside history does (HISTORY evidence).
        grantHistoryEvidence(10L);
        engine.onFix(graded(at(0, 200), at(0, 200), at(0, 200),
                Duration.ofMinutes(10), 12.5, null));
        assertThat(zoneSpecs()).hasSize(1);
        assertThat(zoneSpecs().get(0).phase()).isEqualTo(FenceState.FAR);
    }

    @Test
    void shallowPersistentOutsideNeverOpensAnEpisode() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        // 10 m beyond the edge: below (a) = max(10, 10, 12.5) = 12.5 m and below
        // the graded 30 m floor even with steps — held on both frames (B1).
        engine.onFix(graded(at(0, 0), at(0, 0), at(0, 90),
                Duration.ofMinutes(10), 12.5, 50));
        // Frame 2 has no positional association (both fixes outside): it runs
        // only through the EXIT_HELD row frame 1 just wrote.
        when(flaRepo.findFenceIdsByLivestockSince(eq(10L), any()))
                .thenReturn(java.util.Set.of(200L));
        // Issue #140: the second hold is licensed by the recent inside history
        // (HISTORY evidence) — without it the EXIT_HELD refresh is skipped.
        grantHistoryEvidence(10L);
        engine.onFix(graded(at(0, 90), at(0, 90), at(0, 90),
                Duration.ofMinutes(10), 12.5, 50));

        assertThat(zoneSpecs()).isEmpty();
        verify(flaRepo, times(2)).upsertExitHeld(FARM, 200L, 10L);
    }

    @Test
    void exitHeldAssociationRowLetsAnOldFenceOpenOnTheSecondFrame() {
        // Gap B2: no positional association (previous and current both outside),
        // no FENCE_* alert history — only the EXIT_HELD row written on frame 1.
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        when(flaRepo.findFenceIdsByLivestockSince(eq(10L), any())).thenReturn(java.util.Set.of(200L));
        when(alertRepository.findByLivestockIdAndFenceId(10L, 200L)).thenReturn(List.of());
        // Issue #140: the single outside frame opens only with the recent
        // inside history behind it (HISTORY evidence).
        grantHistoryEvidence(10L);

        engine.onFix(graded(at(0, 200), at(0, 200), at(0, 200),
                Duration.ofMinutes(10), 12.5, null));

        assertThat(zoneSpecs()).hasSize(1);
        assertThat(zoneSpecs().get(0).phase()).isEqualTo(FenceState.FAR);
    }

    @Test
    void boundaryPersistentOutsideWritesNoGhostApproachRow() {
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary));

        // from == to == FAR on the boundary: the aggregate path owns the row;
        // no boundaryApproach ghost may appear and no EXIT_HELD is written (H1).
        engine.onFix(graded(at(0, 2000), at(0, 2000), at(0, 2000),
                Duration.ofMinutes(10), 12.5, null));

        assertThat(specs).noneMatch(spec -> spec.phase() == FenceState.APPROACHING);
        assertThat(specs).noneMatch(spec ->
                "alert.fence.boundaryApproach".equals(spec.messageKey()));
        verify(flaRepo, never()).upsertExitHeld(any(), any(), any());
    }

    @Test
    void alertOnExitFalseZoneHoldsSilentlyWithoutAssociationRow() {
        Fence zone = zone(200L, 160, 160, false);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        engine.onFix(graded(at(0, 0), at(0, 0), at(0, 200),
                Duration.ofMinutes(10), 12.5, 50));
        engine.onFix(graded(at(0, 200), at(0, 200), at(0, 200),
                Duration.ofMinutes(10), 12.5, 50));

        assertThat(zoneSpecs()).isEmpty();
        verify(flaRepo, never()).upsertExitHeld(any(), any(), any());
    }

    @Test
    void rebasedActiveEpisodeBlocksADuplicatePersistentOpen() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        com.smartlivestock.ranch.domain.model.Alert rebased =
                new com.smartlivestock.ranch.domain.model.Alert(
                        FARM, 10L, 200L, 30L, AlertType.FENCE_APPROACH, Severity.WARNING, "m");
        rebased.setPhase("FAR");
        rebased.setMessageKey("alert.fence.escape.rebased");
        when(alertRepository.findByLivestockIdAndFenceId(10L, 200L))
                .thenReturn(List.of(rebased));

        engine.onFix(graded(at(0, 200), at(0, 200), at(0, 200),
                Duration.ofMinutes(10), 12.5, null));

        // Phase-level check: the .rebased ACTIVE row means the phase is covered;
        // a second normal-key row must not be created (M1).
        assertThat(zoneSpecs()).isEmpty();
    }

    @Test
    void justLeftToFarUpgradeSkipsTheExcursionThreshold() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        // E = 90 m: (a) would demand > 90 m; the upgrade fix is only 70 m out.
        when(qualityProvider.estimate(30L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(90), "MEDIUM", "HISTORICAL_REST", 100, Instant.now()));
        // The JUST_LEFT episode from the previous fix keeps the fence associated.
        when(flaRepo.findFenceIdsByLivestockSince(eq(10L), any()))
                .thenReturn(java.util.Set.of(200L));
        // Issue #140: that episode is still ACTIVE — the upgrade needs no new
        // proof (ACTIVE_EPISODE evidence).
        when(alertRepository.findByLivestockIdAndFenceId(10L, 200L))
                .thenReturn(List.of(activeEpisodeOnZone(903L, FenceState.JUST_LEFT)));

        engine.onFix(graded(at(0, 100), at(0, 100), at(0, 150),
                Duration.ofMinutes(10), 12.5, null));

        // Rule B: already confirmed outside (JUST_LEFT), crossing the buffer
        // edge upgrades to FAR without re-checking (a) — a large E must not
        // pin the episode at JUST_LEFT (review R2).
        assertThat(zoneSpecs()).hasSize(1);
        assertThat(zoneSpecs().get(0).phase()).isEqualTo(FenceState.FAR);
        verify(lifecycleService).resolvePhases(eq(10L), eq(200L),
                eq(List.of(FenceState.JUST_LEFT)));
    }

    @Test
    void gradedExitNeedsUsableAccuracy() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        // accuracy 150 m: 〔B3〕the (a) participation value caps at 100 m so
        // (a) now passes (120 > 100), but the fast-path admission still
        // rejects accuracy > 100 when no HDOP is reported → held, no spec.
        engine.onFix(graded(at(0, 0), at(0, 0), at(0, 200),
                Duration.ofMinutes(10), 150, 50));
        assertThat(specs).isEmpty();

        // accuracy 25 m: between the base threshold and the 100 m grading cap —
        // (a) passes and the graded clause still opens on the first frame (M2).
        engine.onFix(graded(at(0, 0), at(0, 0), at(0, 200),
                Duration.ofMinutes(10), 25, 50));
        assertThat(zoneSpecs()).hasSize(1);
        assertThat(zoneSpecs().get(0).phase()).isEqualTo(FenceState.FAR);
    }

    @Test
    void nullRawPreviousFixKeepsTheLegacyBehaviour() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        // normal() carries no raw fix: the legacy branch passes — the existing
        // engine tests all rely on this (review R3).
        engine.onFix(normal(at(0, 0), at(0, 200), Duration.ofMinutes(10)));

        assertThat(zoneSpecs()).hasSize(1);
        assertThat(zoneSpecs().get(0).phase()).isEqualTo(FenceState.FAR);
    }

    // ── issue #140 location evidence gate ────────────────────────────────

    @Test
    void recoveryFrameWithHistoryOnlyAssociationNeitherOpensNorHolds() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        // History-only association: the 7-day alert window keeps the fence in
        // the evaluation set, but both credible fixes sit outside it.
        when(alertRepository.findAssociatedFenceIds(eq(10L), any()))
                .thenReturn(java.util.Set.of(200L));

        // DRIFT → NORMAL recovery frame outside the zone: the rebaseline must
        // not open the episode and must not write an EXIT_HELD row either.
        engine.onRebaseline(new FenceAlertContext(
                livestock, FARM, 30L, at(0, 200), at(0, 140),
                MovementState.DRIFT, MovementState.NORMAL, true, true,
                Instant.parse("2026-12-08T00:00:00Z"),
                Instant.parse("2026-12-08T00:10:00Z"), "AGENTIC_PLATFORM"));

        assertThat(zoneSpecs()).isEmpty();
        verify(flaRepo, never()).upsertExitHeld(any(), any(), any());
    }

    @Test
    void longGapOutsideWithHistoryOnlyAssociationDoesNotOpen() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        when(alertRepository.findAssociatedFenceIds(eq(10L), any()))
                .thenReturn(java.util.Set.of(200L));

        // Long-gap rebaseline (13 h) landing outside the zone: the .rebased
        // zone episode is gated exactly like the recovery frame.
        engine.onRebaseline(new FenceAlertContext(
                livestock, FARM, 30L, at(0, 200), at(0, 140),
                MovementState.NORMAL, MovementState.NORMAL, true, false,
                Instant.parse("2026-12-08T00:00:00Z"),
                Instant.parse("2026-12-08T13:00:00Z"), "AGENTIC_PLATFORM"));

        assertThat(zoneSpecs()).isEmpty();
        verify(flaRepo, never()).upsertExitHeld(any(), any(), any());
    }

    @Test
    void persistentOutsideWithoutEvidenceDoesNotOpen() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        // Association only through the EXIT_HELD-style history source; no
        // ACTIVE episode and an empty history lookup → the persistent-outside
        // open is denied (pairs with deepExit/shallowExit's HISTORY fixtures).
        when(alertRepository.findAssociatedFenceIds(eq(10L), any()))
                .thenReturn(java.util.Set.of(200L));
        when(alertRepository.findByLivestockIdAndFenceId(10L, 200L)).thenReturn(List.of());

        engine.onFix(graded(at(0, 200), at(0, 200), at(0, 200),
                Duration.ofMinutes(10), 12.5, null));

        assertThat(zoneSpecs()).isEmpty();
        verify(flaRepo, never()).upsertExitHeld(any(), any(), any());
    }

    @Test
    void dismissedEpisodeIsNotRecreatedWithoutEvidence() {
        Fence zone = zone(200L, 120, 120, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        com.smartlivestock.ranch.domain.model.Alert dismissed =
                new com.smartlivestock.ranch.domain.model.Alert(
                        FARM, 10L, 200L,
                        com.smartlivestock.ranch.domain.model.AlertType.FENCE_APPROACH,
                        Severity.WARNING, "msg");
        dismissed.setId(904L);
        dismissed.setPhase(FenceState.JUST_LEFT.name());
        dismissed.setStatus(com.smartlivestock.ranch.domain.model.AlertStatus.DISMISSED);
        when(alertRepository.findByLivestockIdAndFenceId(10L, 200L))
                .thenReturn(List.of(dismissed));
        when(alertRepository.findAssociatedFenceIds(eq(10L), any()))
                .thenReturn(java.util.Set.of(200L));
        // No port stub: the history lookup returns empty → no evidence → the
        // dismissed episode stays dismissed (same scene as the recreated case).

        engine.onFix(normal(at(0, 70), at(0, 80), Duration.ofMinutes(30)));

        assertThat(zoneSpecs()).isEmpty();
        verify(lifecycleService, never()).createIfAbsent(any());
        verify(flaRepo, never()).upsertExitHeld(any(), any(), any());
    }

    @Test
    void holdWithoutEvidenceWritesNoAssociationRow() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        // Association only from the alert history; both credible fixes sit
        // 10 m beyond the edge (below the 12.5 m threshold → held) and the
        // history lookup finds nothing → no EXIT_HELD row may be written.
        when(alertRepository.findAssociatedFenceIds(eq(10L), any()))
                .thenReturn(java.util.Set.of(200L));

        engine.onFix(graded(at(0, 90), at(0, 90), at(0, 90),
                Duration.ofMinutes(10), 12.5, 50));

        assertThat(specs).isEmpty();
        verify(flaRepo, never()).upsertExitHeld(any(), any(), any());
    }

    @Test
    void boundaryAndZonesWithoutExitAlertsNeverConsultTheEvidenceService() {
        // A fresh engine with a mocked evidence service: neither the boundary
        // aggregate path nor a silent zone (alertOnExit=false) may touch it.
        FenceEntryEvidenceService evidenceService =
                org.mockito.Mockito.mock(FenceEntryEvidenceService.class);
        AlertSuppressionService suppressionService = new AlertSuppressionService(
                suppressionRepository, fenceRepository,
                java.time.Clock.fixed(Instant.parse("2026-12-08T00:30:00Z"),
                        java.time.ZoneOffset.UTC));
        ThreeLevelFenceAlertEngine gatedEngine = new ThreeLevelFenceAlertEngine(
                fenceRepository, siteRepository, adjacencyRepository, alertRepository,
                new SignedDistanceService(), new FenceStateClassifier(), new FenceStateMachine(),
                new FenceEvaluationGate(),
                new FenceAssociationService(new SignedDistanceService(), new FenceStateClassifier()),
                flaRepo,
                new FenceAggregationService(new SignedDistanceService(), new FenceStateClassifier()),
                lifecycleService, qualityProvider, new com.fasterxml.jackson.databind.ObjectMapper(),
                suppressionService, evidenceService);

        // Boundary exit: the escape row is owned by the aggregate path —
        // the gate is scoped to zone fences (AC7).
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary));
        gatedEngine.onFix(graded(at(0, 0), at(0, 250), at(0, 250),
                Duration.ofMinutes(10), 300, null, 4.5, 6));

        // Silent zone exit: the hold returns before the gate is consulted.
        Fence silent = zone(200L, 160, 160, false);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, silent));
        gatedEngine.onFix(graded(at(0, 0), at(0, 0), at(0, 90),
                Duration.ofMinutes(10), 12.5, 50));

        org.mockito.Mockito.verifyNoInteractions(evidenceService);
    }

    // ── frame gate / threshold evolution (spec §2, #141 Task 6) ──────────

    @Test
    void poorGeometryFrameIsSkippedWithoutAnyEvaluation() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        // The identical frame without hdop opens FAR on the first pass
        // (gradedFirstExitOpensOnTheFirstFrameWithMotionEvidence); hdop = 6
        // must skip evaluation entirely — no episode, no EXIT_HELD, and the
        // engine never touches the movement state machine (P3: the consumer
        // keeps owning movementState/driftStreak).
        engine.onFix(graded(at(0, 0), at(0, 0), at(0, 200),
                Duration.ofMinutes(10), 12.5, 50, 6.0, 8));

        assertThat(specs).isEmpty();
        verify(flaRepo, never()).upsertExitHeld(any(), any(), any());
        verify(lifecycleService, never()).createIfAbsent(any());
        verify(lifecycleService, never()).resolvePhases(any(), any(), any());
    }

    @Test
    void lowSatelliteCountIsGatedToo() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        // satelliteCount < 4 gates even when hdop is absent.
        engine.onFix(graded(at(0, 0), at(0, 0), at(0, 200),
                Duration.ofMinutes(10), 12.5, 50, null, 3));

        assertThat(specs).isEmpty();
        verify(flaRepo, never()).upsertExitHeld(any(), any(), any());
        verify(lifecycleService, never()).createIfAbsent(any());
    }

    @Test
    void recoveryRebaselineWithPoorGeometryDoesNotReopen() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        // N1: a DRIFT → NORMAL trusted recovery frame outside the zone, hdop
        // = 7 — the gate must return before the rebaseline, so nothing is
        // re-established.
        engine.onRebaseline(new FenceAlertContext(
                livestock, FARM, 30L, at(0, 200), at(0, 0), at(0, 200),
                MovementState.DRIFT, MovementState.NORMAL, true, true,
                Instant.parse("2026-12-08T00:00:00Z"),
                Instant.parse("2026-12-08T00:10:00Z"), "AGENTIC_PLATFORM",
                BigDecimal.valueOf(12.5), null, BigDecimal.valueOf(7), 6));

        assertThat(specs).isEmpty();
        verify(lifecycleService, never()).createIfAbsent(any());
        verify(lifecycleService, never()).resolvePhases(eq(10L), eq(200L), any());
        verify(flaRepo, never()).upsertExitHeld(any(), any(), any());

        // Control: the same frame with unknown geometry (legacy firmware)
        // reopens FAR — proving only the geometry gate, not the rebaseline
        // path, was blocking the bad frame above.
        engine.onRebaseline(new FenceAlertContext(
                livestock, FARM, 30L, at(0, 200), at(0, 0), at(0, 200),
                MovementState.DRIFT, MovementState.NORMAL, true, true,
                Instant.parse("2026-12-08T00:00:00Z"),
                Instant.parse("2026-12-08T00:10:00Z"), "AGENTIC_PLATFORM",
                BigDecimal.valueOf(12.5), null));

        assertThat(zoneSpecs()).hasSize(1);
        assertThat(zoneSpecs().get(0).phase()).isEqualTo(FenceState.FAR);
    }

    @Test
    void hdopFactorWidensTheZoneThresholdByTier() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        // Both raw frames sit 60 m beyond the edge (FAR), accuracy 45 → base
        // threshold max(10, 10, 45) = 45 m; the 60 m excursion passes at
        // ×1.0 and fails at ×1.5 (67.5) and ×3.0 (135).
        // No steps and only 0.23 m/s implied speed (140 m in 10 min) keep the
        // graded fast path out of the picture: only the threshold moves.
        // Tier 1 (≤ 2 → ×1.0): opens via the second-consecutive-frame clause.
        engine.onFix(graded(at(0, 0), at(0, 140), at(0, 140),
                Duration.ofMinutes(10), 45, null, 1.5, 6));
        assertThat(zoneSpecs()).hasSize(1);
        specs.clear();

        // Tier boundary hdop = 2.0 is still ×1.0 → opens.
        engine.onFix(graded(at(0, 0), at(0, 140), at(0, 140),
                Duration.ofMinutes(10), 45, null, 2.0, 6));
        assertThat(zoneSpecs()).hasSize(1);
        specs.clear();

        // Tier 2 (2 < hdop ≤ 4 → ×1.5 = 67.5 m): 60 m excursion is held.
        engine.onFix(graded(at(0, 0), at(0, 140), at(0, 140),
                Duration.ofMinutes(10), 45, null, 3.0, 6));
        assertThat(zoneSpecs()).isEmpty();
        verify(flaRepo, times(1)).upsertExitHeld(FARM, 200L, 10L);
        specs.clear();

        // Tier 2 upper edge hdop = 4.0 → still held.
        engine.onFix(graded(at(0, 0), at(0, 140), at(0, 140),
                Duration.ofMinutes(10), 45, null, 4.0, 6));
        assertThat(zoneSpecs()).isEmpty();
        verify(flaRepo, times(2)).upsertExitHeld(FARM, 200L, 10L);
        specs.clear();

        // Tier 3 (4 < hdop ≤ 5 → ×3.0 = 135 m): held.
        engine.onFix(graded(at(0, 0), at(0, 140), at(0, 140),
                Duration.ofMinutes(10), 45, null, 4.5, 6));
        assertThat(zoneSpecs()).isEmpty();
        verify(flaRepo, times(3)).upsertExitHeld(FARM, 200L, 10L);
    }

    @Test
    void inflatedAccuracyParticipatesCappedAt100() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));
        // Real B3 shape (device b780 batch): E = 38.57 m.
        when(qualityProvider.estimate(30L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(38.57), "MEDIUM", "HISTORICAL_REST", 100, Instant.now()));

        // excursion 120 m, E 38.57, accuracy 300, no HDOP: uncapped the
        // threshold would be 300 m and the frame silently held; capped it is
        // max(10, 38.57, 100) = 100 → 120 > 100 and the previous raw frame
        // (130 m out, FAR) confirms via (b) → the episode opens.
        engine.onFix(graded(at(0, 0), at(0, 210), at(0, 200),
                Duration.ofMinutes(10), 300, null));

        assertThat(zoneSpecs()).hasSize(1);
        assertThat(zoneSpecs().get(0).phase()).isEqualTo(FenceState.FAR);
        verify(flaRepo, never()).upsertExitHeld(any(), any(), any());
    }

    @Test
    void boundaryThresholdCapsAccuracyButTakesNoHdopFactor() {
        // The boundary/aggregate predicate: same accuracy cap 〔B3〕, but the
        // HDOP multiplier must NOT apply — the aggregate path keeps the
        // pre-grading threshold shape (reviews H3/R1).
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary));

        // Uncapped the threshold would be max(10, 10, 300) = 300 m and the
        // 150 m excursion would be silently held; capped it is 100 m. A
        // wrongly applied zone-style ×3.0 factor (hdop 4.5) would re-block
        // it at 300 m — opening proves the cap applies and the factor does
        // not, and the previous raw frame (150 m out, FAR) satisfies (b).
        engine.onFix(graded(at(0, 0), at(0, 250), at(0, 250),
                Duration.ofMinutes(10), 300, null, 4.5, 6));

        assertThat(specs).anyMatch(spec ->
                "alert.fence.escape".equals(spec.messageKey())
                && spec.fenceId() != null && spec.fenceId() == 100L
                && spec.phase() == FenceState.FAR);
    }

    @Test
    void intervalSpeedEvidenceOpensTheGradedFastPath() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        // No step counter; 200 m in 10 min = 0.33 m/s inside the 5–30 min
        // window → the speed evidence replaces the steps; accuracy 12.5
        // passes the admission → the graded clause opens FAR on frame 1.
        engine.onFix(graded(at(0, 0), at(0, 0), at(0, 200),
                Duration.ofMinutes(10), 12.5, null));

        assertThat(zoneSpecs()).hasSize(1);
        assertThat(zoneSpecs().get(0).phase()).isEqualTo(FenceState.FAR);
        verify(flaRepo, never()).upsertExitHeld(any(), any(), any());
    }

    @Test
    void speedEvidenceOutsideItsWindowDoesNotOpenTheFastPath() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        // 45 min interval: 0.07 m/s and outside the 5–30 min window → no
        // speed evidence → the same deep excursion is held, EXIT_HELD written.
        engine.onFix(graded(at(0, 0), at(0, 0), at(0, 200),
                Duration.ofMinutes(45), 12.5, null));
        assertThat(zoneSpecs()).isEmpty();
        verify(flaRepo, times(1)).upsertExitHeld(FARM, 200L, 10L);

        // 2 min interval: 1.67 m/s but below the 5 min floor (jitter over-
        // states it) → still no evidence, still held.
        engine.onFix(graded(at(0, 0), at(0, 0), at(0, 200),
                Duration.ofMinutes(2), 12.5, null));
        assertThat(zoneSpecs()).isEmpty();
        verify(flaRepo, times(2)).upsertExitHeld(FARM, 200L, 10L);
    }

    @Test
    void fastPathAdmitsHighAccuracyWhenHdopIsGood() {
        Fence zone = zone(200L, 160, 160, true);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(homeBoundary, zone));

        // accuracy 150 + hdop 1.5: the raw-accuracy admission fails (150 >
        // 100) but the HDOP alternative passes (≤ 4), and the (a) threshold
        // stays capped at 100 < 120 excursion → the graded clause opens on
        // frame 1. With hdop null the identical frame is held (see
        // gradedExitNeedsUsableAccuracy) — admission and cap are two logics.
        engine.onFix(graded(at(0, 0), at(0, 0), at(0, 200),
                Duration.ofMinutes(10), 150, 50, 1.5, 6));

        assertThat(zoneSpecs()).hasSize(1);
        assertThat(zoneSpecs().get(0).phase()).isEqualTo(FenceState.FAR);
    }

    private record AlertSpecMessageKey(String key) {
        AlertSpecMessageKey(FenceAlertLifecycleService.AlertSpec spec) {
            this(spec.messageKey());
        }
    }

    private FenceAlertContext normalWithRaw(GpsCoordinate previous, GpsCoordinate previousRaw,
                                            GpsCoordinate current, Duration elapsed) {
        Instant previousAt = Instant.parse("2026-12-08T00:00:00Z");
        return new FenceAlertContext(livestock, FARM, 30L, current, previous, previousRaw,
                MovementState.NORMAL, MovementState.NORMAL, true, true,
                previousAt, previousAt.plus(elapsed), "AGENTIC_PLATFORM", null);
    }

    private FenceAlertContext normal(GpsCoordinate previous, GpsCoordinate current, Duration elapsed) {
        Instant previousAt = Instant.parse("2026-12-08T00:00:00Z");
        return new FenceAlertContext(livestock, FARM, 30L, current, previous,
                MovementState.NORMAL, MovementState.NORMAL, true, true,
                previousAt, previousAt.plus(elapsed), "AGENTIC_PLATFORM");
    }

    /** Graded context: raw previous fix, accuracy and step evidence supplied. */
    private FenceAlertContext graded(GpsCoordinate previous, GpsCoordinate previousRaw,
                                     GpsCoordinate current, Duration elapsed,
                                     double accuracy, Integer stepNumber) {
        return graded(previous, previousRaw, current, elapsed, accuracy, stepNumber, null, null);
    }

    /** Graded context with GNSS quality (#141): hdop / satelliteCount supplied. */
    private FenceAlertContext graded(GpsCoordinate previous, GpsCoordinate previousRaw,
                                     GpsCoordinate current, Duration elapsed,
                                     double accuracy, Integer stepNumber,
                                     Double hdop, Integer satelliteCount) {
        Instant previousAt = Instant.parse("2026-12-08T00:00:00Z");
        return new FenceAlertContext(livestock, FARM, 30L, current, previous, previousRaw,
                MovementState.NORMAL, MovementState.NORMAL, true, true,
                previousAt, previousAt.plus(elapsed), "AGENTIC_PLATFORM",
                BigDecimal.valueOf(accuracy), stepNumber,
                hdop == null ? null : BigDecimal.valueOf(hdop), satelliteCount);
    }

    /** Specs on the zone fixture (fence 200) — the home boundary legitimately emits its own rows. */
    private java.util.List<FenceAlertLifecycleService.AlertSpec> zoneSpecs() {
        return specs.stream()
                .filter(spec -> spec.fenceId() != null && spec.fenceId() == 200L)
                .toList();
    }

    private FenceAlertLifecycleService.AlertSpec specOnFence(long fenceId) {
        return specs.stream()
                .filter(spec -> spec.fenceId() != null && spec.fenceId() == fenceId)
                .findFirst()
                .orElseThrow(() -> new AssertionError("No alert spec for fence " + fenceId));
    }

    /** ACTIVE suppression row shaped like the Task 2 dismiss entry writes it. */
    private AlertSuppression zoneSuppression(FenceState phase, Severity severity) {
        AlertSuppression suppression = new AlertSuppression();
        suppression.setFarmId(FARM);
        suppression.setAlertType(AlertType.FENCE_APPROACH);
        suppression.setLivestockId(10L);
        suppression.setFenceId(200L);
        suppression.setScene("ZONE");
        suppression.setScopeKey("FENCE|l10|f200|sZONE");
        suppression.setSuppressedPhaseRank(phase.ordinal());
        suppression.setSuppressedSeverity(severity);
        return suppression;
    }

    private Fence boundary(long id, long siteId, double lat, double lng, double size) {
        Fence fence = square(id, siteId, lat, lng, size, size, "boundary");
        fence.setAlertOnExit(true);
        return fence;
    }

    private Fence zone(long id, double width, double height, boolean alertOnExit) {
        Fence fence = square(id, HOME_SITE, LAT, LNG, width, height, "sub");
        fence.setAlertOnExit(alertOnExit);
        return fence;
    }

    private Fence square(long id, long siteId, double lat, double lng,
                         double widthM, double heightM, String type) {
        double dLat = heightM / LocalMetricProjection.METERS_PER_DEGREE_LAT;
        double dLng = widthM / (LocalMetricProjection.METERS_PER_DEGREE_LAT
                * Math.cos(Math.toRadians(lat)));
        Fence fence = new Fence();
        fence.setId(id);
        fence.setFarmId(FARM);
        fence.setSiteId(siteId);
        fence.setFenceType(type);
        fence.setName(type + "-" + id);
        fence.setVertices(List.of(
                point(lat - dLat / 2, lng - dLng / 2),
                point(lat - dLat / 2, lng + dLng / 2),
                point(lat + dLat / 2, lng + dLng / 2),
                point(lat + dLat / 2, lng - dLng / 2)));
        fence.setBufferDistance(50);
        fence.enable();
        return fence;
    }

    private static Site site(long id) {
        Site site = new Site(FARM, "site-" + id);
        site.setId(id);
        return site;
    }

    /** Position offset by meters: north/east from the fixture centre. */
    private static GpsCoordinate at(double northM, double eastM) {
        double lat = LAT + northM / LocalMetricProjection.METERS_PER_DEGREE_LAT;
        double lng = offsetLng(eastM);
        return point(lat, lng);
    }

    private static double offsetLng(double eastM) {
        return LNG + eastM / (LocalMetricProjection.METERS_PER_DEGREE_LAT
                * Math.cos(Math.toRadians(LAT)));
    }

    private static GpsCoordinate point(double lat, double lng) {
        return new GpsCoordinate(BigDecimal.valueOf(lat), BigDecimal.valueOf(lng));
    }
}
