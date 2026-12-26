package com.smartlivestock.iot.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceStatus;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.DeviceTelemetryLogRepository;
import com.smartlivestock.iot.domain.repository.GpsIngestionTaskRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.iot.domain.service.GpsDistanceDerivationService;
import com.smartlivestock.ranch.application.service.AlertSuppressionService;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Plan Task 4: replay the REAL 2026-12-16 incident frames of the two
 * trackers (exported read-only from the test DB into
 * {@code fixtures/device-alert-recovery/}) through the exact recovery logic
 * {@code ingest()} runs for the live sources. {@code evaluateDeviceAlertRecovery}
 * is package-visible precisely so this test can feed frames without a
 * database.
 *
 * <p>Both devices reported battery pinned at 100% and an empty
 * anti-disassembly field all day, each with one long zero-frame window
 * (~37 / ~40 minutes) mid-day, after which reporting resumed. The healthy
 * replay must therefore produce ZERO auto-resolves and ZERO suppression
 * clears — resumed real frames must never mis-fire a recovery (assertion 1).
 * The control run prepends one synthetic battery=10 frame: the recovery must
 * fire exactly once on the first real frame (10 → 100 jump), proving the
 * fixture would notice a recovery if there were one (assertion 2). The two
 * sequences run independently (fresh service, fresh streaks per test).
 */
@ExtendWith(MockitoExtension.class)
class DeviceAlertRecoveryReplayTest {

    private static final long DEVICE_ID = 7L;
    private static final long FARM_ID = 5L;
    private static final String FIXTURE_DIR = "/fixtures/device-alert-recovery/";

    @Mock private DeviceRepository deviceRepository;
    @Mock private DeviceTelemetryLogRepository deviceTelemetryLogRepository;
    @Mock private InstallationRepository installationRepository;
    @Mock private RanchQueryPort ranchQueryPort;
    @Mock private GpsIngestionTaskRepository gpsIngestionTaskRepository;
    @Mock private AlertRepository alertRepository;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private GpsDataGovernanceService gpsDataGovernanceService;
    @Mock private DeviceLinkQualityService deviceLinkQualityService;
    @Mock private SignalRevisionService signalRevisionService;
    @Mock private TelemetryDedupApplicationService telemetryDedupService;
    @Mock private AlertSuppressionService suppressionService;

    private TelemetryIngestionService service;
    /** Real counters — same as production wiring, fresh streaks per test. */
    private DeviceClockDefenseService clockDefense;

    /** One fixture row: the recovery-relevant projection of a frame. */
    private record Frame(Instant reportTime, Integer battery, Integer tamper) {
    }

    @BeforeEach
    void setUp() {
        clockDefense = new DeviceClockDefenseService();
        service = new TelemetryIngestionService(
                deviceRepository, deviceTelemetryLogRepository, installationRepository,
                ranchQueryPort, gpsIngestionTaskRepository, alertRepository, eventPublisher,
                new GpsDistanceDerivationService(), gpsDataGovernanceService,
                deviceLinkQualityService, new ObjectMapper(),
                signalRevisionService, telemetryDedupService,
                clockDefense, suppressionService);
    }

    @Test
    void realIncident_1264f9_producesNoRecoveryAndNoClear() throws Exception {
        replayAndAssertHealthySequence("2026-12-16-telemetry-1264f9.csv", 229);
    }

    @Test
    void realIncident_0fb98e_producesNoRecoveryAndNoClear() throws Exception {
        replayAndAssertHealthySequence("2026-12-16-telemetry-0fb98e.csv", 282);
    }

    private void replayAndAssertHealthySequence(String fixture, int expectedFrames)
            throws Exception {
        List<Frame> frames = loadFixture(fixture);
        assertThat(frames).hasSize(expectedFrames);

        feedFrames(replayDevice(), frames, List.of());

        // No auto-resolve ever writes, and no suppression ever clears: the
        // resumed real frames must not mis-fire the recovery paths.
        verify(alertRepository, never()).save(any());
        verify(suppressionService, never()).clearDeviceScopes(any(), any(), any());
        // Battery stays at 100 the whole day: the jump-frame check (previous
        // < 25) never even runs a query.
        verify(alertRepository, never()).findByDeviceIdAndTypeAndStatus(
                any(), eq(AlertType.DEVICE_LOW_BATTERY), any());
        // Anti-disassembly never reported: the streak never counts, never queries.
        verify(alertRepository, never()).findByDeviceIdAndTypeAndStatus(
                any(), eq(AlertType.DEVICE_TAMPER), any());
        // The clock streak crosses 3 exactly once (every stamp is normal) —
        // that single threshold query is expected; frame 4+ must not repeat it.
        verify(alertRepository, times(1)).findByDeviceIdAndTypeAndStatus(
                any(), eq(AlertType.DEVICE_CLOCK_ABNORMAL), any());
    }

