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
                org.mockito.Mockito.mock(
                        com.smartlivestock.ranch.domain.repository.FenceLivestockAssociationRepository.class),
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
