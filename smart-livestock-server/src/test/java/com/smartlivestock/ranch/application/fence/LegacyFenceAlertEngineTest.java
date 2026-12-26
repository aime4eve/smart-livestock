package com.smartlivestock.ranch.application.fence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.service.AlertSuppressionService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertSuppression;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.AlertSuppressionRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.service.FenceBreachDetector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Dismiss = silence on the legacy engine (plan Task 3, spec §2.2 — legacy
 * mode farms are in scope too, OQ-D). Legacy rows carry no phase: the scene
 * is the message-key base name (approach vs breach) and the rank comes from
 * the type (approach 1, breach 3), so the same repeat / escalation /
 * regression matrix holds with real geometry and a real suppression service.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LegacyFenceAlertEngineTest {

    private static final long FARM = 1L;
    private static final long LIVESTOCK_ID = 10L;
    private static final long FENCE_ID = 16L;
    private static final String FENCE_LAT = "28.2460";
    private static final String LNG = "112.8510";
    /** Open ground: beyond the fence polygon (0.0010) and its buffer (0.0016). */
    private static final String OPEN_LAT = "28.2490";
    /** Inside A's buffer ring, outside its polygon. */
    private static final String BUFFER_LAT = "28.2472";

    @Mock private FenceRepository fenceRepository;
    @Mock private AlertRepository alertRepository;
    @Mock private AlertSuppressionRepository suppressionRepository;
    @Mock private com.smartlivestock.ranch.application.signal.SignalRevisionService signalRevisionService;

    private LegacyFenceAlertEngine engine;
    private Livestock livestock;
    private final List<Alert> store = new ArrayList<>();

    @BeforeEach
    void setUp() {
        AlertSuppressionService suppressionService = new AlertSuppressionService(
                suppressionRepository, fenceRepository,
                Clock.fixed(Instant.parse("2026-12-08T00:30:00Z"), ZoneOffset.UTC));
        engine = new LegacyFenceAlertEngine(fenceRepository, alertRepository,
                event -> { }, signalRevisionService,
                new FenceBreachDetector(), new ObjectMapper(), suppressionService);

        livestock = new Livestock(FARM, "C001", "ANGUS", "FEMALE", null, null);
        livestock.setId(LIVESTOCK_ID);

        lenient().when(fenceRepository.findByFarmId(FARM)).thenReturn(List.of(fence()));
        lenient().when(alertRepository.save(any(Alert.class))).thenAnswer(inv -> {
            Alert alert = inv.getArgument(0);
            if (alert.getId() == null) {
                alert.setId((long) (store.size() + 1));
                store.add(alert);
            }
            return alert;
        });
        lenient().when(alertRepository.findByLivestockIdAndTypeAndStatus(any(), any(), any()))
                .thenAnswer(inv -> store.stream()
                        .filter(a -> a.getLivestockId().equals(inv.getArgument(0))
                                && a.getType() == inv.getArgument(1)
                                && a.getStatus() == inv.getArgument(2))
                        .toList());
    }

    // ── dismiss = silence (plan Task 3) ──────────────────────────────────

    @Test
    void aSilencedBreachRepeatIsNotRebuilt() {
        // The ranch dismissed the breach row: the suppression carries the
        // breach scene at rank 3 / CRITICAL. The animal breaches again —
        // same scene, same rank: repeat → suppressed.
        when(suppressionRepository.findActiveByLivestockAndFence(LIVESTOCK_ID, FENCE_ID))
                .thenReturn(List.of(suppression("alert.fence.breach",
                        FenceState.FAR, Severity.CRITICAL)));

        engine.onFix(context(inside(), openGround()));

        assertThat(store).isEmpty();
    }

    @Test
    void theApproachToBreachEscalationStillCreates() {
        // The ranch dismissed the approach warning; the animal is now fully
        // out in open ground: breach outranks the silenced approach (scene
        // change, rank 3 > 1) → escalation → created.
        when(suppressionRepository.findActiveByLivestockAndFence(LIVESTOCK_ID, FENCE_ID))
                .thenReturn(List.of(suppression("alert.fence.approach",
                        FenceState.APPROACHING, Severity.WARNING)));

        engine.onFix(context(inside(), openGround()));

        assertThat(store).hasSize(1);
        Alert breach = store.get(0);
        assertThat(breach.getType()).isEqualTo(AlertType.FENCE_BREACH);
        assertThat(breach.getSeverity()).isEqualTo(Severity.CRITICAL);
        assertThat(breach.getStatus()).isEqualTo(AlertStatus.ACTIVE);
    }

    @Test
    void aRegressionToApproachIsSilencedAfterABreachDismiss() {
        // The ranch dismissed the breach row; the animal drifts back into
        // the approach band: approach is below the silenced breach (scene
        // change, rank 1 < 3, WARNING ≤ CRITICAL) → regression → suppressed.
        when(suppressionRepository.findActiveByLivestockAndFence(LIVESTOCK_ID, FENCE_ID))
                .thenReturn(List.of(suppression("alert.fence.breach",
                        FenceState.FAR, Severity.CRITICAL)));

        engine.onFix(context(inside(), buffer()));

        assertThat(store).isEmpty();
    }

    @Test
    void withoutSuppressionTheAlertIsCreatedAsBefore() {
        // Control: no active suppression — the legacy behaviour is untouched.
        when(suppressionRepository.findActiveByLivestockAndFence(LIVESTOCK_ID, FENCE_ID))
                .thenReturn(List.of());

        engine.onFix(context(inside(), openGround()));

        assertThat(store).hasSize(1);
        assertThat(store.get(0).getType()).isEqualTo(AlertType.FENCE_BREACH);
        assertThat(store.get(0).getMessageKey()).isEqualTo("alert.fence.breach");
    }

    // ── back inside clears the silence (plan Task 4, spec §2.2) ──────────

    @Test
    void returningInsideTheFenceClearsTheLivestockSuppressionsAcrossAllFences() {
        // autoResolveFenceAlerts releases the animal's rows across ALL fences
        // when a fix lands back inside; the clear must match that scope —
        // per-livestock, not per-fence. No ACTIVE row needed either: a fully
        // dismissed episode must still clear (the fix landed inside).
        engine.onFix(context(openGround(), inside()));

        verify(suppressionRepository).clearByLivestock(
                eq(LIVESTOCK_ID), eq(AlertSuppressionService.REASON_FENCE_BACK_TO_SAFE), any());
    }

    // ── fixtures ─────────────────────────────────────────────────────────

    private Fence fence() {
        BigDecimal cLat = new BigDecimal(FENCE_LAT);
        BigDecimal cLng = new BigDecimal(LNG);
        Fence fence = new Fence(FARM, "A", square(cLat, cLng, "0.0010"), "#FF0000");
        fence.setId(FENCE_ID);
        fence.setBufferDistance(50);
        fence.setBufferPolygon(square(cLat, cLng, "0.0016"));
        fence.enable();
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

    private GpsCoordinate inside() {
        return new GpsCoordinate(new BigDecimal(FENCE_LAT), new BigDecimal(LNG));
    }

    private GpsCoordinate openGround() {
        return new GpsCoordinate(new BigDecimal(OPEN_LAT), new BigDecimal(LNG));
    }

    private GpsCoordinate buffer() {
        return new GpsCoordinate(new BigDecimal(BUFFER_LAT), new BigDecimal(LNG));
    }

    /** Trusted, continuous NORMAL fix (the only kind the legacy engine alerts on). */
    private FenceAlertContext context(GpsCoordinate previous, GpsCoordinate current) {
        Instant start = Instant.parse("2026-12-08T00:00:00Z");
        return new FenceAlertContext(livestock, FARM, 7L, current, previous,
                MovementState.NORMAL, MovementState.NORMAL, true, true,
                start, start.plus(Duration.ofMinutes(30)), "AGENTIC_PLATFORM");
    }

    /** ACTIVE suppression row shaped like the Task 2 dismiss entry writes it. */
    private AlertSuppression suppression(String scene, FenceState rankPhase, Severity severity) {
        AlertSuppression suppression = new AlertSuppression();
        suppression.setFarmId(FARM);
        suppression.setAlertType(AlertType.FENCE_APPROACH);
        suppression.setLivestockId(LIVESTOCK_ID);
        suppression.setFenceId(FENCE_ID);
        suppression.setScene(scene);
        suppression.setScopeKey("FENCE|l" + LIVESTOCK_ID + "|f" + FENCE_ID + "|s" + scene);
        suppression.setSuppressedPhaseRank(rankPhase.ordinal());
        suppression.setSuppressedSeverity(severity);
        return suppression;
    }
}
