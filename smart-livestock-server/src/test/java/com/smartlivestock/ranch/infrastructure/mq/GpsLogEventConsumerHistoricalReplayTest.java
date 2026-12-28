package com.smartlivestock.ranch.infrastructure.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.fence.FenceAggregationService;
import com.smartlivestock.ranch.application.fence.FenceAlertLifecycleService;
import com.smartlivestock.ranch.application.fence.FenceAssociationService;
import com.smartlivestock.ranch.application.fence.FenceEvaluationGate;
import com.smartlivestock.ranch.application.quality.DeviceQualityProvider;
import com.smartlivestock.ranch.application.quality.QualityEstimate;
import com.smartlivestock.ranch.application.service.MovementProfileService;
import com.smartlivestock.ranch.application.signal.SignalLocationProjectionService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.ranch.domain.port.dto.GpsFixSample;
import com.smartlivestock.ranch.domain.port.dto.InstallationInfo;
import com.smartlivestock.ranch.domain.port.dto.MotionEvidence;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.ranch.domain.repository.FenceLivestockAssociationRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceStateClassifier;
import com.smartlivestock.ranch.domain.service.FenceStateMachine;
import com.smartlivestock.ranch.domain.service.LocalMetricProjection;
import com.smartlivestock.ranch.domain.service.SignedDistanceService;
import com.smartlivestock.ranch.infrastructure.persistence.entity.FenceLivestockAssociationJpaEntity;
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
import java.util.Map;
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
 * Historical replay (user ruling 2026-12-17: verification rests on historical
 * data — the device fleet has no field resources left). Real coordinate
 * sequences captured in this campaign are fed through the REAL consumer +
 * REAL ThreeLevelFenceAlertEngine (real JTS geometry / classifier / state
 * machine / association / aggregation; only repositories are mocked), and
 * every scenario asserts the design semantic table
 * (docs/superpowers/specs/2026-12-16-exit-alert-grading-design.md §3.5).
 *
 * <p>Sequences carry their real timestamps so speed assessments use the real
 * intervals; step/accuracy evidence uses the real telemetry values.</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GpsLogEventConsumerHistoricalReplayTest {

    private static final long FARM = 1L;
    private static final String LNG = "112.8510";
    private static final Instant T0 = Instant.parse("2026-11-28T09:00:00Z");
    private static final Duration STEP = Duration.ofMinutes(30);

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
    private Fence boundary56;
    private Fence zone160;

    @BeforeEach
    void setUp() {
        var associationService = new FenceAssociationService(new SignedDistanceService(), new FenceStateClassifier());
        var suppressionService = org.mockito.Mockito.mock(
                com.smartlivestock.ranch.application.service.AlertSuppressionService.class);
        // Real evidence service (issue #140) over the shared alertRepository
        // mock; Mockito returns empty lists by default, i.e. no history fixes.
        var evidenceService = new com.smartlivestock.ranch.application.fence.FenceEntryEvidenceService(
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
        lenient().when(flaRepo.findFenceIdsByLivestockSince(anyLong(), any())).thenReturn(java.util.Set.of());
        lenient().when(alertRepository.findFenceAlertsCreatedSince(anyLong(), any())).thenReturn(List.of());
    }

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

    // ── fixtures ─────────────────────────────────────────────────────────

    /** Livestock 666 / device 307, E = 93.94 m (device_gps_quality, 2026-12-16). */
    private Livestock livestock666() {
        Livestock l = new Livestock(FARM, "666", "ANGUS", "FEMALE", null, null);
        l.setId(113L);
        l.setSiteId(1L);
        l.setMovementState(MovementState.NORMAL);
        return l;
    }

    /** Livestock 木子-b98e / device 512, E = 26.07 m. */
    private Livestock livestockB98e() {
        Livestock l = new Livestock(FARM, "muzi-b98e", "ANGUS", "FEMALE", null, null);
        l.setId(112L);
        l.setSiteId(1L);
        l.setMovementState(MovementState.NORMAL);
        return l;
    }

    /** The real fence-56 quad (north edge 28.2475) as a boundary fence. */
    private Fence fence56Boundary() {
        Fence f = new Fence();
        f.setId(56L);
        f.setFarmId(FARM);
        f.setSiteId(1L);
        f.setFenceType("boundary");
        f.setBufferDistance(50);
        f.setAlertOnExit(false);
        f.setVertices(List.of(
                point(28.2475, 112.8498949), point(28.2475, 112.8530423),
                point(28.2406348, 112.85193), point(28.2418881, 112.8485079)));
        f.enable();
        return f;
    }

    /** 160×160 m zone centred on the given point (real campaign fixture). */
    private Fence zone160(long id, double lat, double lng) {
        double dLat = 80.0 / LocalMetricProjection.METERS_PER_DEGREE_LAT;
        double dLng = 80.0 / (LocalMetricProjection.METERS_PER_DEGREE_LAT * Math.cos(Math.toRadians(lat)));
        Fence f = new Fence();
        f.setId(id);
        f.setFarmId(FARM);
        f.setSiteId(1L);
        f.setFenceType("sub");
        f.setBufferDistance(50);
        f.setAlertOnExit(true);
        f.setVertices(List.of(
                point(lat - dLat, lng - dLng), point(lat - dLat, lng + dLng),
                point(lat + dLat, lng + dLng), point(lat + dLat, lng - dLng)));
        f.enable();
        return f;
    }

    private GpsCoordinate point(double lat, double lng) {
        return new GpsCoordinate(BigDecimal.valueOf(lat), BigDecimal.valueOf(lng));
    }

    private void seedDevice(long deviceId, Livestock livestock, double eMeters) {
        lenient().when(livestockRepository.findByIdForUpdate(livestock.getId()))
                .thenReturn(Optional.of(livestock));
        lenient().when(livestockRepository.save(any(Livestock.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(ioTQueryPort.findActiveInstallation(deviceId))
                .thenReturn(Optional.of(new InstallationInfo(FARM, deviceId, livestock.getId())));
        lenient().when(livestockRepository.findByIdForUpdate(livestock.getId()))
                .thenReturn(Optional.of(livestock));
        DeviceGpsQuality q = new DeviceGpsQuality();
        q.setEP95M(BigDecimal.valueOf(eMeters));
        lenient().when(qualityRepository.findById(deviceId)).thenReturn(Optional.of(q));
        lenient().when(qualityProvider.estimate(deviceId)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(eMeters), "MEDIUM", "HISTORICAL_REST", 100, Instant.now()));
    }

    private String fix(long deviceId, String lat, String lng, Instant at, String source) {
        return fix(deviceId, lat, lng, at, source, null, null);
    }

    /** fix() with the #141 GNSS quality fields (null = field omitted). */
    private String fix(long deviceId, String lat, String lng, Instant at, String source,
                       Double hdop, Integer satelliteCount) {
        StringBuilder sb = new StringBuilder("{\"deviceId\":").append(deviceId)
                .append(",\"latitude\":\"").append(lat)
                .append("\",\"longitude\":\"").append(lng)
                .append("\",\"recordedAt\":\"").append(at).append("\"");
        if (source != null) {
            sb.append(",\"source\":\"").append(source).append("\"");
        }
        if (hdop != null) {
            sb.append(",\"hdop\":").append(hdop);
        }
        if (satelliteCount != null) {
            sb.append(",\"satelliteCount\":").append(satelliteCount);
        }
        return sb.append("}").toString();
    }

    private List<FenceAlertLifecycleService.AlertSpec> specsOn(long fenceId) {
        return specs.stream().filter(s -> s.fenceId() != null && s.fenceId() == fenceId).toList();
    }

    /**
     * Issue #140 evidence 3: the history lookup finds the animal's real rest
     * frame inside the zone (hdop/satelliteCount absent = unknown, never
     * excluded, same as the source rows).
     */
    private void grantHistoryEvidence(long livestockId, String lat, String lng, Instant at) {
        when(ioTQueryPort.findGpsFixesInBoxForLivestock(eq(livestockId), any(), any(),
                any(), any(), any(), any()))
                .thenReturn(List.of(new GpsFixSample(new BigDecimal(lat), new BigDecimal(lng),
                        null, null, null, at)));
    }

    // ── S1: 2026-12-17 666 real exit (boundary aggregate, first-frame via (b)) ──

    @Test
    void s1_realExit20261217_escapeOnFirstOutsideFrameFarPointRejected() {
        Livestock l = livestock666();
        l.reconstitutePosition(new BigDecimal("28.2462410"), new BigDecimal("112.8509910"),
                Instant.parse("2026-12-17T07:15:38Z"));
        seedDevice(307L, l, 93.94);
        boundary56 = fence56Boundary();
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(boundary56));
        // Real telemetry: step 0 on rest, LBS frames carry no position (evidence
        // query returns empty → gate no-evidence → fix keeps pre-gate path).
        when(ioTQueryPort.findMotionEvidence(eq(307L), any(), anyInt())).thenReturn(Optional.empty());

        consumer.onMessage(fix(307L, "28.2556360", "112.9001300",
                Instant.parse("2026-12-17T07:26:00Z"), "AGENTIC_PLATFORM"));   // 3.3 km far point
        assertThat(specs).isEmpty();
        assertThat(l.getMovementState()).isEqualTo(MovementState.DRIFT);

        // 09:31:53: 1.33 km south, 0.163 m/s over 136 min → trusted; previous raw
        // (the far point) is outside → (b) satisfied → ESCAPE on the first frame.
        Instant tFix = Instant.parse("2026-12-17T09:31:53Z");
        consumer.onMessage(fix(307L, "28.2359460", "112.8579650", tFix, "AGENTIC_PLATFORM"));

        var far = specsOn(56L);
        assertThat(far).hasSize(1);
        assertThat(far.get(0).phase()).isEqualTo(FenceState.FAR);
        assertThat(far.get(0).messageKey()).isEqualTo("alert.fence.escape");
        assertThat(far.get(0).type()).isEqualTo(AlertType.FENCE_BREACH);
        // 09:32:02: 344 m/s jump → DRIFT, no evaluation, no duplicate row.
        consumer.onMessage(fix(307L, "28.2108720", "112.8717730",
                Instant.parse("2026-12-17T09:32:02Z"), "AGENTIC_PLATFORM"));
        assertThat(specsOn(56L)).hasSize(1);
        assertThat(l.getMovementState()).isEqualTo(MovementState.DRIFT);
        verify(flaRepo, never()).upsertExitHeld(anyLong(), anyLong(), anyLong());
    }

    // ── S2: 2026-12-16 fb98e shallow excursion — held twice, EXIT_HELD, no alert ──

    @Test
    void s2_fb98e_shallowExcursionHeldTwiceWithExitHeldRow() {
        Livestock l = livestockB98e();
        l.reconstitutePosition(new BigDecimal("28.2468470"), new BigDecimal("112.8516370"),
                Instant.parse("2026-12-16T07:18:59Z"));
        seedDevice(512L, l, 26.07);
        zone160 = zone160(300L, 28.246823, 112.851607);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(zone160));
        when(ioTQueryPort.findMotionEvidence(eq(512L), any(), anyInt())).thenReturn(Optional.empty());
        // Issue #140: the second hold has no positional association — it is
        // licensed by the real 07:18:26 rest frame inside the zone (HISTORY).
        grantHistoryEvidence(112L, "28.2468260", "112.8517010",
                Instant.parse("2026-12-16T07:18:26Z"));

        // Rest frame: deep inside, zero alerts (control prefix).
        consumer.onMessage(fix(512L, "28.2468260", "112.8517010",
                Instant.parse("2026-12-16T07:18:26Z"), "THINGSBOARD"));
        assertThat(specs).isEmpty();

        // 08:04:22 real fix: 21.5 m beyond the east edge — below E = 26.07 → held,
        // EXIT_HELD written, no alert (rule A/C (a) mandatory — review B1).
        Instant tHold = Instant.parse("2026-12-16T08:04:22Z");
        consumer.onMessage(fix(512L, "28.2466250", "112.8526360", tHold, "THINGSBOARD"));
        assertThat(specs).isEmpty();
        verify(flaRepo, times(1)).upsertExitHeld(FARM, 300L, 112L);
        // Production: frame 1's EXIT_HELD row keeps the fence associated for
        // the following fixes (7-day window) — the mock must model that.
        when(flaRepo.findFenceIdsByLivestockSince(eq(112L), any()))
                .thenReturn(java.util.Set.of(300L));

        // 08:34:43 cached retransmit of the same point: from == to, still held,
        // EXIT_HELD refreshed (same single row — upsert, review D1-2).
        consumer.onMessage(fix(512L, "28.2466250", "112.8526360",
                Instant.parse("2026-12-16T08:34:43Z"), "THINGSBOARD"));
        assertThat(specs).isEmpty();
        verify(flaRepo, times(2)).upsertExitHeld(FARM, 300L, 112L);
    }

    // ── S3: 2026-12-16 666 morning walk — graded first-frame FAR + return resolve ──

    @Test
    void s3_morningWalk_gradedFirstFrameOpensFarAndReturnResolves() {
        Livestock l = livestock666();
        l.reconstitutePosition(new BigDecimal("28.2464030"), new BigDecimal("112.8507860"),
                Instant.parse("2026-12-16T02:18:16Z"));
        seedDevice(307L, l, 93.94);
        zone160 = zone160(301L, 28.246478, 112.850787);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(zone160));
        // Real telemetry: steps 53 / accuracy 12.5 on the 08:04-style burst frame
        // (campaign record); step 0 on rest frames.
        Map<Instant, Integer> steps = Map.of(
                Instant.parse("2026-12-16T02:49:00Z"), 0,
                Instant.parse("2026-12-16T03:10:02Z"), 53);
        when(ioTQueryPort.findMotionEvidence(eq(307L), any(), anyInt()))
                .thenAnswer(inv -> {
                    Integer step = steps.get(inv.getArgument(1, Instant.class));
                    return step == null ? Optional.empty()
                            : Optional.of(new MotionEvidence(step, BigDecimal.ONE, 5, 5));
                });
        // Issue #140: the graded first-frame open has no positional association
        // — it is licensed by the real 02:18 rest frame inside the zone
        // (HISTORY evidence).
        grantHistoryEvidence(113L, "28.2464030", "112.8507860",
                Instant.parse("2026-12-16T02:18:16Z"));

        // Rest frame control: deep inside, no alerts, no EXIT_HELD.
        consumer.onMessage(fix(307L, "28.2464030", "112.8507860",
                Instant.parse("2026-12-16T02:18:16Z"), "AGENTIC_PLATFORM"));
        assertThat(specs).isEmpty();

        // 02:49: 57 m beyond the north edge, below E = 93.94 → held, EXIT_HELD.
        consumer.onMessage(fix(307L, "28.2477107", "112.8516536",
                Instant.parse("2026-12-16T02:49:00Z"), "AGENTIC_PLATFORM"));
        assertThat(specs).isEmpty();
        verify(flaRepo, times(1)).upsertExitHeld(FARM, 301L, 113L);
        // Production: the 02:49 EXIT_HELD row keeps the zone associated.
        when(flaRepo.findFenceIdsByLivestockSince(eq(113L), any()))
                .thenReturn(java.util.Set.of(301L));

        // 03:10:02 real fix: ~240 m out (corner) — (a) passes, (b) fails (previous
        // raw 02:27 was inside), grading clause opens on the FIRST frame
        // (excursion > max(2E=188, 30) + step 53 + accuracy 12.5).
        consumer.onMessage(fix(307L, "28.2482000", "112.8537700",
                Instant.parse("2026-12-16T03:10:02Z"), "AGENTIC_PLATFORM"));
        var far = specsOn(301L);
        assertThat(far).hasSize(1);
        assertThat(far.get(0).phase()).isEqualTo(FenceState.FAR);
        assertThat(far.get(0).messageKey()).isEqualTo("alert.fence.escape");

        // 03:10:47 return attempt (real frame): ~350 m in 45 s ≈ 7.8 m/s — above
        // the 5 m/s profile ceiling → DRIFT, gate SKIPs, credible stays at the
        // corner (same burst-jump shape as S1's far point); the episode stays.
        consumer.onMessage(fix(307L, "28.2465790", "112.8508420",
                Instant.parse("2026-12-16T03:10:47Z"), "AGENTIC_PLATFORM"));
        assertThat(specsOn(301L)).hasSize(1);
        assertThat(l.getMovementState()).isEqualTo(MovementState.DRIFT);

        // 03:16:00 next fix at the home point: ~350 m from the corner credible
        // in ~6 min ≈ 1 m/s → trusted; DRIFT→NORMAL is a RECOVERY frame → the
        // rebaseline resolves every open zone-exit phase of fence 301.
        consumer.onMessage(fix(307L, "28.2465790", "112.8508420",
                Instant.parse("2026-12-16T03:16:00Z"), "AGENTIC_PLATFORM"));
        verify(lifecycleService).resolvePhases(eq(113L), eq(301L),
                eq(List.of(FenceState.JUST_LEFT, FenceState.FAR)));
        assertThat(specsOn(301L)).hasSize(1);
    }

    // ── S4: JUST_LEFT→FAR upgrade bypasses (a) (review R2, real fb98e coords) ──

    @Test
    void s4_justLeftToFarUpgradeSkipsExcursionThreshold() {
        Livestock l = livestockB98e();
        l.reconstitutePosition(new BigDecimal("28.2468260"), new BigDecimal("112.8517010"),
                Instant.parse("2026-12-16T07:18:26Z"));
        seedDevice(512L, l, 26.07);
        zone160 = zone160(300L, 28.246823, 112.851607);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(zone160));
        when(ioTQueryPort.findMotionEvidence(eq(512L), any(), anyInt())).thenReturn(Optional.empty());
        // The JUST_LEFT episode from the hold keeps the fence associated.
        when(flaRepo.findFenceIdsByLivestockSince(eq(112L), any())).thenReturn(java.util.Set.of(300L));
        // Issue #140: the JUST_LEFT → FAR upgrade is licensed by the real
        // 07:18:26 rest frame inside the zone (ACTIVE_EPISODE is absent here,
        // so the history lookup decides).
        grantHistoryEvidence(112L, "28.2468260", "112.8517010",
                Instant.parse("2026-12-16T07:18:26Z"));

        // Real rest frame (same control prefix as S2): establishes the raw fix
        // so the engine sees previousRaw inside. Without it the first evaluated
        // frame hits the legacy null-previousRaw branch of zoneExitConfirmed
        // (production never takes it — every live frame after the first carries
        // a raw predecessor) and would confirm the exit immediately.
        consumer.onMessage(fix(512L, "28.2468260", "112.8517010",
                Instant.parse("2026-12-16T07:18:26Z"), "THINGSBOARD"));
        assertThat(specs).isEmpty();

        // 08:04:22: 21.5 m out → held (below E = 26.07), episode held at JUST_LEFT.
        consumer.onMessage(fix(512L, "28.2466250", "112.8526360",
                Instant.parse("2026-12-16T08:04:22Z"), "THINGSBOARD"));
        assertThat(specs).isEmpty();

        // Deeper fix 70 m out (synthetic third point of the same walk): the
        // JUST_LEFT→FAR upgrade must NOT re-check (a) — a large E must not pin
        // the episode at JUST_LEFT.
        consumer.onMessage(fix(512L, "28.2466250", "112.8531000",
                Instant.parse("2026-12-16T08:05:30Z"), "THINGSBOARD"));
        var far = specsOn(300L);
        assertThat(far).hasSize(1);
        assertThat(far.get(0).phase()).isEqualTo(FenceState.FAR);
        verify(lifecycleService).resolvePhases(eq(112L), eq(300L),
                eq(List.of(FenceState.JUST_LEFT)));
    }

    // ── S5: static-frames zero-alert control (rest prefix of the real day) ──

    @Test
    void s5_restFramesProduceZeroAlertsAcrossTheWholeDayPrefix() {
        Livestock l = livestock666();
        l.reconstitutePosition(new BigDecimal("28.2468230"), new BigDecimal("112.8516070"),
                Instant.parse("2026-12-16T04:47:41Z"));
        seedDevice(307L, l, 93.94);
        zone160 = zone160(301L, 28.246823, 112.851607);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(zone160));
        when(ioTQueryPort.findMotionEvidence(eq(307L), any(), anyInt())).thenReturn(Optional.empty());

        // Real rest frames of 2026-12-16 04:47–05:37 (fb98e cluster; 666 shares
        // the area) — drift ±20 m, all deep inside a 160×160 zone.
        String[][] rest = {
                {"28.2468210", "112.8516050", "04:52:26"},
                {"28.2468150", "112.8516500", "04:53:00"},
                {"28.2468980", "112.8516120", "04:54:14"},
                {"28.2468170", "112.8516310", "04:55:43"},
                {"28.2468300", "112.8516560", "04:56:16"},
                {"28.2468940", "112.8515570", "04:57:02"},
                {"28.2467960", "112.8516210", "04:58:54"},
                {"28.2468280", "112.8516740", "05:04:11"},
                {"28.2468080", "112.8514900", "05:04:30"},
                {"28.2468630", "112.8515400", "05:07:47"},
        };
        Instant base = Instant.parse("2026-12-16T04:52:26Z");
        long minutes = 0;
        for (String[] f : rest) {
            consumer.onMessage(fix(307L, f[0], f[1],
                    Instant.parse("2026-12-16T" + f[2] + "Z"), "THINGSBOARD"));
            minutes += 5;
            assertThat(specs).as("frame " + f[2]).isEmpty();
        }
        verify(flaRepo, never()).upsertExitHeld(anyLong(), anyLong(), anyLong());
    }

    // ── P3/N1 (spec §2, #141 Task 6): bad geometry skips fence evaluation ──
    // while the consumer state machine (movementState / driftStreak / lastFix)
    // behaves exactly as without the gate — the gate lives in the engine only.

    @Test
    void badGeometryFramesSkipFenceEvaluationButKeepConsumerBehavior() {
        Livestock l = livestock666();
        l.reconstitutePosition(new BigDecimal("28.2464030"), new BigDecimal("112.8507860"),
                Instant.parse("2026-12-16T02:18:16Z"));
        seedDevice(307L, l, 93.94);
        zone160 = zone160(301L, 28.246478, 112.850787);
        when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(zone160));
        when(ioTQueryPort.findMotionEvidence(eq(307L), any(), anyInt())).thenReturn(Optional.empty());

        // Control prefix: rest frame inside, no hdop → legacy path, no alerts.
        consumer.onMessage(fix(307L, "28.2464030", "112.8507860",
                Instant.parse("2026-12-16T02:18:16Z"), "AGENTIC_PLATFORM"));
        assertThat(specs).isEmpty();

        // S3's 57 m hold frame with hdop = 6: the consumer still trusts it and
        // advances the position, but the engine gate skips the evaluation —
        // no EXIT_HELD (S3 held this exact frame) and no spec.
        consumer.onMessage(fix(307L, "28.2477107", "112.8516536",
                Instant.parse("2026-12-16T02:49:00Z"), "AGENTIC_PLATFORM", 6.0, 8));
        assertThat(specs).isEmpty();
        assertThat(l.getMovementState()).isEqualTo(MovementState.NORMAL);
        verify(flaRepo, never()).upsertExitHeld(anyLong(), anyLong(), anyLong());

        // S3's deep corner frame with hdop = 6: still a trusted NORMAL fix
        // for the consumer; without hdop this frame opens FAR via the outside
        // previous-raw clause — with bad geometry nothing may open.
        consumer.onMessage(fix(307L, "28.2482000", "112.8537700",
                Instant.parse("2026-12-16T03:10:02Z"), "AGENTIC_PLATFORM", 6.0, 8));
        assertThat(specs).isEmpty();
        assertThat(l.getMovementState()).isEqualTo(MovementState.NORMAL);

        // The 03:10:47 return jump carries no hdop: DRIFT exactly as before —
        // the gate must not alter the drift state machine (P3).
        consumer.onMessage(fix(307L, "28.2465790", "112.8508420",
                Instant.parse("2026-12-16T03:10:47Z"), "AGENTIC_PLATFORM"));
        assertThat(l.getMovementState()).isEqualTo(MovementState.DRIFT);
        assertThat(specs).isEmpty();

        // Recovery outside the zone with hdop = 7: trusted DRIFT → NORMAL →
        // onRebaseline, but the gate refuses to re-baseline on a bad frame:
        // no resolve, no episode, and the consumer still lands in NORMAL.
        consumer.onMessage(fix(307L, "28.2477107", "112.8516536",
                Instant.parse("2026-12-16T03:16:00Z"), "AGENTIC_PLATFORM", 7.0, 8));
        assertThat(l.getMovementState()).isEqualTo(MovementState.NORMAL);
        assertThat(specs).isEmpty();
        verify(lifecycleService, never()).resolvePhases(eq(113L), eq(301L), any());
        verify(flaRepo, never()).upsertExitHeld(anyLong(), anyLong(), anyLong());
    }
}
