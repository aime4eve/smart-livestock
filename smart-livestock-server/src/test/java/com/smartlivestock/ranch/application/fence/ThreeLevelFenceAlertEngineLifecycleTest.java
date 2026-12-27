package com.smartlivestock.ranch.application.fence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.quality.DeviceQualityProvider;
import com.smartlivestock.ranch.application.quality.QualityEstimate;
import com.smartlivestock.ranch.application.service.AlertSuppressionService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertSuppression;
import com.smartlivestock.ranch.domain.model.AlertStatus;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * P2 T9–T12 review H1/M1: the engine and the REAL lifecycle service wired
 * together over an in-memory alert store. The engine unit test mocks the
 * lifecycle, which is exactly why the zone-FAR sweep interaction slipped
 * through; this test locks the two together.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ThreeLevelFenceAlertEngineLifecycleTest {

    private static final double LAT = 28.240;
    private static final double LNG = 112.840;
    private static final long FARM = 1L;
    private static final long SITE = 1L;

    @Mock private FenceRepository fenceRepository;
    @Mock private SiteRepository siteRepository;
    @Mock private SiteAdjacencyRepository adjacencyRepository;
    @Mock private AlertRepository alertRepository;
    @Mock private DeviceQualityProvider qualityProvider;
    @Mock private com.smartlivestock.ranch.application.signal.SignalRevisionService revisionService;
    @Mock private AlertSuppressionRepository suppressionRepository;
    @Mock private IoTQueryPort ioTQueryPort;

    private ThreeLevelFenceAlertEngine engine;
    private Livestock livestock;
    private final List<Alert> store = new ArrayList<>();
    private long nextId = 1;

    @BeforeEach
    void setUp() {
        FenceAlertLifecycleService lifecycle = new FenceAlertLifecycleService(
                alertRepository, revisionService, event -> { });
        AlertSuppressionService suppressionService = new AlertSuppressionService(
                suppressionRepository, fenceRepository,
                java.time.Clock.fixed(Instant.parse("2026-12-08T00:30:00Z"),
                        java.time.ZoneOffset.UTC));
        // Real evidence service (issue #140) over the in-memory-backed
        // alertRepository mock; Mockito returns empty lists by default, i.e.
        // no history fixes.
        FenceEntryEvidenceService evidenceService = new FenceEntryEvidenceService(
                new FenceAssociationService(new SignedDistanceService(), new FenceStateClassifier()),
                alertRepository, ioTQueryPort);
        engine = new ThreeLevelFenceAlertEngine(
                fenceRepository, siteRepository, adjacencyRepository, alertRepository,
                new SignedDistanceService(), new FenceStateClassifier(), new FenceStateMachine(),
                new FenceEvaluationGate(),
                new FenceAssociationService(new SignedDistanceService(), new FenceStateClassifier()),
                org.mockito.Mockito.mock(
                        com.smartlivestock.ranch.domain.repository.FenceLivestockAssociationRepository.class),
                new FenceAggregationService(new SignedDistanceService(), new FenceStateClassifier()),
                lifecycle, qualityProvider, new ObjectMapper(), suppressionService,
                evidenceService);

        livestock = new Livestock(FARM, "C001", "ANGUS", "FEMALE", null, null);
        livestock.setId(10L);
        livestock.setSiteId(SITE);

        when(siteRepository.findByFarmIdAndStatus(FARM, "ACTIVE"))
                .thenReturn(List.of(site()));
        when(adjacencyRepository.findAdjacentSiteIds(any(), any())).thenReturn(Set.of());
        when(qualityProvider.estimate(30L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(10), "HIGH", "HISTORICAL_REST", 100, Instant.now()));

        lenient().when(alertRepository.save(any(Alert.class))).thenAnswer(invocation -> {
            Alert alert = invocation.getArgument(0);
            if (alert.getCreatedAt() == null) {
                alert.setCreatedAt(Instant.now());
            }
            if (alert.getId() == null) {
                alert.setId(nextId++);
                store.add(alert);
            }
            return alert;
        });
        lenient().when(alertRepository.findByLivestockIdAndTypeAndStatus(any(), any(), any()))
                .thenAnswer(invocation -> store.stream()
                        .filter(a -> a.getLivestockId().equals(invocation.getArgument(0)))
                        .filter(a -> a.getType() == invocation.getArgument(1))
                        .filter(a -> a.getStatus() == invocation.getArgument(2))
                        .toList());
        lenient().when(alertRepository.findActiveFenceAlerts(10L))
                .thenAnswer(invocation -> store.stream()
                        .filter(a -> a.getStatus() == AlertStatus.ACTIVE)
                        .toList());
        lenient().when(alertRepository.findAssociatedFenceIds(eq(10L), any()))
                .thenAnswer(invocation -> store.stream()
                        .filter(a -> a.getStatus() == AlertStatus.ACTIVE
                                || (a.getCreatedAt() != null
                                && !a.getCreatedAt().isBefore((Instant) invocation.getArgument(1))))
                        .map(Alert::getFenceId)
                        .filter(java.util.Objects::nonNull)
                        .collect(java.util.stream.Collectors.toSet()));
        lenient().when(alertRepository.findByLivestockIdAndFenceId(any(), any()))
                .thenAnswer(invocation -> store.stream()
                        .filter(a -> a.getLivestockId().equals(invocation.getArgument(0)))
                        .filter(a -> java.util.Objects.equals(a.getFenceId(), invocation.getArgument(1)))
                        .toList());
        lenient().when(alertRepository.findByFenceIdAndStatus(any(), any()))
                .thenAnswer(invocation -> store.stream()
                        .filter(a -> java.util.Objects.equals(a.getFenceId(), invocation.getArgument(0)))
                        .filter(a -> a.getStatus() == invocation.getArgument(1))
                        .toList());
    }

    @Test
    void zoneFarSurvivesTheAggregateReconciliation() {
        Fence boundary = boundary(100L, 400);
        Fence zone = zone(200L, 100);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(boundary, zone));

        // From the zone centre to 150 m east: 100 m outside the 100 m zone,
        // still inside the 400 m home boundary (so the aggregate is SAFE).
        engine.onFix(normal(at(0, 0), at(0, 150)));

        List<Alert> zoneRows = store.stream()
                .filter(a -> a.getFenceId() != null && a.getFenceId() == 200L)
                .toList();
        assertThat(zoneRows).hasSize(1);
        assertThat(zoneRows.get(0).getStatus()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(zoneRows.get(0).getPhase()).isEqualTo(FenceState.FAR.name());
        assertThat(zoneRows.get(0).getMessageKey()).isEqualTo("alert.fence.escape");
    }

    @Test
    void dismissedBoundaryAggregateIsRebuiltWithoutAGhostApproachRow() {
        Fence boundary = boundary(100L, 400);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(boundary));

        engine.onFix(normal(at(0, 0), at(0, 300)));
        Alert escape = store.stream()
                .filter(a -> a.getStatus() == AlertStatus.ACTIVE)
                .findFirst()
                .orElseThrow();
        assertThat(escape.getMessageKey()).isEqualTo("alert.fence.escape");
        escape.setStatus(AlertStatus.DISMISSED);

        engine.onFix(normal(at(0, 300), at(0, 310)));

        List<Alert> active = store.stream()
                .filter(a -> a.getStatus() == AlertStatus.ACTIVE)
                .toList();
        // N1: exactly one aggregate row; no boundaryApproach ghost.
        assertThat(active).hasSize(1);
        assertThat(active.get(0).getMessageKey()).isEqualTo("alert.fence.escape");
    }

    @Test
    void dismissedBoundaryJustLeftAggregateIsRebuiltWithoutAGhostRow() {
        Fence boundary = boundary(100L, 400);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(boundary));

        engine.onFix(normal(at(0, 0), at(0, 220)));
        Alert justLeft = store.stream()
                .filter(a -> a.getStatus() == AlertStatus.ACTIVE)
                .findFirst()
                .orElseThrow();
        assertThat(justLeft.getPhase()).isEqualTo(FenceState.JUST_LEFT.name());
        assertThat(justLeft.getMessageKey()).isEqualTo("alert.fence.escape");
        justLeft.setStatus(AlertStatus.DISMISSED);

        engine.onFix(normal(at(0, 220), at(0, 230)));

        List<Alert> active = store.stream()
                .filter(a -> a.getStatus() == AlertStatus.ACTIVE)
                .toList();
        assertThat(active).hasSize(1);
        assertThat(active.get(0).getMessageKey()).isEqualTo("alert.fence.escape");
    }

    @Test
    void dismissedZoneEpisodeIsRecreated() {
        Fence boundary = boundary(100L, 400);
        Fence zone = zone(200L, 100);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(boundary, zone));
        // Issue #140: on the second frame both credible fixes sit outside, so
        // the re-creation is licensed by the recent inside history (HISTORY).
        GpsCoordinate inside = at(0, 0);
        when(ioTQueryPort.findGpsFixesInBoxForLivestock(eq(10L), any(), any(),
                any(), any(), any(), any()))
                .thenReturn(List.of(new GpsFixSample(inside.latitude(), inside.longitude(),
                        null, null, null, Instant.parse("2026-12-08T00:00:00Z"))));

        engine.onFix(normal(at(0, 0), at(0, 60)));
        Alert first = store.get(0);
        assertThat(first.getPhase()).isEqualTo(FenceState.JUST_LEFT.name());
        first.setStatus(AlertStatus.DISMISSED);

        engine.onFix(normal(at(0, 60), at(0, 70)));

        List<Alert> active = store.stream()
                .filter(a -> a.getStatus() == AlertStatus.ACTIVE)
                .filter(a -> a.getFenceId() != null && a.getFenceId() == 200L)
                .toList();
        assertThat(active).hasSize(1);
        assertThat(active.get(0).getId()).isNotEqualTo(first.getId());
    }

    // ── dismiss = silence (plan Task 3, spec §2.2) ───────────────────────

    @Test
    void dismissedZoneEpisodeStaysSilencedOnceSuppressed() {
        Fence boundary = boundary(100L, 400);
        Fence zone = zone(200L, 100);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(boundary, zone));

        engine.onFix(normal(at(0, 0), at(0, 60)));
        Alert first = store.get(0);
        assertThat(first.getPhase()).isEqualTo(FenceState.JUST_LEFT.name());
        first.setStatus(AlertStatus.DISMISSED);
        // The dismiss entry (Task 2) registered this scope — from now on the
        // same-phase re-creation stays silent instead of bouncing back.
        when(suppressionRepository.findActiveByLivestockAndFence(10L, 200L))
                .thenReturn(List.of(zoneSuppression(FenceState.JUST_LEFT, Severity.WARNING)));

        engine.onFix(normal(at(0, 60), at(0, 70)));

        List<Alert> active = store.stream()
                .filter(a -> a.getStatus() == AlertStatus.ACTIVE)
                .filter(a -> a.getFenceId() != null && a.getFenceId() == 200L)
                .toList();
        assertThat(active).isEmpty();
    }

    @Test
    void escalationToFarStillCreatesWhileJustLeftIsSilenced() {
        Fence boundary = boundary(100L, 400);
        Fence zone = zone(200L, 100);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(boundary, zone));
        when(suppressionRepository.findActiveByLivestockAndFence(10L, 200L))
                .thenReturn(List.of(zoneSuppression(FenceState.JUST_LEFT, Severity.WARNING)));

        // 100 m past the zone edge: FAR outranks the silenced JUST_LEFT.
        engine.onFix(normal(at(0, 0), at(0, 150)));

        List<Alert> active = store.stream()
                .filter(a -> a.getStatus() == AlertStatus.ACTIVE)
                .filter(a -> a.getFenceId() != null && a.getFenceId() == 200L)
                .toList();
        assertThat(active).hasSize(1);
        assertThat(active.get(0).getPhase()).isEqualTo(FenceState.FAR.name());
    }

    // ── fixtures ────────────────────────────────────────────────────────

    private FenceAlertContext normal(GpsCoordinate previous, GpsCoordinate current) {
        Instant start = Instant.parse("2026-12-08T00:00:00Z");
        return new FenceAlertContext(livestock, FARM, 30L, current, previous,
                MovementState.NORMAL, MovementState.NORMAL, true, true,
                start, start.plus(Duration.ofMinutes(30)), "AGENTIC_PLATFORM");
    }

    private static Site site() {
        Site site = new Site(FARM, "home");
        site.setId(SITE);
        return site;
    }

    private Fence boundary(long id, double size) {
        Fence fence = square(id, size, "boundary");
        fence.setAlertOnExit(true);
        return fence;
    }

    /** ACTIVE suppression row shaped like the Task 2 dismiss entry writes it. */
    private AlertSuppression zoneSuppression(FenceState phase, Severity severity) {
        AlertSuppression suppression = new AlertSuppression();
        suppression.setFarmId(FARM);
        suppression.setAlertType(com.smartlivestock.ranch.domain.model.AlertType.FENCE_APPROACH);
        suppression.setLivestockId(10L);
        suppression.setFenceId(200L);
        suppression.setScene("ZONE");
        suppression.setScopeKey("FENCE|l10|f200|sZONE");
        suppression.setSuppressedPhaseRank(phase.ordinal());
        suppression.setSuppressedSeverity(severity);
        return suppression;
    }

    private Fence zone(long id, double size) {
        Fence fence = square(id, size, "sub");
        fence.setAlertOnExit(true);
        return fence;
    }

    private Fence square(long id, double sizeM, String type) {
        double half = sizeM / 2 / LocalMetricProjection.METERS_PER_DEGREE_LAT;
        double halfLng = sizeM / 2 / (LocalMetricProjection.METERS_PER_DEGREE_LAT
                * Math.cos(Math.toRadians(LAT)));
        Fence fence = new Fence();
        fence.setId(id);
        fence.setFarmId(FARM);
        fence.setSiteId(SITE);
        fence.setFenceType(type);
        fence.setName(type + "-" + id);
        fence.setVertices(List.of(
                point(LAT - half, LNG - halfLng),
                point(LAT - half, LNG + halfLng),
                point(LAT + half, LNG + halfLng),
                point(LAT + half, LNG - halfLng)));
        fence.setBufferDistance(50);
        fence.enable();
        return fence;
    }

    private static GpsCoordinate at(double northM, double eastM) {
        double lat = LAT + northM / LocalMetricProjection.METERS_PER_DEGREE_LAT;
        double lng = LNG + eastM / (LocalMetricProjection.METERS_PER_DEGREE_LAT
                * Math.cos(Math.toRadians(LAT)));
        return point(lat, lng);
    }

    private static GpsCoordinate point(double lat, double lng) {
        return new GpsCoordinate(BigDecimal.valueOf(lat), BigDecimal.valueOf(lng));
    }
}
