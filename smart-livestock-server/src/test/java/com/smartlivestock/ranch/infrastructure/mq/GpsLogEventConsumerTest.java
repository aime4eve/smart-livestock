package com.smartlivestock.ranch.infrastructure.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.fence.FenceAlertEngine;
import com.smartlivestock.ranch.application.fence.LegacyFenceAlertEngine;
import com.smartlivestock.ranch.application.service.AlertSuppressionService;
import com.smartlivestock.ranch.application.service.MovementProfileService;
import com.smartlivestock.ranch.application.signal.SignalLocationProjectionService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.LivestockMovementLog;
import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.InstallationInfo;
import com.smartlivestock.ranch.domain.port.dto.MotionEvidence;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceBreachDetector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Issue #23 — fence evaluation under the movement rules ruled on 2026-11-30
 * (note_2154 / note_2156): exit attribution instead of fan-out, transition
 * without breach, GPS drift judged against the animal's own threshold, only
 * a NORMAL → NORMAL trusted fix may alert.
 *
 * <p>Layout (lat, lng); fences are squares of half-size 0.0010 with a buffer
 * ring of half-size 0.0016, all centred on lng 112.8510:
 * <pre>
 *   C  centre 28.2400
 *   open ground 28.2440
 *   A  centre 28.2460   ← the animal starts here (credible position at T0)
 *   open ground 28.2490
 *   B  centre 28.2520
 * </pre>
 * Unless a test says otherwise the animal has no learned profile, so its
 * threshold is the cattle species ceiling (5 m/s).
 */
@ExtendWith(MockitoExtension.class)
class GpsLogEventConsumerTest {

    private static final String LNG = "112.8510";
    private static final Instant T0 = Instant.parse("2026-11-28T09:00:00Z");
    private static final Duration STEP = Duration.ofMinutes(30);

    @Mock private IoTQueryPort ioTQueryPort;
    @Mock private LivestockRepository livestockRepository;
    @Mock private FenceRepository fenceRepository;
    @Mock private AlertRepository alertRepository;
    @Mock private IdentityQueryPort identityQueryPort;
    @Mock private SignalLocationProjectionService locationProjectionService;
    @Mock private SignalRevisionService signalRevisionService;
    @Mock private LivestockMovementLogRepository movementLogRepository;
    @Mock private MovementProfileService movementProfileService;
    @Mock private DeviceGpsQualityRepository qualityRepository;
    /** Un-stubbed mock answers "not suppressed" — the legacy behaviour. */
    @Mock private AlertSuppressionService suppressionService;

    private final List<Alert> alertStore = new ArrayList<>();
    private final List<LivestockMovementLog> movementStore = new ArrayList<>();
    private GpsLogEventConsumer consumer;
    private Livestock livestock;
    /** The animal's ruler; the species ceiling unless a test learns a profile. */
    private final AtomicReference<Double> threshold = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        // Real detector: the buffer test is plain geometry. These cases all run
        // on the LEGACY engine (no farm row in the identity mock).
        LegacyFenceAlertEngine legacyEngine = new LegacyFenceAlertEngine(
                fenceRepository, alertRepository, event -> { }, signalRevisionService,
                new FenceBreachDetector(), new ObjectMapper(), suppressionService);
        consumer = new GpsLogEventConsumer(
                new ObjectMapper(), ioTQueryPort, livestockRepository, identityQueryPort,
                List.of(legacyEngine), locationProjectionService, movementLogRepository,
                movementProfileService, qualityRepository);

