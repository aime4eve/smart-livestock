package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.application.quality.DeviceQualityProvider;
import com.smartlivestock.ranch.application.quality.QualityEstimate;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.model.Site;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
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

    private ThreeLevelFenceAlertEngine engine;
    private Livestock livestock;
    private final java.util.List<FenceAlertLifecycleService.AlertSpec> specs =
            new java.util.ArrayList<>();

    private Fence homeBoundary;

    @BeforeEach
    void setUp() {
        engine = new ThreeLevelFenceAlertEngine(
                fenceRepository, siteRepository, adjacencyRepository, alertRepository,
                new SignedDistanceService(), new FenceStateClassifier(), new FenceStateMachine(),
                new FenceEvaluationGate(),
                new FenceAssociationService(new SignedDistanceService(), new FenceStateClassifier()),
                flaRepo,
                new FenceAggregationService(new SignedDistanceService(), new FenceStateClassifier()),
                lifecycleService, qualityProvider, new com.fasterxml.jackson.databind.ObjectMapper());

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

        engine.onFix(normal(at(0, 70), at(0, 80), Duration.ofMinutes(30)));

        FenceAlertLifecycleService.AlertSpec zoneSpec = specOnFence(200L);
        assertThat(zoneSpec.phase()).isEqualTo(FenceState.JUST_LEFT);
        assertThat(zoneSpec.messageKey()).isEqualTo("alert.fence.zoneExit");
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

    // ── exit-alert grading (design 2026-12-16 §3, v3) ────────────────────
    // Fixture: E = 10 m (setUp stub), so (a) threshold = max(10, E, accuracy)
    // and graded distance = max(2E, 30) = 30 m. Big zone = 160×160 m: centre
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

        // Frame 1: no step evidence, previous raw inside → held, EXIT_HELD written.
        engine.onFix(graded(at(0, 0), at(0, 0), at(0, 200),
                Duration.ofMinutes(10), 12.5, null));
        assertThat(zoneSpecs()).isEmpty();
        verify(flaRepo, times(1)).upsertExitHeld(FARM, 200L, 10L);

        // Frame 2: previous credible and previous raw are both the outside fix —
        // association comes from the EXIT_HELD row frame 1 just wrote, and the
        // persistent-outside branch opens the FAR episode (§3.1).
        when(flaRepo.findFenceIdsByLivestockSince(eq(10L), any()))
                .thenReturn(java.util.Set.of(200L));
        when(alertRepository.findByLivestockIdAndFenceId(10L, 200L)).thenReturn(List.of());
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

        // accuracy 150 m: (a) itself fails (120 ≤ 150) → held, no spec at all.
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
        Instant previousAt = Instant.parse("2026-12-08T00:00:00Z");
        return new FenceAlertContext(livestock, FARM, 30L, current, previous, previousRaw,
                MovementState.NORMAL, MovementState.NORMAL, true, true,
                previousAt, previousAt.plus(elapsed), "AGENTIC_PLATFORM",
                BigDecimal.valueOf(accuracy), stepNumber);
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
