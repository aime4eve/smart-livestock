package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;

/** Issue #78 D5-1: historical rest-window GPS error estimation. */
@ExtendWith(MockitoExtension.class)
class HistoricalRestQualityProviderTest {

    private static final Instant BASE = Instant.parse("2026-12-01T00:00:00Z");

    @Mock
    private DeviceSignalPort deviceSignalPort;

    private HistoricalRestQualityProvider provider() {
        return new HistoricalRestQualityProvider(deviceSignalPort);
    }

    @Test
    void estimatesScatterFromStationaryWindows() {
        List<DeviceSignalPort.RestFrame> frames = stationaryFrames(6, 0, 100);
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(frames);

        QualityEstimate estimate = provider().estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.source()).isEqualTo("HISTORICAL_REST");
        assertThat(estimate.confidence()).isEqualTo("LOW");
        assertThat(estimate.eMeters()).isLessThan(BigDecimal.TEN);
        assertThat(estimate.eMeters()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
        assertThat(estimate.sampleCount()).isEqualTo(6);
    }

    @Test
    void highConfidenceNeedsEnoughRestSamples() {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        for (int window = 0; window < 20; window++) {
            frames.addAll(stationaryFrames(6, window * 2 * 3600L, 100));
        }
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(frames);

        QualityEstimate estimate = provider().estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.sampleCount()).isEqualTo(120);
        assertThat(estimate.confidence()).isEqualTo("HIGH");
    }

    @Test
    void aWindowWhoseStepCounterAdvancesIsIgnored() {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            frames.add(frame(BASE.plusSeconds(i * 300L), 28.2400 + i * 0.00001,
                    112.8400, 100 + i));
        }
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(frames);

        assertThat(provider().estimate(7L)).isNull();
    }

    @Test
    void tooFewWindowsReturnsNullForTheAutoFallback() {
        List<DeviceSignalPort.RestFrame> frames = stationaryFrames(4, 0, 100);
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(frames);

        assertThat(provider().estimate(7L)).isNull();
    }

    @Test
    void noRestFramesReturnsNull() {
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(List.of());

        assertThat(provider().estimate(7L)).isNull();
    }

    /** Six frames in one 2 h window, a few metres of jitter around the centre. */
    private static List<DeviceSignalPort.RestFrame> stationaryFrames(
            int count, long offsetSeconds, int step) {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            frames.add(frame(BASE.plusSeconds(offsetSeconds + i * 300L),
                    28.2400 + (i % 3) * 0.000005,
                    112.8400 + (i % 2) * 0.000005, step));
        }
        return frames;
    }

    private static DeviceSignalPort.RestFrame frame(
            Instant at, double lat, double lng, int step) {
        return new DeviceSignalPort.RestFrame(at,
                BigDecimal.valueOf(lat), BigDecimal.valueOf(lng), step);
    }
}
