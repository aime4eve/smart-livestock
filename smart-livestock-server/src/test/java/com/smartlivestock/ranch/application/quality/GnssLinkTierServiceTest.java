package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Lifecycle plan 2026-12-19 Task 11, spec §2.4 (review ISS-06): the
 * device-level GNSS/LEGACY tier verdict behind the GNSS-only window filter —
 * switch-off short-circuit, presence threshold, LEGACY degradation and the
 * window pass-through on both table flavors.
 */
@ExtendWith(MockitoExtension.class)
class GnssLinkTierServiceTest {

    private static final Long DEVICE_ID = 7L;
    private static final Instant FROM = Instant.parse("2026-12-19T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-12-20T00:00:00Z");

    @Mock
    private DeviceSignalPort deviceSignalPort;
    @Mock
    private GpsLogRepository gpsLogRepository;

    private GnssLinkTierService service(GpsQualityProperties properties) {
        return new GnssLinkTierService(deviceSignalPort, gpsLogRepository, properties);
    }

    private static GpsQualityProperties properties(boolean switchOn, int minFrames) {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setGnssOnlyFilter(switchOn);
        properties.setGnssTierMinFrames(minFrames);
        return properties;
    }

    // ── switch-off short-circuit (off = byte-for-byte current behaviour) ──

    @Test
    void switchOffNeverTouchesTheEvidenceCounters() {
        boolean verdict = service(properties(false, 1))
                .filterAppliesOverTelemetry(DEVICE_ID, FROM, TO);

        assertThat(verdict).isFalse();
        verifyNoInteractions(deviceSignalPort, gpsLogRepository);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void switchOffShortCircuitsBothFlavors(boolean gpsLogsWindow) {
        GnssLinkTierService service = service(properties(false, 1));

        assertThat(gpsLogsWindow
                ? service.filterAppliesOverGpsLogs(DEVICE_ID, FROM, TO)
                : service.filterAppliesOverTelemetry(DEVICE_ID, FROM, TO)).isFalse();
        verifyNoInteractions(deviceSignalPort, gpsLogRepository);
    }

    // ── GNSS tier: presence threshold (default 1, one frame is proof) ────

    @Test
    void oneHdopTelemetryFrameTiersTheDeviceGnss() {
        when(deviceSignalPort.countHdopFrames(DEVICE_ID, FROM, TO)).thenReturn(1L);

        assertThat(service(properties(true, 1))
                .filterAppliesOverTelemetry(DEVICE_ID, FROM, TO)).isTrue();
    }

    @Test
    void oneHdopGpsLogFrameTiersTheDeviceGnss() {
        when(gpsLogRepository.countHdopFrames(DEVICE_ID, FROM, TO)).thenReturn(3L);

        assertThat(service(properties(true, 1))
                .filterAppliesOverGpsLogs(DEVICE_ID, FROM, TO)).isTrue();
    }

    @Test
    void thresholdIsHonouredWhenAboveOne() {
        when(deviceSignalPort.countHdopFrames(DEVICE_ID, FROM, TO)).thenReturn(1L);

        assertThat(service(properties(true, 2))
                .filterAppliesOverTelemetry(DEVICE_ID, FROM, TO)).isFalse();
    }

    // ── LEGACY degradation: zero hdop frames → filter never applies ──────

    @Test
    void zeroHdopFramesDegradesToLegacyOnBothFlavors() {
        when(deviceSignalPort.countHdopFrames(DEVICE_ID, FROM, TO)).thenReturn(0L);
        when(gpsLogRepository.countHdopFrames(DEVICE_ID, FROM, TO)).thenReturn(0L);

        assertThat(service(properties(true, 1))
                .filterAppliesOverTelemetry(DEVICE_ID, FROM, TO)).isFalse();
        assertThat(service(properties(true, 1))
                .filterAppliesOverGpsLogs(DEVICE_ID, FROM, TO)).isFalse();
    }

    @Test
    void firmwareRegressionDropsTheFilterOnTheNextRollover() {
        // GNSS-tier device before the regression: evidence found, filter on.
        GpsQualityProperties properties = properties(true, 1);
        when(deviceSignalPort.countHdopFrames(DEVICE_ID, FROM, TO)).thenReturn(9L);
        assertThat(service(properties)
                .filterAppliesOverTelemetry(DEVICE_ID, FROM, TO)).isTrue();

        // Firmware degrades and stops hdop: the recompute's fresh window
        // counts zero → LEGACY → filter off, estimation path uninterrupted.
        Instant nextFrom = Instant.parse("2026-12-20T00:00:00Z");
        Instant nextTo = Instant.parse("2026-12-21T00:00:00Z");
        when(deviceSignalPort.countHdopFrames(DEVICE_ID, nextFrom, nextTo)).thenReturn(0L);
        assertThat(service(properties)
                .filterAppliesOverTelemetry(DEVICE_ID, nextFrom, nextTo)).isFalse();
    }

    // ── guardrails ────────────────────────────────────────────────────────

    @Test
    void misconfiguredZeroThresholdDisablesTheFilterWithoutAnyQuery() {
        boolean verdict = service(properties(true, 0))
                .filterAppliesOverTelemetry(DEVICE_ID, FROM, TO);

        assertThat(verdict).isFalse();
        verifyNoInteractions(deviceSignalPort, gpsLogRepository);
    }

    @Test
    void degenerateArgumentsNeverQuery() {
        GnssLinkTierService service = service(properties(true, 1));

        assertThat(service.filterAppliesOverTelemetry(null, FROM, TO)).isFalse();
        assertThat(service.filterAppliesOverTelemetry(DEVICE_ID, null, TO)).isFalse();
        assertThat(service.filterAppliesOverGpsLogs(DEVICE_ID, FROM, null)).isFalse();
        verifyNoInteractions(deviceSignalPort, gpsLogRepository);
    }

    // ── window pass-through: the tier counts the caller's own window ─────

    @Test
    void telemetryFlavorCountsTheExactHalfOpenWindow() {
        when(deviceSignalPort.countHdopFrames(any(), any(), any())).thenReturn(1L);

        service(properties(true, 1)).filterAppliesOverTelemetry(DEVICE_ID, FROM, TO);

        // [from, to) — the exact shape of findRestFrames' window.
        verify(deviceSignalPort).countHdopFrames(eq(DEVICE_ID), eq(FROM), eq(TO));
        verifyNoInteractions(gpsLogRepository);
    }

    @Test
    void gpsLogsFlavorCountsTheExactBetweenWindow() {
        when(gpsLogRepository.countHdopFrames(any(), any(), any())).thenReturn(1L);

        service(properties(true, 1)).filterAppliesOverGpsLogs(DEVICE_ID, FROM, TO);

        // [from, to] — the exact shape of the BETWEEN-window gps_logs reads.
        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> to = ArgumentCaptor.forClass(Instant.class);
        verify(gpsLogRepository).countHdopFrames(eq(DEVICE_ID), from.capture(), to.capture());
        assertThat(from.getValue()).isEqualTo(FROM);
        assertThat(to.getValue()).isEqualTo(TO);
        verifyNoInteractions(deviceSignalPort);
    }
}
