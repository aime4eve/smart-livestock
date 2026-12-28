package com.smartlivestock.ranch.infrastructure.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.fence.FenceAggregationService;
import com.smartlivestock.ranch.application.fence.FenceAlertLifecycleService;
import com.smartlivestock.ranch.application.fence.FenceAssociationService;
import com.smartlivestock.ranch.application.fence.FenceEntryEvidenceService;
import com.smartlivestock.ranch.application.fence.FenceEvaluationGate;
import com.smartlivestock.ranch.application.quality.DeviceQualityProvider;
import com.smartlivestock.ranch.application.quality.QualityEstimate;
import com.smartlivestock.ranch.application.service.MovementProfileService;
import com.smartlivestock.ranch.application.signal.SignalLocationProjectionService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.ranch.domain.port.dto.GpsFixSample;
import com.smartlivestock.ranch.domain.port.dto.InstallationInfo;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.ranch.domain.repository.FenceLivestockAssociationRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceStateClassifier;
import com.smartlivestock.ranch.domain.service.FenceStateMachine;
import com.smartlivestock.ranch.domain.service.SignedDistanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Issue #140 consumer-level replay: the real 2026-12-17 incident sequence of
 * livestock 666 (device 307) is fed frame by frame through the REAL
 * {@link GpsLogEventConsumer} and the REAL {@link
 * com.smartlivestock.ranch.application.fence.ThreeLevelFenceAlertEngine}
 * (real JTS geometry / classifier / state machine / evaluation gate /
 * association / aggregation and the REAL {@link FenceEntryEvidenceService};
 * only repositories and ports are mocked). Structure follows
 * {@link GpsLogEventConsumerHistoricalReplayTest}.
 *
 * <p>The fixture rows come from the device's real 7-day GPS export, thinned
 * and shifted by one fixed offset (lat +0.3, lng +0.4): every containment and
 * distance is preserved, the real paddock is not disclosed. The 12 incident
 * frames are replayed against two substitute 50 m-buffer zone contours
 * ({@link Issue140ReplayFixture}):</p>
 *
 * <ul>
 *   <li><b>STAND_IN</b> — stands in for fence 22 after it was moved away: no
 *       fixture row ever enters its outline or buffer (closest ~174 m). The
 *       defect was that the engine still opened a new zone-exit episode for
 *       the animal; with the #140 evidence gate every open attempt must be
 *       denied (no history entry, no active episode, position never
 *       inside).</li>
 *   <li><b>CONTROL</b> — the rectangle drawn around the animal's resting
 *       cluster: history frames and incident frames 1-7, 10, 11 are inside,
 *       frame 8 is ~172 m beyond the edge, frames 9 and 12 are the ~5 km
 *       drift points.</li>
 * </ul>
 *
 * <p>Why incident frame 8 (06:45:55) is HELD under CONTROL: its 172 m
 * excursion passes the confirmation threshold max(10, E=93.94, accuracy
 * 12.5) = 93.94 m, but stays below the graded-first-frame floor
 * max(2E, 30) = 187.88 m, and the previous raw frame is inside — so the
 * episode is not confirmed and the hold path writes one EXIT_HELD
 * association row instead of an alert.</p>
 *
 * <p>Model assumptions (mocked ports): the animal has zone-exit alert
 * history on the fence under test within the 7-day association window
 * ({@code findAssociatedFenceIds} returns exactly that fence) but NO active
 * episode ({@code findByLivestockIdAndFenceId} is empty) and no
 * association-table rows ({@code findFenceIdsByLivestockSince} empty) —
 * i.e. association and evidence come only from history, never from an
 * in-progress episode or a held row.</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GpsLogEventConsumerIssue140ReplayTest {

    private static final long FARM = 1L;
    /** Livestock 666 of the incident. */
    private static final long LIVESTOCK = 113L;
    /** Device 307 of the incident. */
    private static final long DEVICE = 307L;
    /** The substitute zone fence under test (id arbitrary, farm has no other fence). */
    private static final long FENCE = 400L;
    /** device_gps_quality of device 307 at the incident (2026-12-16 record). */
    private static final BigDecimal E_METERS = new BigDecimal("93.94");

    @Mock private IoTQueryPort ioTQueryPort;
    @Mock private LivestockRepository livestockRepository;
    @Mock private IdentityQueryPort identityQueryPort;
    @Mock private AlertRepository alertRepository;
    @Mock private FenceRepository fenceRepository;
    @Mock private SignalLocationProjectionService locationProjectionService;
    @Mock private SignalRevisionService signalRevisionService;
    @Mock private LivestockMovementLogRepository movementLogRepository;
    @Mock private MovementProfileService movementProfileService;
    @Mock private DeviceGpsQualityRepository qualityRepository;
    @Mock private DeviceQualityProvider qualityProvider;
    @Mock private FenceLivestockAssociationRepository flaRepo;
    @Mock private FenceAlertLifecycleService lifecycleService;

    private final List<FenceAlertLifecycleService.AlertSpec> specs = new java.util.ArrayList<>();
    private GpsLogEventConsumer consumer;
    private Fence zoneFence;

    @BeforeEach
    void setUp() {
        var associationService = new FenceAssociationService(new SignedDistanceService(),
                new FenceStateClassifier());
        var suppressionService = org.mockito.Mockito.mock(
                com.smartlivestock.ranch.application.service.AlertSuppressionService.class);
        // Real evidence service (issue #140) over the shared alertRepository /
        // ioTQueryPort mocks — the gate under test runs for real.
        var evidenceService = new FenceEntryEvidenceService(
                associationService, alertRepository, ioTQueryPort);
        var threeLevel = new com.smartlivestock.ranch.application.fence.ThreeLevelFenceAlertEngine(
                fenceRepository, mockSiteRepo(), mockAdjacency(), alertRepository,
                new SignedDistanceService(), new FenceStateClassifier(), new FenceStateMachine(),
                new FenceEvaluationGate(), associationService, flaRepo,
                new FenceAggregationService(new SignedDistanceService(), new FenceStateClassifier()),
                lifecycleService, qualityProvider, new ObjectMapper(), suppressionService,
                evidenceService);
        var legacy = new com.smartlivestock.ranch.application.fence.LegacyFenceAlertEngine(
                fenceRepository, alertRepository, event -> { }, signalRevisionService,
                new com.smartlivestock.ranch.domain.service.FenceBreachDetector(), new ObjectMapper(),
                suppressionService);
        consumer = new GpsLogEventConsumer(new ObjectMapper(), ioTQueryPort, livestockRepository,
                identityQueryPort, List.of(legacy, threeLevel), locationProjectionService,
                movementLogRepository, movementProfileService, qualityRepository);

        lenient().when(identityQueryPort.findFarmById(FARM)).thenReturn(Optional.of(
                new FarmInfo(FARM, 1L, "HKT Main Ranch", null, null, "THREE_LEVEL")));
        lenient().when(lifecycleService.createIfAbsent(any())).thenAnswer(inv -> {
            specs.add(inv.getArgument(0));
            return null;
        });
        lenient().when(movementProfileService.thresholdFor(any(Livestock.class))).thenReturn(5.0);
        lenient().when(livestockRepository.save(any(Livestock.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(movementLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(locationProjectionService.projectCurrentFix(
                anyLong(), anyLong(), anyLong(), any(), any(), any(), any(), any())).thenReturn(true);
        // Model assumption: no association-table rows — association comes only
        // from the alert history stubbed below (see class javadoc).
        lenient().when(flaRepo.findFenceIdsByLivestockSince(anyLong(), any()))
                .thenReturn(java.util.Set.of());
        lenient().when(alertRepository.findFenceAlertsCreatedSince(anyLong(), any()))
                .thenReturn(List.of());
        // Model assumption: recent zone-exit alert history on the fence under
        // test (7-day window), nothing else — this is the association source.
        lenient().when(alertRepository.findAssociatedFenceIds(anyLong(), any()))
                .thenReturn(java.util.Set.of(FENCE));
        // Model assumption: no in-progress episode on the fence, so the
        // evidence gate decides on position / history only.
        lenient().when(alertRepository.findByLivestockIdAndFenceId(anyLong(), anyLong()))
                .thenReturn(List.of());
        // The fixture export carries no step/acceleration evidence.
        lenient().when(ioTQueryPort.findMotionEvidence(eq(DEVICE), any(), anyInt()))
                .thenReturn(Optional.empty());
        exposeFixtureRowsAsHistoryEvidence();
    }

    // ── fixtures ─────────────────────────────────────────────────────────

    private com.smartlivestock.ranch.domain.repository.SiteRepository mockSiteRepo() {
        var repo = org.mockito.Mockito.mock(com.smartlivestock.ranch.domain.repository.SiteRepository.class);
        var site = new com.smartlivestock.ranch.domain.model.Site(FARM, "site-1");
        site.setId(1L);
        lenient().when(repo.findByFarmIdAndStatus(FARM, "ACTIVE")).thenReturn(List.of(site));
        return repo;
    }

    private com.smartlivestock.ranch.domain.repository.SiteAdjacencyRepository mockAdjacency() {
        var repo = org.mockito.Mockito.mock(com.smartlivestock.ranch.domain.repository.SiteAdjacencyRepository.class);
        lenient().when(repo.findAdjacentSiteIds(anyLong(), anyLong())).thenReturn(java.util.Set.of());
        return repo;
    }

    /** Livestock 666 / device 307 resting on the last pre-incident history frame. */
    private Livestock livestockAtRest() {
        Livestock l = new Livestock(FARM, "666", "ANGUS", "FEMALE", null, null);
        l.setId(LIVESTOCK);
        l.setSiteId(1L);
        l.setMovementState(MovementState.NORMAL);
        // Production state after the 7-day export was processed: the credible
        // position and the raw latest fix both rest on the last history frame
        // (2026-12-17T05:16:56Z). Without the raw fix the first incident frame
        // would take the engine's legacy null-previousRaw branch that no live
        // frame ever takes.
        Issue140ReplayFixture.GpsFix rest = last(Issue140ReplayFixture.history());
        l.reconstitutePosition(rest.latitude(), rest.longitude(), rest.recordedAt());
        l.reconstituteLastFix(rest.latitude(), rest.longitude(), rest.recordedAt());
        return l;
    }

    private static Issue140ReplayFixture.GpsFix last(List<Issue140ReplayFixture.GpsFix> rows) {
        return rows.get(rows.size() - 1);
    }

    /** The zone fence under test: sub fence, alertOnExit, 50 m buffer, home site. */
    private Fence zoneFence(List<GpsCoordinate> vertices) {
        Fence f = new Fence();
        f.setId(FENCE);
        f.setFarmId(FARM);
        f.setSiteId(1L);
        f.setFenceType("sub");
        f.setBufferDistance(50);
        f.setAlertOnExit(true);
        f.setVertices(vertices);
        f.enable();
        return f;
    }

    private void seedDevice(Livestock livestock) {
        lenient().when(livestockRepository.findByIdForUpdate(LIVESTOCK))
                .thenReturn(Optional.of(livestock));
        lenient().when(ioTQueryPort.findActiveInstallation(DEVICE))
                .thenReturn(Optional.of(new InstallationInfo(FARM, DEVICE, LIVESTOCK)));
        DeviceGpsQuality q = new DeviceGpsQuality();
        q.setEP95M(E_METERS);
        lenient().when(qualityRepository.findById(DEVICE)).thenReturn(Optional.of(q));
        lenient().when(qualityProvider.estimate(DEVICE)).thenReturn(new QualityEstimate(
                E_METERS, "MEDIUM", "HISTORICAL_REST", 100, Instant.now()));
    }

    /**
     * The evidence service's history lookup reads the fixture's own rows
     * through the padded bounding box: every fixture row (7-day history or an
     * already-fed incident frame) within the requested window and box counts,
     * mapped to {@link GpsFixSample} with the row's accuracy (hdop /
     * satelliteCount null like the source cells, never excluded).
     */
    private void exposeFixtureRowsAsHistoryEvidence() {
        List<Issue140ReplayFixture.GpsFix> rows = Issue140ReplayFixture.all();
        lenient().when(ioTQueryPort.findGpsFixesInBoxForLivestock(anyLong(), any(), any(),
                any(), any(), any(), any())).thenAnswer(inv -> {
            Instant from = inv.getArgument(1, Instant.class);
            Instant to = inv.getArgument(2, Instant.class);
            BigDecimal latMin = inv.getArgument(3, BigDecimal.class);
            BigDecimal latMax = inv.getArgument(4, BigDecimal.class);
            BigDecimal lngMin = inv.getArgument(5, BigDecimal.class);
            BigDecimal lngMax = inv.getArgument(6, BigDecimal.class);
            return rows.stream()
                    .filter(row -> !row.recordedAt().isBefore(from)
                            && !row.recordedAt().isAfter(to))
                    .filter(row -> row.latitude().compareTo(latMin) >= 0
                            && row.latitude().compareTo(latMax) <= 0
                            && row.longitude().compareTo(lngMin) >= 0
                            && row.longitude().compareTo(lngMax) <= 0)
                    .map(row -> new GpsFixSample(row.latitude(), row.longitude(),
                            row.accuracy(), null, null, row.recordedAt()))
                    .toList();
        });
    }

    private void feed(Issue140ReplayFixture.GpsFix fix) {
        consumer.onMessage(Issue140ReplayFixture.consumerMessage(DEVICE, fix));
    }

    private List<FenceAlertLifecycleService.AlertSpec> specsOn(long fenceId) {
        return specs.stream().filter(s -> s.fenceId() != null && s.fenceId() == fenceId).toList();
    }

    // ── S1: the moved-away contour must never open nor hold an episode ──

    @Test
    void movedAwayFence_neverOpensNorHolds() {
        Livestock l = livestockAtRest();
        seedDevice(l);
        zoneFence = zoneFence(Issue140ReplayFixture.standInContour());
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(zoneFence));

        List<Issue140ReplayFixture.GpsFix> incident = Issue140ReplayFixture.incidentFrames();
        // Frames 1-8: trusted steps (farthest 333 m in 9.4 min = 0.59 m/s) but
        // every fix sits ~174+ m outside the moved contour, so no evidence
        // path ever grants an open or a hold.
        for (int i = 0; i < 8; i++) {
            feed(incident.get(i));
        }
        assertThat(l.getMovementState()).isEqualTo(MovementState.NORMAL);
        assertThat(specs).isEmpty();

        // Frame 9 (06:56:04): ~4.8 km in 10.2 min = 7.9 m/s → DRIFT, not evaluated.
        feed(incident.get(8));
        assertThat(l.getMovementState()).isEqualTo(MovementState.DRIFT);
        assertThat(specs).isEmpty();

        // Frame 10: recovery back to the cluster; frame 11: inside rest.
        feed(incident.get(9));
        feed(incident.get(10));
        assertThat(l.getMovementState()).isEqualTo(MovementState.NORMAL);
        assertThat(specs).isEmpty();

        // Frame 12 (07:26:00): far point again → DRIFT.
        feed(incident.get(11));
        assertThat(l.getMovementState()).isEqualTo(MovementState.DRIFT);

        // No episode was ever created and no hold was ever licensed: the
        // animal never entered the moved contour.
        assertThat(specsOn(FENCE)).isEmpty();
        verify(flaRepo, never()).upsertExitHeld(anyLong(), anyLong(), anyLong());
    }

    // ── S2: the unmoved contour holds the real exit, the return resolves ──

    @Test
    void unmovedFence_realExitIsHeldThenReturnResolvesNothing() {
        Livestock l = livestockAtRest();
        seedDevice(l);
        zoneFence = zoneFence(Issue140ReplayFixture.controlContour());
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(zoneFence));

        List<Issue140ReplayFixture.GpsFix> incident = Issue140ReplayFixture.incidentFrames();
        // Frames 1-8. Frame 8 (06:45:55, ~172 m out): confirmed threshold
        // 93.94 m passes but the graded floor 187.88 m does not, and the
        // previous raw frame is inside → HELD on POSITION evidence (previous
        // credible fix inside), one EXIT_HELD row, no alert.
        for (int i = 0; i <= 7; i++) {
            feed(incident.get(i));
        }
        assertThat(l.getMovementState()).isEqualTo(MovementState.NORMAL);
        assertThat(specs).isEmpty();
        verify(flaRepo, times(1)).upsertExitHeld(FARM, FENCE, LIVESTOCK);

        // Frame 9 (06:56:04): ~4.8 km in 10.2 min → DRIFT, gate SKIPs, the
        // credible position stays on frame 8's point, nothing evaluated.
        feed(incident.get(8));
        assertThat(l.getMovementState()).isEqualTo(MovementState.DRIFT);
        assertThat(specs).isEmpty();

        // Frame 10 (07:05:43): back inside, 0.61 m/s from the held point →
        // trusted RECOVERY re-baseline; the held episode has no open row, the
        // rebaseline only resolves phases.
        feed(incident.get(9));
        assertThat(l.getMovementState()).isEqualTo(MovementState.NORMAL);
        verify(lifecycleService).resolvePhases(eq(LIVESTOCK), eq(FENCE),
                eq(List.of(FenceState.JUST_LEFT, FenceState.FAR)));

        // Frame 11: inside rest. Frame 12 (07:26:00): far point → DRIFT again.
        feed(incident.get(10));
        assertThat(l.getMovementState()).isEqualTo(MovementState.NORMAL);
        feed(incident.get(11));
        assertThat(l.getMovementState()).isEqualTo(MovementState.DRIFT);

        // Still exactly one hold and no episode anywhere.
        verify(flaRepo, times(1)).upsertExitHeld(FARM, FENCE, LIVESTOCK);
        assertThat(specs).isEmpty();
    }

    // ── S3: second outside frame opens FAR through the history evidence ──

    @Test
    void unmovedFence_secondOutsideFrameOpensByHistoryEvidence() {
        Livestock l = livestockAtRest();
        seedDevice(l);
        zoneFence = zoneFence(Issue140ReplayFixture.controlContour());
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(zoneFence));

        List<Issue140ReplayFixture.GpsFix> incident = Issue140ReplayFixture.incidentFrames();
        // Frames 1-8: same shape as S2 — frame 8 held once, no alert.
        for (int i = 0; i <= 7; i++) {
            feed(incident.get(i));
        }
        assertThat(specs).isEmpty();
        verify(flaRepo, times(1)).upsertExitHeld(FARM, FENCE, LIVESTOCK);

        // SYNTHETIC second outside frame (not part of the device export):
        // the same point as frame 8 (28.5492060 / 113.2509800, ~172 m out),
        // accuracy 12.5, AGENTIC_PLATFORM, ten minutes after frame 8 — a
        // persistent-outside confirmation pair that the real sequence lacks.
        Issue140ReplayFixture.GpsFix synthetic = new Issue140ReplayFixture.GpsFix(
                "28.5492060", "113.2509800", 12.5, "AGENTIC_PLATFORM", null, null,
                Instant.parse("2026-12-17T06:55:55.000Z"), false);
        feed(synthetic);
        // Previous and current credible fixes are both outside, no active
        // episode — the open is licensed by the pre-incident history frames
        // inside the CONTROL outline (HISTORY evidence).
        var far = specsOn(FENCE);
        assertThat(far).hasSize(1);
        assertThat(far.get(0).phase()).isEqualTo(FenceState.FAR);
        assertThat(far.get(0).messageKey()).isEqualTo("alert.fence.escape");

        // Frame 9 (06:56:04, 9 s after the synthetic frame, ~4.8 km): ~532 m/s
        // → DRIFT, not evaluated, the episode stays.
        feed(incident.get(8));
        assertThat(l.getMovementState()).isEqualTo(MovementState.DRIFT);
        assertThat(specsOn(FENCE)).hasSize(1);

        // Frame 10 (07:05:43): back inside, trusted RECOVERY re-baseline →
        // the open FAR phase is resolved, no second episode is appended.
        feed(incident.get(9));
        assertThat(l.getMovementState()).isEqualTo(MovementState.NORMAL);
        verify(lifecycleService).resolvePhases(eq(LIVESTOCK), eq(FENCE),
                eq(List.of(FenceState.JUST_LEFT, FenceState.FAR)));
        assertThat(specsOn(FENCE)).hasSize(1);
    }
}
