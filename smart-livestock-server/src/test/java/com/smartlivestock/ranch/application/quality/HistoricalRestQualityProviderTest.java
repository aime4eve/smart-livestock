package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/** Issue #78 D5-1: historical rest-window GPS error estimation. */
@ExtendWith(MockitoExtension.class)
class HistoricalRestQualityProviderTest {

    private static final Instant BASE = Instant.parse("2026-12-01T00:00:00Z");

    @Mock
    private DeviceSignalPort deviceSignalPort;

    @Mock
    private DeviceCalibrationSessionRepository calibrationSessionRepository;

    @Mock
    private ReportedAccuracyStaticSource reportedAccuracySource;

    private HistoricalRestQualityProvider provider() {
        return provider(new GpsQualityProperties());
    }

    /**
     * #141 Task 5: the provider resolves the static layer through the real
     * resolver chain — the session repository is mocked (no session by
     * default), the point source shares the provider's frames.
     */
    private HistoricalRestQualityProvider provider(GpsQualityProperties properties) {
        StaticErrorResolver resolver = new StaticErrorResolver(
                calibrationSessionRepository,
                new CalibrationPointStaticSource(deviceSignalPort, properties),
                reportedAccuracySource,
                properties,
                new CalibrationProperties());
        return new HistoricalRestQualityProvider(deviceSignalPort, resolver);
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

    // ── #141: D1 median aggregation, D2/D3 window spread, static layer ──

    @Test
    void medianAggregationIgnoresTheWorstContaminatedWindow() {
        // Two tight windows plus one movement-contaminated window (~28 m):
        // the old P95-of-P95s returned 28, the median returns the tight scale.
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        frames.addAll(stationaryFrames(6, 0, 100));
        frames.addAll(stationaryFrames(6, 2 * 3600L, 100));
        double[] wide = {0.0000, 0.0001, 0.0002, 0.0003, 0.0002, 0.0001};
        for (int i = 0; i < wide.length; i++) {
            frames.add(frame(BASE.plusSeconds(4 * 3600L + i * 300L),
                    28.2400 + wide[i], 112.8400, 100));
        }
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(frames);

        QualityEstimate estimate = provider().estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.eMeters().doubleValue()).isLessThan(5.0);
    }

    @Test
    void coarseFixIsRejectedFromTheWindowSpread() {
        // Five tight frames plus one 200 m coarse fix: the outlier must be
        // rejected (D3) instead of defining the whole window spread.
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>(stationaryFrames(5, 0, 100));
        frames.add(frame(BASE.plusSeconds(1500L), 28.2400 + 0.0018, 112.8400, 100));
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(frames);

        QualityEstimate estimate = provider().estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.eMeters().doubleValue()).isLessThan(15.0);
    }

    @Test
    void nullCoordinateFrameIsDroppedInsteadOfTheWholeWindow() {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>(stationaryFrames(5, 0, 100));
        frames.add(new DeviceSignalPort.RestFrame(BASE.plusSeconds(1500L),
                null, BigDecimal.valueOf(112.8400), 100));
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(frames);

        QualityEstimate estimate = provider().estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.sampleCount()).isEqualTo(6);
    }

    @Test
    void staticErrorUsesCalibrationPointWhenEnoughNearFrames() {
        GpsQualityProperties properties = new GpsQualityProperties();
        GpsQualityProperties.StaticCalibrationPoint point =
                new GpsQualityProperties.StaticCalibrationPoint();
        point.setLat(28.2400);
        point.setLng(112.8400);
        properties.getStaticCalibrationPoints().add(point);
        properties.setStaticMinFrames(5);
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(stationaryFrames(6, 0, 100));

        QualityEstimate estimate = provider(properties).estimate(7L);

        assertThat(estimate).isNotNull();
        // Jitter is sub-metre; the [5,50] floor keeps the engine threshold sane.
        assertThat(estimate.eStaticM()).isEqualByComparingTo("5.00");
        assertThat(estimate.staticSource()).isEqualTo("CALIBRATION_POINT");
    }

    @Test
    void staticErrorFallsBackToTheModelConstant() {
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(stationaryFrames(6, 0, 100));

        QualityEstimate estimate = provider().estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.eStaticM()).isEqualByComparingTo("15.00");
        assertThat(estimate.staticSource()).isEqualTo("MODEL_DEFAULT");
    }

    @Test
    void staticErrorIsClampedToTheCeiling() {
        GpsQualityProperties properties = new GpsQualityProperties();
        GpsQualityProperties.StaticCalibrationPoint point =
                new GpsQualityProperties.StaticCalibrationPoint();
        point.setLat(28.2400);
        point.setLng(112.8400);
        properties.getStaticCalibrationPoints().add(point);
        properties.setStaticMinFrames(5);
        // Frames symmetric ±55 m off the truth point (inside the 100 m
        // radius, window spread ~55 m stays under the 100 m ceiling): the
        // point-distance P90 ~55 m must clamp to the 50 m ceiling.
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        double[] offsets = {0.0005, -0.0005, 0.0005, -0.0005, 0.0005, -0.0005};
        for (int i = 0; i < offsets.length; i++) {
            frames.add(frame(BASE.plusSeconds(i * 300L), 28.2400 + offsets[i], 112.8400, 100));
        }
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(frames);

        QualityEstimate estimate = provider(properties).estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.eStaticM()).isEqualByComparingTo("50.00");
        assertThat(estimate.staticSource()).isEqualTo("CALIBRATION_POINT");
    }

    /**
     * #141 Task 5: a COMPLETED calibration session inside the rolling 30
     * days wins over the near-point estimate this provider could compute
     * from the very same frames (explicit beats passive, spec §5.6).
     */
    @Test
    void staticErrorPrefersASessionOverTheNearPointEstimate() {
        GpsQualityProperties properties = new GpsQualityProperties();
        GpsQualityProperties.StaticCalibrationPoint point =
                new GpsQualityProperties.StaticCalibrationPoint();
        point.setLat(28.2400);
        point.setLng(112.8400);
        properties.getStaticCalibrationPoints().add(point);
        properties.setStaticMinFrames(5);
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(stationaryFrames(6, 0, 100));
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setDeviceId(7L);
        session.setStatus("COMPLETED");
        session.setEndedAt(Instant.now().minus(Duration.ofDays(1)));
        session.setEP90M(BigDecimal.valueOf(8.5));
        when(calibrationSessionRepository.findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                7L, "COMPLETED")).thenReturn(Optional.of(session));

        QualityEstimate estimate = provider(properties).estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.eStaticM()).isEqualByComparingTo("8.50");
        assertThat(estimate.staticSource()).isEqualTo("CALIBRATION_SESSION");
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