        livestock = new Livestock(1L, "C001", "ANGUS", "FEMALE", null, null);
        livestock.setId(10L);
        livestock.reconstitutePosition(new BigDecimal("28.2460"), new BigDecimal(LNG), T0);   // inside A
        threshold.set(null);   // null = species ceiling of the animal
        lenient().when(ioTQueryPort.findActiveInstallation(7L))
                .thenReturn(Optional.of(new InstallationInfo(1L, 7L, 10L)));
        lenient().when(livestockRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(livestock));
        lenient().when(livestockRepository.save(any(Livestock.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(fenceRepository.findByFarmId(1L)).thenReturn(List.of(
                fence(16L, "A", "28.2460"),
                fence(18L, "B", "28.2520"),
                fence(21L, "C", "28.2400")));
        lenient().when(movementProfileService.thresholdFor(any(Livestock.class)))
                .thenAnswer(inv -> threshold.get() != null
                        ? threshold.get()
                        : ((Livestock) inv.getArgument(0)).getSpecies().normalMaxSpeedMps());

        lenient().when(alertRepository.save(any(Alert.class))).thenAnswer(inv -> {
            Alert alert = inv.getArgument(0);
            if (alert.getId() == null) {
                alert.setId((long) (alertStore.size() + 1));
                alertStore.add(alert);
            }
            return alert;
        });
        lenient().when(alertRepository.findByLivestockIdAndTypeAndStatus(anyLong(), any(), any()))
                .thenAnswer(inv -> alertStore.stream()
                        .filter(a -> a.getLivestockId().equals(inv.getArgument(0))
                                && a.getType() == inv.getArgument(1)
                                && a.getStatus() == inv.getArgument(2))
                        .toList());
        lenient().when(movementLogRepository.save(any(LivestockMovementLog.class)))
                .thenAnswer(inv -> {
                    movementStore.add(inv.getArgument(0));
                    return inv.getArgument(0);
                });
        lenient().when(locationProjectionService.projectCurrentFix(
                anyLong(), anyLong(), anyLong(), any(), any(), any(), any(), anyString()))
                .thenReturn(true);
    }

    // ── fixtures ─────────────────────────────────────────────────────────

    private static Fence fence(Long id, String name, String lat) {
        BigDecimal cLat = new BigDecimal(lat);
        BigDecimal cLng = new BigDecimal(LNG);
        Fence fence = new Fence(1L, name, square(cLat, cLng, "0.0010"), "#FF0000");
        fence.setId(id);
        fence.setBufferDistance(50);
        fence.setBufferPolygon(square(cLat, cLng, "0.0016"));
        return fence;
    }

    private static List<GpsCoordinate> square(BigDecimal lat, BigDecimal lng, String half) {
        BigDecimal h = new BigDecimal(half);
        return List.of(
                new GpsCoordinate(lat.subtract(h), lng.subtract(h)),
                new GpsCoordinate(lat.subtract(h), lng.add(h)),
                new GpsCoordinate(lat.add(h), lng.add(h)),
                new GpsCoordinate(lat.add(h), lng.subtract(h)));
    }

    private static String message(String lat, String lng, Instant at, String source) {
        String sourceField = source != null ? ",\"source\":\"" + source + "\"" : "";
        return "{\"deviceId\":7,\"latitude\":\"" + lat + "\",\"longitude\":\"" + lng + "\","
                + "\"recordedAt\":\"" + at + "\"" + sourceField + "}";
    }

    private void fix(String lat, Instant at, String source) {
        consumer.onMessage(message(lat, LNG, at, source));
    }

    private void fix(String lat, String lng, Instant at) {
        consumer.onMessage(message(lat, lng, at, "AGENTIC_PLATFORM"));
    }

    private List<Alert> alerts(AlertType type, AlertStatus status) {
        return alertStore.stream().filter(a -> a.getType() == type && a.getStatus() == status).toList();
    }

    private static List<Long> fenceIds(List<Alert> alerts) {
        return alerts.stream().map(Alert::getFenceId).toList();
    }

    // ── farms.alert_mode routing (issue #78 P2-T9) ───────────────────────

    @Test
    void threeLevelFarmRoutesFixesToTheThreeLevelEngine() {
        FenceAlertEngine threeLevel = org.mockito.Mockito.mock(FenceAlertEngine.class);
        when(threeLevel.mode()).thenReturn("THREE_LEVEL");
        when(identityQueryPort.findFarmById(1L)).thenReturn(Optional.of(
                new com.smartlivestock.ranch.domain.port.dto.FarmInfo(
                        1L, 1L, "Farm", null, null, "THREE_LEVEL")));
        LegacyFenceAlertEngine legacy = new LegacyFenceAlertEngine(
                fenceRepository, alertRepository, event -> { }, signalRevisionService,
                new FenceBreachDetector(), new ObjectMapper(), suppressionService);
        GpsLogEventConsumer routed = new GpsLogEventConsumer(
                new ObjectMapper(), ioTQueryPort, livestockRepository, identityQueryPort,
                List.of(legacy, threeLevel), locationProjectionService, movementLogRepository,
                movementProfileService, qualityRepository);

        routed.onMessage(message("28.2460", LNG, T0.plus(STEP), "AGENTIC_PLATFORM"));

        verify(threeLevel).onFix(any());
        verify(threeLevel, never()).onRebaseline(any());
        verifyNoInteractions(fenceRepository);
    }

    // ── exit-alert grading evidence flow (design 2026-12-16 §3.4) ────────

    @Test
    void motionEvidenceStepNumberIsPassedToTheEngineContext() {
        FenceAlertEngine threeLevel = org.mockito.Mockito.mock(FenceAlertEngine.class);
        when(threeLevel.mode()).thenReturn("THREE_LEVEL");
        when(identityQueryPort.findFarmById(1L)).thenReturn(Optional.of(
                new com.smartlivestock.ranch.domain.port.dto.FarmInfo(
                        1L, 1L, "Farm", null, null, "THREE_LEVEL")));
        GpsLogEventConsumer routed = new GpsLogEventConsumer(
                new ObjectMapper(), ioTQueryPort, livestockRepository, identityQueryPort,
                List.of(threeLevel), locationProjectionService, movementLogRepository,
                movementProfileService, qualityRepository);
        when(ioTQueryPort.findMotionEvidence(eq(7L), any(), anyInt()))
                .thenReturn(java.util.Optional.of(new com.smartlivestock.ranch.domain.port.dto.MotionEvidence(
                        377, java.math.BigDecimal.ONE, 5, 5)));

        // A fix with real displacement (rest position -> 40 m east) triggers the
        // evidence query; the graded context must carry the step count.
        routed.onMessage(message("28.2460", "112.8515", T0.plus(STEP), "AGENTIC_PLATFORM"));

        org.mockito.ArgumentCaptor<com.smartlivestock.ranch.application.fence.FenceAlertContext> captor =
                org.mockito.ArgumentCaptor.forClass(
                        com.smartlivestock.ranch.application.fence.FenceAlertContext.class);
        verify(threeLevel).onFix(captor.capture());
        assertEquals(Integer.valueOf(377), captor.getValue().stepNumber());
    }

    @Test
    void staticGateOffStillProvidesStepEvidenceForGrading() {
        FenceAlertEngine threeLevel = org.mockito.Mockito.mock(FenceAlertEngine.class);
        when(threeLevel.mode()).thenReturn("THREE_LEVEL");
        when(identityQueryPort.findFarmById(1L)).thenReturn(Optional.of(
                new com.smartlivestock.ranch.domain.port.dto.FarmInfo(
                        1L, 1L, "Farm", null, null, "THREE_LEVEL")));
        GpsLogEventConsumer routed = new GpsLogEventConsumer(
                new ObjectMapper(), ioTQueryPort, livestockRepository, identityQueryPort,
                List.of(threeLevel), locationProjectionService, movementLogRepository,
                movementProfileService, qualityRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(
                routed, "staticGateMode", "OFF");
        when(ioTQueryPort.findMotionEvidence(eq(7L), any(), anyInt()))
                .thenReturn(java.util.Optional.of(new com.smartlivestock.ranch.domain.port.dto.MotionEvidence(
                        12, java.math.BigDecimal.ONE, 5, 5)));

        routed.onMessage(message("28.2460", "112.8515", T0.plus(STEP), "AGENTIC_PLATFORM"));

        org.mockito.ArgumentCaptor<com.smartlivestock.ranch.application.fence.FenceAlertContext> captor =
                org.mockito.ArgumentCaptor.forClass(
                        com.smartlivestock.ranch.application.fence.FenceAlertContext.class);
        verify(threeLevel).onFix(captor.capture());
        // Review M3: the evidence query is independent of the gate mode.
        assertEquals(Integer.valueOf(12), captor.getValue().stepNumber());
    }

    // ── frame GNSS quality passthrough (issue #141) ──────────────────────

    /** A THREE_LEVEL-routed consumer whose engine is captured, not executed. */
    private GpsLogEventConsumer routedConsumer(FenceAlertEngine engine) {
        when(engine.mode()).thenReturn("THREE_LEVEL");
        when(identityQueryPort.findFarmById(1L)).thenReturn(Optional.of(
                new com.smartlivestock.ranch.domain.port.dto.FarmInfo(
                        1L, 1L, "Farm", null, null, "THREE_LEVEL")));
        return new GpsLogEventConsumer(
                new ObjectMapper(), ioTQueryPort, livestockRepository, identityQueryPort,
                List.of(engine), locationProjectionService, movementLogRepository,
                movementProfileService, qualityRepository);
    }

    @Test
    void eventGnssQuality_isPassedToTheEngineContext() throws Exception {
        FenceAlertEngine threeLevel = org.mockito.Mockito.mock(FenceAlertEngine.class);
        GpsLogEventConsumer routed = routedConsumer(threeLevel);
        // The real wire format: the event as the Spring-injected Jackson mapper
        // (JavaTimeModule, ISO instants) serializes it on the gps-log-updated
        // topic, hdop/satelliteCount included (#141).
        ObjectMapper wireMapper = new ObjectMapper()
                .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule())
                .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        String message = wireMapper.writeValueAsString(new com.smartlivestock.iot.domain.event.GpsLogUpdatedEvent(
                7L, new BigDecimal("28.2460"), new BigDecimal("112.8515"),
                null, T0.plus(STEP), "AGENTIC_PLATFORM",
                new BigDecimal("1.2"), 9));

        routed.onMessage(message);

        org.mockito.ArgumentCaptor<com.smartlivestock.ranch.application.fence.FenceAlertContext> captor =
                org.mockito.ArgumentCaptor.forClass(
                        com.smartlivestock.ranch.application.fence.FenceAlertContext.class);
        verify(threeLevel).onFix(captor.capture());
        assertEquals(new BigDecimal("1.2"), captor.getValue().hdop());
        assertEquals(Integer.valueOf(9), captor.getValue().satelliteCount());
    }

    @Test
    void legacyEventWithoutGnssQuality_yieldsNullQualityInContext() throws Exception {
        FenceAlertEngine threeLevel = org.mockito.Mockito.mock(FenceAlertEngine.class);
        GpsLogEventConsumer routed = routedConsumer(threeLevel);
        // Pre-#141 constructor: the serialized message carries null quality
        // (Jackson writes the new fields as null), which must stay null in the
        // context — never fabricated into a good/bad verdict.
        ObjectMapper wireMapper = new ObjectMapper()
                .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule())
                .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        String message = wireMapper.writeValueAsString(new com.smartlivestock.iot.domain.event.GpsLogUpdatedEvent(
                7L, new BigDecimal("28.2460"), new BigDecimal("112.8515"),
                null, T0.plus(STEP), "AGENTIC_PLATFORM"));

        routed.onMessage(message);

        org.mockito.ArgumentCaptor<com.smartlivestock.ranch.application.fence.FenceAlertContext> captor =
                org.mockito.ArgumentCaptor.forClass(
                        com.smartlivestock.ranch.application.fence.FenceAlertContext.class);
        verify(threeLevel).onFix(captor.capture());
        assertNull(captor.getValue().hdop());
        assertNull(captor.getValue().satelliteCount());
    }

    @Test
    void unknownFarmFallsBackToLegacy() {
        when(identityQueryPort.findFarmById(1L)).thenReturn(Optional.empty());

        fix("28.2460", T0.plus(STEP), "AGENTIC_PLATFORM");

        // Legacy evaluation ran: the animal is still inside A, nothing to raise.
        assertTrue(alerts(AlertType.FENCE_BREACH, AlertStatus.ACTIVE).isEmpty());
    }

    // ── NIX-79/D6 (pre-existing) ─────────────────────────────────────────

    @Test
    void onMessage_manualImport_earlyReturn_noFenceDetectionNoPositionUpdate() {
        consumer.onMessage(message("28.2460", LNG, T0.plus(STEP), "MANUAL_IMPORT"));

        verifyNoInteractions(ioTQueryPort, livestockRepository, fenceRepository, alertRepository);
        assertEquals(MovementState.NORMAL, livestock.getMovementState());
        assertTrue(movementStore.isEmpty());
    }

    @Test
    void onMessage_missingSource_treatedAsAgenticPlatform() {
        fix("28.2460", T0.plus(STEP), null);

        // In-flight messages without the source field keep the original behavior
        assertEquals(T0.plus(STEP), livestock.getLastPositionAt());
    }

    // ── fan-out → exit attribution ───────────────────────────────────────

    @Test
    void leavingFenceA_intoOpenGround_raisesOneBreachForA_notOnePerFence() {
        fix("28.2490", T0.plus(STEP), "AGENTIC_PLATFORM");

        List<Alert> breaches = alerts(AlertType.FENCE_BREACH, AlertStatus.ACTIVE);
        assertEquals(1, breaches.size(), "only the fence actually left is reported");
        assertEquals(16L, breaches.get(0).getFenceId());
        assertEquals(Severity.CRITICAL, breaches.get(0).getSeverity());
        assertEquals("RULE", breaches.get(0).getSource());
        assertEquals("alert.fence.breach", breaches.get(0).getMessageKey());
        assertEquals(0, alerts(AlertType.FENCE_APPROACH, AlertStatus.ACTIVE).size());
    }

    @Test
    void datagenFrames_keepDatagenAlertSource() {
        fix("28.2490", T0.plus(STEP), "DATAGEN");

        assertEquals("DATAGEN", alerts(AlertType.FENCE_BREACH, AlertStatus.ACTIVE).get(0).getSource());
    }

    @Test
    void firstFixEver_outsideAllFences_raisesNothing() {
        livestock.reconstitutePosition(null, null, null);

        fix("28.2490", T0, "AGENTIC_PLATFORM");

        assertTrue(alertStore.isEmpty());
        assertEquals(new BigDecimal("28.2490"), livestock.getLastLatitude());
    }

    @Test
    void alreadyInOpenGround_stayingThere_raisesNothingNew() {
        fix("28.2490", T0.plus(STEP), "AGENTIC_PLATFORM");            // A → open ground (breach A)
        fix("28.2495", T0.plus(STEP).plus(STEP), "AGENTIC_PLATFORM"); // wandering on

        assertEquals(1, alertStore.size());
        assertEquals(List.of(16L), fenceIds(alerts(AlertType.FENCE_BREACH, AlertStatus.ACTIVE)));
    }

    // ── transition (rule 1) ──────────────────────────────────────────────

    @Test
    void transition_A_to_B_directly_raisesNothing() {
        fix("28.2520", T0.plus(STEP), "AGENTIC_PLATFORM");

        assertTrue(alertStore.isEmpty());
        assertEquals(new BigDecimal("28.2520"), livestock.getLastLatitude());
    }

    @Test
    void transition_A_into_BsBuffer_raisesNothing() {
        fix("28.2505", T0.plus(STEP), "AGENTIC_PLATFORM");   // inside B's buffer, outside B

        assertTrue(alertStore.isEmpty(), "heading for another paddock is not an alert");
    }

    @Test
    void steppingOutOfA_intoAsBuffer_raisesApproachForAOnly() {
        fix("28.2472", T0.plus(STEP), "AGENTIC_PLATFORM");   // outside A's polygon, inside its buffer

        List<Alert> approaches = alerts(AlertType.FENCE_APPROACH, AlertStatus.ACTIVE);
        assertEquals(1, approaches.size());
        assertEquals(16L, approaches.get(0).getFenceId());
        assertEquals(Severity.WARNING, approaches.get(0).getSeverity());
        assertEquals("alert.fence.approach", approaches.get(0).getMessageKey());
        assertEquals(0, alerts(AlertType.FENCE_BREACH, AlertStatus.ACTIVE).size());
    }

    @Test
    void approach_thenOpenGround_escalatesToBreachAndResolvesApproach() {
        fix("28.2472", T0.plus(STEP), "AGENTIC_PLATFORM");              // A's buffer → approach
        fix("28.2490", T0.plus(STEP).plus(STEP), "AGENTIC_PLATFORM");   // open ground, no new exit

        assertEquals(List.of(16L), fenceIds(alerts(AlertType.FENCE_BREACH, AlertStatus.ACTIVE)));
        assertEquals(List.of(16L), fenceIds(alerts(AlertType.FENCE_APPROACH, AlertStatus.AUTO_RESOLVED)));
    }

    @Test
    void returningInsideAnyFence_resolvesEverything() {
        fix("28.2490", T0.plus(STEP), "AGENTIC_PLATFORM");                       // breach A
        fix("28.2472", T0.plus(STEP.multipliedBy(2)), "AGENTIC_PLATFORM");       // back in A's buffer
        assertEquals(1, alerts(AlertType.FENCE_BREACH, AlertStatus.ACTIVE).size());
        fix("28.2460", T0.plus(STEP.multipliedBy(3)), "AGENTIC_PLATFORM");       // back inside A

        assertEquals(1, alerts(AlertType.FENCE_BREACH, AlertStatus.AUTO_RESOLVED).size());
        assertTrue(alerts(AlertType.FENCE_BREACH, AlertStatus.ACTIVE).isEmpty());
    }

    @Test
    void transitionIntoOverlappingBuffers_ofTheLeftFenceAndAnother_isNoAlert() {
        // A and D are close enough for their buffers to overlap. A fix in the
        // overlap is inside A's buffer AND heading for D: rule 1 says no alert,
        // even though A was just left (review finding on the first version).
        Fence d = fence(30L, "D", "28.2484");            // polygon 28.2474-28.2494, buffer 28.2468-28.2500
        when(fenceRepository.findByFarmId(1L)).thenReturn(List.of(
                fence(16L, "A", "28.2460"), fence(18L, "B", "28.2520"), d));

        fix("28.2472", T0.plus(STEP), "AGENTIC_PLATFORM");   // outside A, in A's buffer, in D's buffer, outside D

        assertTrue(alertStore.isEmpty(), "a transition toward another paddock raises nothing");
        // Control: the same fix with no fence ahead is A's approach warning
        // (see steppingOutOfA_intoAsBuffer_raisesApproachForAOnly).
    }

    @Test
    void legacyApproachAlertsFromTheFanOut_areNotEscalatedOnOpenGround() {
        // Before issue #23 every fence not containing the fix raised an
        // APPROACH, for fences the animal was never near. Such leftovers must
        // not turn into CRITICAL breaches the first time the animal is seen
        // in open ground after the upgrade.
        Alert legacyApproachOnB = new Alert(1L, 10L, 18L,
                AlertType.FENCE_APPROACH, Severity.WARNING, "legacy fan-out");
        legacyApproachOnB.setId(99L);
        alertStore.add(legacyApproachOnB);
        livestock.reconstitutePosition(new BigDecimal("28.2490"), new BigDecimal(LNG), T0);   // open ground

        fix("28.2495", T0.plus(STEP), "AGENTIC_PLATFORM");   // still open ground, no new exit

        assertTrue(alerts(AlertType.FENCE_BREACH, AlertStatus.ACTIVE).isEmpty());
        assertEquals(AlertStatus.ACTIVE, legacyApproachOnB.getStatus(), "left untouched, resolved by a return");
    }

    // ── GPS drift (rulings R5 / R7 / R8) ─────────────────────────────────

    @Test
    void standingAnimalCoordinateJump_isDrift_noAlertNoPositionMove() {
        // Test device 359: two fix points ~218 m apart, alternating every ~14 s.
        Instant t1 = T0.plusSeconds(14);
        fix("28.2460", t1, "AGENTIC_PLATFORM");                    // same place: trusted
        assertEquals(MovementState.NORMAL, livestock.getMovementState());
        assertTrue(alertStore.isEmpty());

        // 218 m east in 14 s = 15 m/s: above the ceiling.
        Instant t2 = t1.plusSeconds(14);
        fix("28.2460", "112.8532", t2);

        assertEquals(MovementState.DRIFT, livestock.getMovementState());
        assertTrue(alertStore.isEmpty(), "a jump must not raise a breach");
        assertEquals(new BigDecimal(LNG), livestock.getLastLongitude(), "credible position stays put");
        assertEquals(t1, livestock.getLastPositionAt());
        verify(locationProjectionService, times(1)).projectCurrentFix(
                anyLong(), anyLong(), anyLong(), any(), any(), any(), any(), anyString());

        // Back on the real spot: trusted again, still nothing to report (R8: no alert).
        Instant t3 = t2.plusSeconds(14);
        fix("28.2460", t3, "AGENTIC_PLATFORM");

        assertEquals(MovementState.NORMAL, livestock.getMovementState());
        assertTrue(alertStore.isEmpty());
        assertEquals(t3, livestock.getLastPositionAt());
        assertEquals(3, movementStore.size());
        assertEquals(0, movementStore.get(1).getDistanceM().signum(), "a jump covers no ground");
        assertTrue(movementStore.get(1).getSpeedMps().doubleValue() > 15.0,
                "implied speed is kept for analysis");
        assertEquals(MovementState.DRIFT, movementStore.get(1).getMovementState());
    }

    @Test
    void enforceStaticGate_holdsCrediblePositionForStationaryDrift() {
        // Real SW7 evidence: steps 0, |a| ≈ 1.06 g, E = 92.69 m. A 111 m
        // excursion is inside 1.5E, so ENFORCE must treat it as drift.
        org.springframework.test.util.ReflectionTestUtils.setField(
                consumer, "staticGateMode", "ENFORCE");
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(7L);
        quality.setEP95M(new BigDecimal("92.69"));
        when(qualityRepository.findById(7L)).thenReturn(Optional.of(quality));
        when(ioTQueryPort.findMotionEvidence(anyLong(), any(), anyInt()))
                .thenReturn(Optional.of(new MotionEvidence(
                        0, new BigDecimal("1.06"), 5, 5)));

        Instant t1 = T0.plusSeconds(14);
        fix("28.2460", t1, "AGENTIC_PLATFORM");                 // still inside, trusted
        Instant t2 = t1.plusSeconds(14);
        fix("28.2480", t2, "AGENTIC_PLATFORM");                 // ~111 m north, still < 139 m envelope

        assertEquals(MovementState.DRIFT, livestock.getMovementState());
        assertTrue(alertStore.isEmpty(), "static drift must not raise a fence alert");
        assertEquals(0, new BigDecimal("28.2460").compareTo(livestock.getLastLatitude()),
                "credible position must not follow the drift frame");
        assertEquals(t1, livestock.getLastPositionAt());
        verify(locationProjectionService, times(1)).projectCurrentFix(
                anyLong(), anyLong(), anyLong(), any(), any(), any(), any(), anyString());
    }

    @Test
    void evidenceQueryFailure_doesNotLoseTheFix() {
        when(ioTQueryPort.findMotionEvidence(anyLong(), any(), anyInt()))
                .thenThrow(new RuntimeException("db down"));

        Instant at = T0.plus(STEP);
        fix("28.2461", at, "AGENTIC_PLATFORM");

        assertEquals(0, new BigDecimal("28.2461").compareTo(livestock.getLastLatitude()),
                "the fix must still advance when the shadow evidence query fails");
        assertEquals(at, livestock.getLastPositionAt());
    }

    @Test
    void repeatedJumpPoint_isNotATransport() {
        // Test device 359 reports A A B A B B A: the bad point sometimes comes
        // twice in a row, which is still a jump (the second B is ~6 m/s from
        // the held A), never a vehicle moving on.
        fix("28.2460", "112.8532", T0.plusSeconds(18));   // B: drift
        fix("28.2460", "112.8532", T0.plusSeconds(34));   // B again
        assertEquals(MovementState.DRIFT, livestock.getMovementState());
        assertEquals(new BigDecimal(LNG), livestock.getLastLongitude(), "credible position still held at A");
        assertEquals(new BigDecimal("112.8532"), livestock.getLastFixLongitude(), "raw fix advanced to B");

        fix("28.2460", T0.plusSeconds(49), "AGENTIC_PLATFORM");               // back at A
        assertEquals(MovementState.NORMAL, livestock.getMovementState());
        assertTrue(alertStore.isEmpty());
    }

    @Test
    void theSameBadPointReportedThreeTimesInARow_isNotATransport() {
        // B B B: the second and third steps go nowhere, so they have no
        // heading. "Three fixes heading the same way" needs a direction; a
        // point repeated is not a vehicle (review finding on the first pass:
        // atan2(0, 0) used to call a zero step "north").
        // (15.5, 7.7 and 5.2 m/s from the held A: every B is beyond the ceiling)
        Instant t = T0;
        for (int i = 0; i < 3; i++) {
            t = t.plusSeconds(14);
            fix("28.2460", "112.8532", t);
        }
        assertEquals(MovementState.DRIFT, livestock.getMovementState());
        assertEquals(3, livestock.getDriftStreak());
        assertNull(livestock.getDriftPrevBearing(), "the last step went nowhere: no heading kept");
        assertEquals(new BigDecimal(LNG), livestock.getLastLongitude(), "credible position still held at A");
        assertTrue(alertStore.isEmpty());

        fix("28.2460", t.plusSeconds(14), "AGENTIC_PLATFORM");   // back home: trusted, no alert
        assertEquals(MovementState.NORMAL, livestock.getMovementState());
        assertTrue(alertStore.isEmpty());
    }

    @Test
    void jumpAndReturn_neverBecomesTransport_evenWithLongRuns() {
        // East, west, east, west... for many fixes: three drift fixes in a row
        // never head the same way, so the animal is never "transported".
        Instant t = T0;
        for (int i = 0; i < 12; i++) {
            t = t.plusSeconds(14);
            fix("28.2460", i % 2 == 0 ? "112.8532" : "112.8510", t);
            assertTrue(livestock.getMovementState() == MovementState.DRIFT
                            || livestock.getMovementState() == MovementState.NORMAL,
                    "never TRANSPORT: " + livestock.getMovementState());
        }
        assertTrue(alertStore.isEmpty());
    }

    @Test
    void aSprintBeyondTheThreshold_isDrift_andNeverAlerts() {
        // 240 m in 30 s = 8 m/s is beyond what cattle can sustain on their own;
        // at any real reporting cadence such a fix is a jump or a vehicle, and
        // the fix that follows re-baselines without an alert (ruling R8).
        fix("28.2482", T0.plusSeconds(30), "AGENTIC_PLATFORM");
        assertEquals(MovementState.DRIFT, livestock.getMovementState());

        fix("28.2490", T0.plusSeconds(30).plus(STEP), "AGENTIC_PLATFORM");   // still outside, slow now

        assertEquals(MovementState.NORMAL, livestock.getMovementState());
        assertTrue(alertStore.isEmpty(), "continuity was broken: no exit to attribute");
    }

    @Test
    void driftThenReturnInside_closesTheOpenBreach() {
        fix("28.2490", T0.plus(STEP), "AGENTIC_PLATFORM");                        // A → open ground: breach A
        assertEquals(1, alerts(AlertType.FENCE_BREACH, AlertStatus.ACTIVE).size());
        fix("28.2460", T0.plus(STEP).plusSeconds(14), "AGENTIC_PLATFORM");        // teleport home: drift
        assertEquals(MovementState.DRIFT, livestock.getMovementState());
        assertEquals(1, alerts(AlertType.FENCE_BREACH, AlertStatus.ACTIVE).size(),
                "a drift fix neither raises nor resolves");
        fix("28.2460", T0.plus(STEP.multipliedBy(2)), "AGENTIC_PLATFORM");        // home again, slow: trusted

        assertEquals(MovementState.NORMAL, livestock.getMovementState());
        assertTrue(alerts(AlertType.FENCE_BREACH, AlertStatus.ACTIVE).isEmpty(),
                "back inside a fence: the open breach is closed");
        assertEquals(1, alerts(AlertType.FENCE_BREACH, AlertStatus.AUTO_RESOLVED).size());
    }

    // ── transport (ruling R5: three drift fixes heading the same way) ────

    @Test
    void threeDriftFixesHeadingTheSameWay_isTransport_trackedNotAlerted() {
        when(ioTQueryPort.findMotionEvidence(anyLong(), any(), anyInt()))
                .thenReturn(Optional.of(new MotionEvidence(
                        10, new BigDecimal("3.5"), 0, 5)));
        // 2.2 km north every 5 min = 7.3 m/s: beyond the ceiling every step.
        Instant t1 = T0.plus(Duration.ofMinutes(5));
        fix("28.2660", t1, "AGENTIC_PLATFORM");
        assertEquals(MovementState.DRIFT, livestock.getMovementState(), "the first jump is only drift");
        assertEquals(new BigDecimal("28.2460"), livestock.getLastLatitude(), "credible position held");

        fix("28.2860", t1.plus(Duration.ofMinutes(5)), "AGENTIC_PLATFORM");
        assertEquals(MovementState.DRIFT, livestock.getMovementState(), "two fixes cannot show a direction");
        assertEquals(new BigDecimal("28.2460"), livestock.getLastLatitude(), "still held");

        fix("28.3060", t1.plus(Duration.ofMinutes(10)), "AGENTIC_PLATFORM");
        assertEquals(MovementState.TRANSPORT, livestock.getMovementState(),
                "third fix, same heading: a vehicle moving the animal");
        assertEquals(new BigDecimal("28.3060"), livestock.getLastLatitude(), "transport tracks the animal");

        fix("28.3260", t1.plus(Duration.ofMinutes(15)), "AGENTIC_PLATFORM");
        assertEquals(MovementState.TRANSPORT, livestock.getMovementState());

        // Unloaded far from every fence: two trusted fixes end the transport.
        Instant t5 = t1.plus(Duration.ofMinutes(20));
        fix("28.3261", t5, "AGENTIC_PLATFORM");
        assertEquals(MovementState.RECOVERING, livestock.getMovementState());
        fix("28.3262", t5.plus(Duration.ofMinutes(5)), "AGENTIC_PLATFORM");
        assertEquals(MovementState.NORMAL, livestock.getMovementState());

        assertTrue(alertStore.isEmpty(), "a transported animal raised no breach (R8)");
    }

    @Test
    void sameHeadingButNoMovementEvidence_staysDriftAndHoldsPosition() {
        // Far LBS point repeated with step 0 and a 2.1 g spike: neither
        // heading nor acceleration alone may open a transport.
        when(ioTQueryPort.findMotionEvidence(anyLong(), any(), anyInt()))
                .thenReturn(Optional.of(new MotionEvidence(
                        0, new BigDecimal("2.106"), 5, 5)));

        Instant t1 = T0.plus(Duration.ofMinutes(5));
        fix("28.2660", t1, "AGENTIC_PLATFORM");
        fix("28.2860", t1.plus(Duration.ofMinutes(5)), "AGENTIC_PLATFORM");
        fix("28.3060", t1.plus(Duration.ofMinutes(10)), "AGENTIC_PLATFORM");

        assertEquals(MovementState.DRIFT, livestock.getMovementState(),
                "no steps and light acceleration: not a transport");
        assertEquals(new BigDecimal("28.2460"), livestock.getLastLatitude(),
                "credible position must stay at the real point");
        assertTrue(alertStore.isEmpty());
    }

    @Test
    void transportRecoveryInsideAFence_closesTheOpenBreach() {
        when(ioTQueryPort.findMotionEvidence(anyLong(), any(), anyInt()))
                .thenReturn(Optional.of(new MotionEvidence(
                        10, new BigDecimal("3.5"), 0, 5)));
        fix("28.2490", T0.plus(STEP), "AGENTIC_PLATFORM");                     // breach A, credible at 28.2490
        // Carried north in three same-heading steps of ~111 m every 20 s (5.6 m/s),
        // landing inside paddock B (28.2510-28.2530).
        Instant t = T0.plus(STEP);
        for (String lat : List.of("28.2500", "28.2510", "28.2520")) {
            t = t.plusSeconds(20);
            fix(lat, t, "AGENTIC_PLATFORM");
        }
        assertEquals(MovementState.TRANSPORT, livestock.getMovementState());

        t = t.plusSeconds(20);
        fix("28.2520", t, "AGENTIC_PLATFORM");                                 // unloaded, standing still in B

        assertEquals(MovementState.RECOVERING, livestock.getMovementState());
        assertTrue(alerts(AlertType.FENCE_BREACH, AlertStatus.ACTIVE).isEmpty(),
                "inside a fence again: the open breach is closed even while recovering");
        assertEquals(1, alerts(AlertType.FENCE_BREACH, AlertStatus.AUTO_RESOLVED).size());
    }

    @Test
    void driftFixesTurningBack_stayDrift() {
        // east, west, east, west every 10 s (21.6, 10.8, 7.2, 5.4 m/s from the
        // held A): never three in a row the same way, so never a transport.
        Instant t = T0;
        for (String lng : List.of("112.8532", "112.8488", "112.8532", "112.8488")) {
            t = t.plusSeconds(10);
            fix("28.2460", lng, t);
        }
        assertEquals(MovementState.DRIFT, livestock.getMovementState());
        assertEquals(4, livestock.getDriftStreak());
        assertEquals(new BigDecimal(LNG), livestock.getLastLongitude(), "credible position held");
        assertTrue(alertStore.isEmpty());
    }

    @Test
    void aBendingRoadIsStillTheSameHeading() {
        when(ioTQueryPort.findMotionEvidence(anyLong(), any(), anyInt()))
                .thenReturn(Optional.of(new MotionEvidence(
                        10, new BigDecimal("3.5"), 0, 5)));
        // 60° apart is the tolerance (ruling D4): a vehicle taking a bend is a transport.
        double lat = 28.2460, lng = 112.8510;
        Instant t = T0;
        double[] bearings = {30, 30, 80};
        for (int i = 0; i < 3; i++) {
            double dLat = 0.022 * Math.cos(Math.toRadians(bearings[i]));
            double dLng = 0.022 * Math.sin(Math.toRadians(bearings[i]))
                    / Math.cos(Math.toRadians(lat));
            lat += dLat; lng += dLng; t = t.plusSeconds(300);
            fix(BigDecimal.valueOf(lat).toPlainString(), BigDecimal.valueOf(lng).toPlainString(), t);
        }
        assertEquals(MovementState.TRANSPORT, livestock.getMovementState());
    }

    // ── broken continuity (ruling D5) ────────────────────────────────────

    @Test
    void aGapLongerThanTwelveHours_rebaselinesWithoutAlert() {
        // Device offline overnight, the animal reappears outside every fence:
        // no exit can be attributed across the gap.
        fix("28.2490", T0.plus(Duration.ofHours(13)), "AGENTIC_PLATFORM");

        assertEquals(MovementState.NORMAL, livestock.getMovementState());
        assertEquals(new BigDecimal("28.2490"), livestock.getLastLatitude(), "position re-baselined");
        assertTrue(alertStore.isEmpty());
        assertNull(movementStore.get(0).getSpeedMps(), "no speed can be inferred across the gap");
        assertEquals(0, movementStore.get(0).getDistanceM().signum(), "no segment across the gap");
        assertNull(movementStore.get(0).getPrevRecordedAt());
    }

    @Test
    void aReappearanceAThousandKilometresAway_doesNotOverflowTheMovementRow() {
        // 9 degrees of latitude south after a day offline: the distance is
        // real but no segment can be inferred, so nothing is written that
        // the NUMERIC(8,2) column could not hold (a failed insert would
        // roll the fix back and retry forever).
        fix("19.2460", T0.plus(Duration.ofHours(26)), "AGENTIC_PLATFORM");

        assertEquals(MovementState.NORMAL, livestock.getMovementState());
        assertEquals(0, movementStore.get(0).getDistanceM().signum());
        assertEquals(new BigDecimal("19.2460"), livestock.getLastLatitude());
        assertTrue(alertStore.isEmpty());
    }

    // ── per-animal threshold (rulings R7 / D2) ───────────────────────────

    @Test
    void aLearnedProfileTightensTheRuler_forAQuietAnimal() {
        // This animal's own picture says 2 m/s: a 9 m/s step is a jump for it,
        // and so is anything between its threshold and the species ceiling.
        threshold.set(2.0);

        fix("28.2482", T0.plus(Duration.ofMinutes(10)), "AGENTIC_PLATFORM");   // 245 m in 10 min ≈ 0.4 m/s: fine
        assertEquals(MovementState.NORMAL, livestock.getMovementState());

        fix("28.2482", "112.8560", T0.plus(Duration.ofMinutes(11)));   // 540 m in 60 s = 9 m/s
        assertEquals(MovementState.DRIFT, livestock.getMovementState());
    }

    @Test
    void aModerateStepIsDriftOnlyUnderATightProfile() {
        // 3 m/s: trusted under the species ceiling, drift under a learned 2 m/s ruler.
        Instant at = T0.plusSeconds(100);
        fix("28.2460", "112.8540", at);
        assertEquals(MovementState.NORMAL, livestock.getMovementState(), "3 m/s < 5 m/s species ceiling");

        Livestock quiet = new Livestock(1L, "C002", "ANGUS", "FEMALE", null, null);
        quiet.setId(11L);
        quiet.reconstitutePosition(new BigDecimal("28.2460"), new BigDecimal(LNG), T0);
        when(livestockRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(quiet));
        when(ioTQueryPort.findActiveInstallation(8L)).thenReturn(Optional.of(new InstallationInfo(1L, 8L, 11L)));
        threshold.set(2.0);

        consumer.onMessage(message("28.2460", "112.8540", at, "AGENTIC_PLATFORM").replace("\"deviceId\":7", "\"deviceId\":8"));

        assertEquals(MovementState.DRIFT, quiet.getMovementState(), "the same step is a jump for a quiet animal");
    }

    // ── stale / redelivered fixes ────────────────────────────────────────

    @Test
    void staleOrRedeliveredFix_isSkippedEntirely() {
        // The raw fix clock (T0) is what frames are compared against.
        livestock.recordFix(new BigDecimal("28.2460"), new BigDecimal(LNG), T0);
        fix("28.2490", T0, "AGENTIC_PLATFORM");                    // same recordedAt as the last fix
        fix("28.2495", T0.minusSeconds(60), "AGENTIC_PLATFORM");    // older than the last fix

        assertEquals(new BigDecimal("28.2460"), livestock.getLastLatitude());
        assertEquals(T0, livestock.getLastPositionAt());
        assertTrue(alertStore.isEmpty());
        assertTrue(movementStore.isEmpty());
        verify(livestockRepository, never()).save(any());
    }

    @Test
    void aSlowClockedDevice_isNotDroppedAfterTheUpgrade() {
        // Before issue #23 the credible position was stamped with the SERVER
        // clock; the raw fix clock did not exist. A device whose clock runs
        // behind the server must not have every frame dropped as "stale" on
        // the strength of that server stamp (review finding).
        livestock.reconstitutePosition(new BigDecimal("28.2460"), new BigDecimal(LNG), Instant.now());
        assertNull(livestock.getLastFixAt(), "pre-upgrade row: no raw fix clock yet");

        fix("28.2460", Instant.now().minus(Duration.ofMinutes(5)), "AGENTIC_PLATFORM");

        assertEquals(1, movementStore.size(), "the frame is processed, not dropped");
        assertEquals(MovementState.NORMAL, livestock.getMovementState());
        // Its own clock gap could not be inferred (the server stamp is ahead), so
        // it re-baselined silently; the next frame is judged normally.
        fix("28.2462", Instant.now().minus(Duration.ofMinutes(4)), "AGENTIC_PLATFORM");
        assertEquals(2, movementStore.size());
        assertTrue(movementStore.get(1).getSpeedMps() != null);
    }

    @Test
    void anInvalidFix_isSkippedEntirely() {
        // (0,0) is the "no fix" marker: it must not move the animal, count as
        // a re-baseline, or be recorded.
        consumer.onMessage(message("0", "0", T0.plus(STEP), "AGENTIC_PLATFORM"));
        consumer.onMessage(message("95.0", LNG, T0.plus(STEP), "AGENTIC_PLATFORM"));

        assertEquals(new BigDecimal("28.2460"), livestock.getLastLatitude());
        assertEquals(T0, livestock.getLastPositionAt());
        assertTrue(movementStore.isEmpty());
        assertTrue(alertStore.isEmpty());
    }

    @Test
    void redeliveredDriftFix_isDroppedByTheRawFixClock() {
        Instant t1 = T0.plusSeconds(18);
        fix("28.2460", "112.8532", t1);   // B: drift
        assertEquals(1, movementStore.size());

        fix("28.2460", "112.8532", t1);   // same frame again

        assertEquals(1, movementStore.size(), "the credible clock is still at T0, the raw clock at t1");
        assertEquals(MovementState.DRIFT, livestock.getMovementState());
    }

    @Test
    void futureStampedFix_cannotHoldTheStaleClockAheadOfRealTime() {
        Instant oneDayAhead = Instant.now().plus(Duration.ofDays(1));

        consumer.onMessage(message("28.2460", LNG, oneDayAhead, "AGENTIC_PLATFORM"));

        assertTrue(livestock.getLastFixAt().isAfter(Instant.now().minusSeconds(1)));
        assertTrue(livestock.getLastFixAt().isBefore(Instant.now().plus(Duration.ofMinutes(6))),
                "clock clamped to now + tolerance, got " + livestock.getLastFixAt());
    }

    // ── movement record ──────────────────────────────────────────────────

    @Test
    void movementRecord_measuresFromTheCredibleFix() {
        fix("28.2462", T0.plus(STEP), "AGENTIC_PLATFORM");   // ~22 m north, still inside A

        assertEquals(1, movementStore.size());
        LivestockMovementLog log = movementStore.get(0);
        assertEquals(10L, log.getLivestockId());
        assertEquals(7L, log.getDeviceId());
        assertEquals(1L, log.getFarmId());
        assertEquals(T0, log.getPrevRecordedAt());
        assertEquals(T0.plus(STEP), log.getRecordedAt());
        assertEquals(MovementState.NORMAL, log.getMovementState());
        assertEquals("AGENTIC_PLATFORM", log.getSource());
        assertTrue(log.getDistanceM().doubleValue() > 15 && log.getDistanceM().doubleValue() < 30,
                "haversine between the two fixes, got " + log.getDistanceM());
        assertTrue(log.getSpeedMps().doubleValue() > 0);
        assertTrue(alertStore.isEmpty());
    }

    @Test
    void firstFix_speedUnknown_distanceZero() {
        livestock.reconstitutePosition(null, null, null);

        fix("28.2460", T0, "AGENTIC_PLATFORM");

        assertEquals(1, movementStore.size());
        assertNull(movementStore.get(0).getSpeedMps());
        assertNull(movementStore.get(0).getPrevRecordedAt());
        assertEquals(0, movementStore.get(0).getDistanceM().signum());
    }
}
