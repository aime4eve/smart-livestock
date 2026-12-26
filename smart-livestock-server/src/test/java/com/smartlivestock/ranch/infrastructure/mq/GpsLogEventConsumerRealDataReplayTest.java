package com.smartlivestock.ranch.infrastructure.mq;

import com.fasterxml.jackson.databind.JsonNode;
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
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.InstallationInfo;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceBreachDetector;
import com.smartlivestock.shared.domain.LivestockSpecies;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Issue #23 — replay of REAL test-environment data through the new fence
 * evaluation.
 *
 * <p>2026-11-28, farm 1, device 359 (livestock 26): the animal stood still
 * all day while its device alternated between two fix points ~218 m apart
 * every 14-26 s. Under the per-fix evaluation that produced 64 fence alerts
 * in twelve minutes. Fixtures under {@code src/test/resources/issue23} are
 * the four farm fences (vertices + buffer polygons) and the 45 fixes of that
 * day, exported from the test database and then shifted by one constant
 * offset (fences and fixes alike, 6 decimals): every containment and distance
 * is preserved, the real-world location is not published. Fence names are
 * anonymised.
 */
@ExtendWith(MockitoExtension.class)
class GpsLogEventConsumerRealDataReplayTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Mock private IoTQueryPort ioTQueryPort;
    @Mock private LivestockRepository livestockRepository;
    @Mock private FenceRepository fenceRepository;
    @Mock private AlertRepository alertRepository;
    @Mock private com.smartlivestock.ranch.domain.port.IdentityQueryPort identityQueryPort;
    @Mock private SignalLocationProjectionService locationProjectionService;
    @Mock private SignalRevisionService signalRevisionService;
    @Mock private LivestockMovementLogRepository movementLogRepository;
    @Mock private com.smartlivestock.ranch.application.service.MovementProfileService movementProfileService;
    @Mock private com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository qualityRepository;

    private final List<Alert> alertStore = new ArrayList<>();
    private final List<LivestockMovementLog> movementStore = new ArrayList<>();
    private GpsLogEventConsumer consumer;
    private Livestock livestock;

    @BeforeEach
    void setUp() throws Exception {
        com.smartlivestock.ranch.application.fence.LegacyFenceAlertEngine legacyEngine =
                new com.smartlivestock.ranch.application.fence.LegacyFenceAlertEngine(
                        fenceRepository, alertRepository, event -> { }, signalRevisionService,
                        new FenceBreachDetector(), JSON,
                        org.mockito.Mockito.mock(
                                com.smartlivestock.ranch.application.service.AlertSuppressionService.class));
        consumer = new GpsLogEventConsumer(
                JSON, ioTQueryPort, livestockRepository, identityQueryPort,
                List.of(legacyEngine),
                locationProjectionService, movementLogRepository, movementProfileService, qualityRepository);
        // No learned profile for this animal: its ruler is the species ceiling.
        lenient().when(movementProfileService.thresholdFor(any(Livestock.class)))
                .thenAnswer(inv -> ((Livestock) inv.getArgument(0)).getSpecies().normalMaxSpeedMps());

        livestock = new Livestock(1L, "L26", "ANGUS", "FEMALE", null, null);
        livestock.setId(26L);
        lenient().when(ioTQueryPort.findActiveInstallation(359L))
                .thenReturn(Optional.of(new InstallationInfo(1L, 359L, 26L)));
        lenient().when(livestockRepository.findByIdForUpdate(26L)).thenReturn(Optional.of(livestock));
        lenient().when(livestockRepository.save(any(Livestock.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        lenient().when(fenceRepository.findByFarmId(1L)).thenReturn(loadFences());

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

    private static JsonNode fixture(String name) throws Exception {
        try (InputStream in = GpsLogEventConsumerRealDataReplayTest.class
                .getResourceAsStream("/issue23/" + name)) {
            return JSON.readTree(in);
        }
    }

    private static List<Fence> loadFences() throws Exception {
        List<Fence> fences = new ArrayList<>();
        for (JsonNode f : fixture("farm1-fences.json")) {
            Fence fence = new Fence(1L, f.get("name").asText(), points(f.get("vertices")), "#4CAF50");
            fence.setId(f.get("id").asLong());
            fence.setBufferPolygon(points(f.get("buffer")));
            fences.add(fence);
        }
        return fences;
    }

    private static List<GpsCoordinate> points(JsonNode array) {
        List<GpsCoordinate> out = new ArrayList<>();
        for (JsonNode p : array) {
            out.add(new GpsCoordinate(new BigDecimal(p.get("latitude").asText()),
                    new BigDecimal(p.get("longitude").asText())));
        }
        return out;
    }

    private static List<JsonNode> fixes() throws Exception {
        List<JsonNode> out = new ArrayList<>();
        fixture("device359-20261128.json").forEach(out::add);
        return out;
    }

    private void replay(List<JsonNode> fixes) {
        for (JsonNode fix : fixes) {
            consumer.onMessage("{\"deviceId\":359,\"latitude\":\"" + fix.get("lat").asText()
                    + "\",\"longitude\":\"" + fix.get("lng").asText()
                    + "\",\"recordedAt\":\"" + fix.get("at").asText()
                    + "\",\"source\":\"" + fix.get("src").asText() + "\"}");
        }
    }

    @Test
    void standingAnimalAlternatingFixes_areDrift_raiseNoAlert() throws Exception {
        List<JsonNode> fixes = fixes();
        assertEquals(45, fixes.size(), "the exported day has 45 fixes");
        assertTrue(loadFences().size() == 4, "farm 1 had four active fences that day");

        replay(fixes);

        assertEquals(0, alertStore.size(),
                "the old per-fix evaluation raised 64 fence alerts for this day; none is legitimate");
        assertEquals(45, movementStore.size(), "every fix is still recorded");
        assertEquals(MovementState.NORMAL, livestock.getMovementState());
        BigDecimal credited = movementStore.stream()
                .map(LivestockMovementLog::getDistanceM).reduce(BigDecimal.ZERO, BigDecimal::add);
        // The animal never moved: the only non-zero segments are the withheld jumps.
        assertEquals(0, credited.signum(), "a standing animal covers no ground, credited " + credited);
        long driftFixes = movementStore.stream()
                .filter(m -> m.getMovementState() == MovementState.DRIFT).count();
        long transports = movementStore.stream()
                .filter(m -> m.getMovementState() == MovementState.TRANSPORT).count();
        assertTrue(driftFixes > 0 && driftFixes < 45, "the alternation is flagged as drift, got " + driftFixes);
        assertEquals(0, transports, "a jumping device never reads as a vehicle: three fixes never head the same way");
    }

    @Test
    void sameReplayUnderTheLegacyCeiling_reproducesTheAlertStorm() throws Exception {
        // Control: with the pre-issue-23 15 m/s ceiling nothing is untrusted,
        // so every A -> B jump is a real exit of fence 16 and raises a breach
        // (resolved again on the next A). Proves the alert path is really
        // exercised against this geometry and that the species ceiling is
        // what silences it. (The fan-out itself is gone either way: the old
        // per-fix evaluation raised 64 alerts for this day.)
        livestock.setSpecies(LivestockSpecies.HORSE);

        replay(fixes());

        long breaches = alertStore.stream()
                .filter(a -> a.getType() == AlertType.FENCE_BREACH).count();
        assertTrue(breaches >= 2, "legacy ceiling lets every jump through; got " + breaches + " breaches");
        assertTrue(alertStore.size() < 64, "exit attribution alone already removes the fan-out");
    }

    @Test
    void fixturesAreConsistent_withTheRecordedIncident() throws Exception {
        // Two distinct fix points ~218 m apart on the same latitude.
        List<JsonNode> fixes = fixes();
        long distinctLng = fixes.stream().map(f -> f.get("lng").asText()).distinct().count();
        assertEquals(2, distinctLng, "the device alternated between exactly two points");
        Instant first = Instant.parse(fixes.get(0).get("at").asText());
        Instant last = Instant.parse(fixes.get(fixes.size() - 1).get("at").asText());
        assertTrue(Duration.between(first, last).toMinutes() <= 13, "all within ~12 minutes");
    }
}
