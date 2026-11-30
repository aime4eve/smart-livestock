package com.smartlivestock.ranch.infrastructure.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.signal.SignalLocationProjectionService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.LivestockMovementLog;
import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.InstallationInfo;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Issue #23 — fence evaluation under the movement rules confirmed 2026-11-30:
 * exit attribution instead of fan-out, transition without breach, untrusted
 * fixes never move the credible position nor alert.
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
    @Mock private SignalLocationProjectionService locationProjectionService;
    @Mock private SignalRevisionService signalRevisionService;
    @Mock private LivestockMovementLogRepository movementLogRepository;

    private final List<Alert> alertStore = new ArrayList<>();
    private final List<LivestockMovementLog> movementStore = new ArrayList<>();
    private GpsLogEventConsumer consumer;
    private Livestock livestock;

    @BeforeEach
    void setUp() {
        // Real detector: the buffer test is plain geometry.
        consumer = new GpsLogEventConsumer(
                new ObjectMapper(), ioTQueryPort, livestockRepository,
                fenceRepository, alertRepository, event -> { }, new FenceBreachDetector(),
                locationProjectionService, signalRevisionService, movementLogRepository);

        livestock = new Livestock(1L, "C001", "ANGUS", "FEMALE", null, null);
        livestock.setId(10L);
        livestock.reconstitutePosition(new BigDecimal("28.2460"), new BigDecimal(LNG), T0);   // inside A
        lenient().when(ioTQueryPort.findActiveInstallation(7L))
                .thenReturn(Optional.of(new InstallationInfo(1L, 7L, 10L)));
        lenient().when(livestockRepository.findById(10L)).thenReturn(Optional.of(livestock));
        lenient().when(livestockRepository.save(any(Livestock.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        lenient().when(fenceRepository.findByFarmId(1L)).thenReturn(List.of(
                fence(16L, "A", "28.2460"),
                fence(18L, "B", "28.2520"),
                fence(21L, "C", "28.2400")));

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

    private List<Alert> alerts(AlertType type, AlertStatus status) {
        return alertStore.stream().filter(a -> a.getType() == type && a.getStatus() == status).toList();
    }

    private static List<Long> fenceIds(List<Alert> alerts) {
        return alerts.stream().map(Alert::getFenceId).toList();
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

    @Test
    void futureStampedFix_cannotHoldTheStaleClockAheadOfRealTime() {
        Instant oneDayAhead = Instant.now().plus(Duration.ofDays(1));

        consumer.onMessage(message("28.2460", LNG, oneDayAhead, "AGENTIC_PLATFORM"));

        assertTrue(livestock.getLastFixAt().isAfter(Instant.now().minusSeconds(1)));
        assertTrue(livestock.getLastFixAt().isBefore(Instant.now().plus(Duration.ofMinutes(6))),
                "clock clamped to now + tolerance, got " + livestock.getLastFixAt());
    }

    // ── untrusted fixes (rule 2) ─────────────────────────────────────────

    @Test
    void standingAnimalCoordinateJump_isSuspect_noAlertNoPositionMove() {
        // Test device 359: two fix points ~218 m apart, alternating every ~14 s.
        Instant t1 = T0.plusSeconds(14);
        fix("28.2460", t1, "AGENTIC_PLATFORM");                    // same place: trusted
        assertEquals(MovementState.NORMAL, livestock.getMovementState());
        assertTrue(alertStore.isEmpty());

        // 218 m east in 14 s = 15 m/s: above the cattle ceiling.
        Instant t2 = t1.plusSeconds(14);
        consumer.onMessage(message("28.2460", "112.8532", t2, "AGENTIC_PLATFORM"));

        assertEquals(MovementState.SUSPECT, livestock.getMovementState());
        assertTrue(alertStore.isEmpty(), "a jump must not raise a breach");
        assertEquals(new BigDecimal(LNG), livestock.getLastLongitude(), "credible position stays put");
        assertEquals(t1, livestock.getLastPositionAt());
        verify(locationProjectionService, times(1)).projectCurrentFix(
                anyLong(), anyLong(), anyLong(), any(), any(), any(), any(), anyString());

        // Back on the real spot: trusted again, still nothing to report.
        Instant t3 = t2.plusSeconds(14);
        fix("28.2460", t3, "AGENTIC_PLATFORM");

        assertEquals(MovementState.NORMAL, livestock.getMovementState());
        assertTrue(alertStore.isEmpty());
        assertEquals(t3, livestock.getLastPositionAt());
        assertEquals(3, movementStore.size());
        assertEquals(0, movementStore.get(1).getDistanceM().signum(), "a jump covers no ground");
        assertTrue(movementStore.get(1).getSpeedMps().doubleValue() > 15.0,
                "implied speed is kept for analysis");
        assertEquals(MovementState.SUSPECT, movementStore.get(1).getMovementState());
    }

    @Test
    void vehicleTransport_isTrackedNotAlerted_untilTwoTrustedFixes() {
        // 2.2 km north in 5 min = 7.4 m/s: untrusted.
        Instant t1 = T0.plus(Duration.ofMinutes(5));
        fix("28.2660", t1, "AGENTIC_PLATFORM");
        assertEquals(MovementState.SUSPECT, livestock.getMovementState());
        assertEquals(new BigDecimal("28.2460"), livestock.getLastLatitude());

        Instant t2 = t1.plus(Duration.ofMinutes(5));
        fix("28.2860", t2, "AGENTIC_PLATFORM");
        assertEquals(MovementState.TRANSPORT, livestock.getMovementState());
        assertEquals(new BigDecimal("28.2860"), livestock.getLastLatitude(), "transport tracks the animal");

        Instant t3 = t2.plus(Duration.ofMinutes(5));
        fix("28.3060", t3, "AGENTIC_PLATFORM");
        assertEquals(MovementState.TRANSPORT, livestock.getMovementState());

        // Unloaded far from every fence: two trusted fixes end the transport.
        Instant t4 = t3.plus(Duration.ofMinutes(5));
        fix("28.3061", t4, "AGENTIC_PLATFORM");
        assertEquals(MovementState.RECOVERING, livestock.getMovementState());
        assertTrue(alertStore.isEmpty(), "first trusted fix is still inside the transport window");

        Instant t5 = t4.plus(Duration.ofMinutes(5));
        fix("28.3062", t5, "AGENTIC_PLATFORM");
        assertEquals(MovementState.NORMAL, livestock.getMovementState());

        assertTrue(alertStore.isEmpty(), "a transported animal raised no breach");
    }

    @Test
    void realEscapeAtARun_isReportedOnTheNextFix() {
        // 240 m in 30 s = 8 m/s is untrusted for cattle, so the credible position holds...
        fix("28.2482", T0.plusSeconds(30), "AGENTIC_PLATFORM");
        assertEquals(MovementState.SUSPECT, livestock.getMovementState());

        // ...and the next trusted fix still sees the animal leaving A.
        fix("28.2490", T0.plusSeconds(30).plus(STEP), "AGENTIC_PLATFORM");

        assertEquals(List.of(16L), fenceIds(alerts(AlertType.FENCE_BREACH, AlertStatus.ACTIVE)));
    }

    @Test
    void repeatedJumpPoint_isNotATransport_andKeepsTheCrediblePosition() {
        // Test device 359 reports A A B A B B A: the bad point sometimes comes
        // twice in a row, which is still untrusted from the held credible
        // point (218 m in 34 s) but is not a vehicle moving away.
        Instant t1 = T0.plusSeconds(18);
        consumer.onMessage(message("28.2460", "112.8532", t1, "AGENTIC_PLATFORM"));   // B
        assertEquals(MovementState.SUSPECT, livestock.getMovementState());

        Instant t2 = t1.plusSeconds(16);
        consumer.onMessage(message("28.2460", "112.8532", t2, "AGENTIC_PLATFORM"));   // B again
        assertEquals(MovementState.SUSPECT, livestock.getMovementState(),
                "the same jump point reported again is not a transport");
        assertEquals(new BigDecimal(LNG), livestock.getLastLongitude(), "credible position still held at A");
        assertEquals(T0, livestock.getLastPositionAt());
        assertEquals(new BigDecimal("112.8532"), livestock.getLastFixLongitude(), "raw fix advanced to B");
        assertEquals(t2, livestock.getLastFixAt());

        Instant t3 = t2.plusSeconds(15);
        fix("28.2460", t3, "AGENTIC_PLATFORM");                                         // back at A
        assertEquals(MovementState.NORMAL, livestock.getMovementState());
        assertEquals(t3, livestock.getLastPositionAt());
        assertTrue(alertStore.isEmpty());
    }

    @Test
    void redeliveredSuspectFix_isDroppedByTheRawFixClock() {
        Instant t1 = T0.plusSeconds(18);
        consumer.onMessage(message("28.2460", "112.8532", t1, "AGENTIC_PLATFORM"));   // B: suspect
        assertEquals(1, movementStore.size());

        consumer.onMessage(message("28.2460", "112.8532", t1, "AGENTIC_PLATFORM"));   // same frame again

        assertEquals(1, movementStore.size(), "the credible clock is still at T0, the raw clock at t1");
        assertEquals(MovementState.SUSPECT, livestock.getMovementState());
    }

    // ── stale / redelivered fixes ────────────────────────────────────────

    @Test
    void staleOrRedeliveredFix_isSkippedEntirely() {
        fix("28.2490", T0, "AGENTIC_PLATFORM");                    // same recordedAt as the position
        fix("28.2495", T0.minusSeconds(60), "AGENTIC_PLATFORM");    // older than the position

        assertEquals(new BigDecimal("28.2460"), livestock.getLastLatitude());
        assertEquals(T0, livestock.getLastPositionAt());
        assertTrue(alertStore.isEmpty());
        assertTrue(movementStore.isEmpty());
        verify(livestockRepository, never()).save(any());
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
        assertNotNull(log.getSpeedMps());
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