    @Test
    void control_prependedLowBatteryFrameMakesBatteryRecoveryFireExactlyOnce()
            throws Exception {
        List<Frame> frames = loadFixture("2026-12-16-telemetry-1264f9.csv");
        assertThat(frames).hasSize(229);

        // Control arm: one synthetic low frame ahead of the real sequence.
        Frame synthetic = new Frame(
                frames.get(0).reportTime().minusSeconds(1), 10, null);
        // Dismissed episode: no ACTIVE row, but a live suppression — the
        // recovery must clear exactly that, once, on the first real frame.
        when(alertRepository.findByDeviceIdAndTypeAndStatus(
                DEVICE_ID, AlertType.DEVICE_LOW_BATTERY, AlertStatus.ACTIVE))
                .thenReturn(List.of());
        when(suppressionService.shouldSuppressDeviceAlert(
                FARM_ID, DEVICE_ID, AlertType.DEVICE_LOW_BATTERY)).thenReturn(true);

        feedFrames(replayDevice(), frames, List.of(synthetic));

        verify(suppressionService, times(1)).clearDeviceScopes(DEVICE_ID,
                AlertType.DEVICE_LOW_BATTERY,
                AlertSuppressionService.REASON_BATTERY_RECOVERED);
        // Nothing was open to resolve — the clear rode along on the
        // suppression alone (the dismissed-alert gap Task 4 exists for).
        verify(alertRepository, never()).save(any());
    }

    // ── replay plumbing ──────────────────────────────────────────────────

    /**
     * Feeds the frames through {@code evaluateDeviceAlertRecovery} the way
     * ingest() does for the two live sources: the previous battery is the
     * device entity's persisted value (overwritten per frame), the clock
     * streak is judged by the real defense service against each stamp.
     */
    private void feedFrames(Device device, List<Frame> frames, List<Frame> prefix) {
        List<Frame> all = new ArrayList<>(prefix);
        all.addAll(frames);
        for (Frame frame : all) {
            Integer previousBattery = device.getBatteryLevel();
            int consecutiveNormalFrames = 0;
            if (!clockDefense.isFutureStamped(frame.reportTime())) {
                consecutiveNormalFrames = clockDefense.recordNormalFrame(DEVICE_ID);
            } else {
                clockDefense.recordRejection(DEVICE_ID);
            }
            Map<String, Object> readings = new HashMap<>();
            if (frame.battery() != null) {
                readings.put("battery", frame.battery());
            }
            if (frame.tamper() != null) {
                readings.put("antiDisassemblyStatus", frame.tamper());
            }
            service.evaluateDeviceAlertRecovery(device, FARM_ID, previousBattery,
                    readings, consecutiveNormalFrames);
            // updateDeviceRuntimeStatus would overwrite the snapshot now.
            if (frame.battery() != null) {
                device.setBatteryLevel(frame.battery());
            }
        }
    }

    private Device replayDevice() {
        Device device = new Device();
        device.setId(DEVICE_ID);
        device.setDeviceType(DeviceType.TRACKER);
        device.setStatus(DeviceStatus.ACTIVE);
        device.setDeviceCode("REPLAY-" + DEVICE_ID);
        return device;
    }

    /** Header-checked CSV reader; blank battery / tamper columns read as null. */
    private List<Frame> loadFixture(String name) throws Exception {
        InputStream stream = getClass().getResourceAsStream(FIXTURE_DIR + name);
        assertThat(stream).as("fixture %s must exist", name).isNotNull();
        List<Frame> frames = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            assertThat(header)
                    .isEqualTo("report_time_epoch_ms,battery_level,anti_disassembly_status,source");
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] cols = line.split(",", -1);
                frames.add(new Frame(
                        Instant.ofEpochMilli(Long.parseLong(cols[0].trim())),
                        cols[1].isBlank() ? null : Integer.valueOf(cols[1].trim()),
                        cols[2].isBlank() ? null : Integer.valueOf(cols[2].trim())));
            }
        }
        return frames;
    }
}
