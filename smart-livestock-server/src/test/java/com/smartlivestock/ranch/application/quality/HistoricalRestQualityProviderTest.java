package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
    private DeviceGpsQualityRepository qualityRepository;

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
                new CalibrationPointStaticSource(deviceSignalPort, properties, qualityRepository),
                reportedAccuracySource,
                properties,
                new CalibrationProperties());
        return new HistoricalRestQualityProvider(deviceSignalPort, resolver, qualityRepository);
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

    // ── lifecycle Task 8: trust-start hard cut (spec §2.1) ────────────────

    /**
     * The estimate query's from parameter must carry the stored trust start:
     * the repository does the actual cutting (reportTime >= :from), so the
     * wiring assert is the captured bound itself.
     */
    @Test
    void estimateQueryLowerBoundMovesToTheTrustStart() {
        Instant trustStart = Instant.now().minusSeconds(3600);
        when(qualityRepository.findById(7L))
                .thenReturn(Optional.of(qualityRow(7L, trustStart)));
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(stationaryFrames(6, 0, 100));

        provider().estimate(7L);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        verify(deviceSignalPort).findRestFrames(eq(7L), from.capture(), any(), any());
        assertThat(from.getValue()).isEqualTo(trustStart);
    }

    /** No row / NULL trust start → byte-for-byte current behaviour. */
    @Test
    void estimateWithoutATrustStartQueriesThePlainCalendarWindow() {
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(stationaryFrames(6, 0, 100));

        provider().estimate(7L);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        verify(deviceSignalPort).findRestFrames(eq(7L), from.capture(), any(), any());
        assertThat(from.getValue()).isCloseTo(
                Instant.now().minus(Duration.ofDays(30)), within(10, ChronoUnit.SECONDS));
    }

    /**
     * Acceptance-5 fixture ("pre-start high-error frames + post-start good
     * frames"): E must only reflect the post-start frames. rolling mode —
     * the cut is independent of the e-window-semantics switch (ISS-04).
     */
    @Test
    void trustStartCutsPreStartFramesFromTheEstimate_acceptance5() {
        Instant now = Instant.now();
        long anchor = now.getEpochSecond() / 7200 - 1;
        Instant tightWindowStart = Instant.ofEpochSecond(anchor * 7200);
        Instant trustStart = tightWindowStart;
        List<DeviceSignalPort.RestFrame> allFrames = new ArrayList<>();
        double[] wide = {0.0005, -0.0005, 0.0005, -0.0005, 0.0005, -0.0005};
        for (int i = 0; i < wide.length; i++) {
            allFrames.add(frame(tightWindowStart.minusSeconds(7200 - i * 300L),
                    28.2400 + wide[i], 112.8400, 100));
        }
        for (int i = 0; i < 6; i++) {
            allFrames.add(frame(tightWindowStart.plusSeconds(i * 300L),
                    28.2400 + (i % 3) * 0.000005, 112.8400, 100));
        }
        when(qualityRepository.findById(7L))
                .thenReturn(Optional.of(qualityRow(7L, trustStart)));
        // Emulate the repository contract (reportTime >= :from AND < :to):
        // whatever the provider asks for is what it gets.
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenAnswer(invocation -> {
                    Instant from = invocation.getArgument(1, Instant.class);
                    Instant to = invocation.getArgument(2, Instant.class);
                    return allFrames.stream()
                            .filter(f -> !f.reportTime().isBefore(from)
                                    && f.reportTime().isBefore(to))
                            .toList();
                });

        QualityEstimate estimate = provider().estimate(7L);

        assertThat(estimate).isNotNull();
        // Only the post-start tight window survives the cut — the pre-start
        // ≈55 m spread must not lift the median-across-windows E.
        assertThat(estimate.eMeters().doubleValue()).isLessThan(5.0);
        assertThat(estimate.sampleCount()).isEqualTo(6);
        assertThat(estimate.restSampleCount()).isEqualTo(6);
    }

    /**
     * Control group for the fixture above: WITHOUT a trust start the same
     * pre-start frames stay in and TWO wide windows out-dominate the tight
     * one (nearest-rank median of 3), dragging E up — proving the fixture
     * really isolates the cut.
     */
    @Test
    void withoutTheCutTheSameFixtureKeepsThePreStartWideWindow() {
        Instant now = Instant.now();
        long anchor = now.getEpochSecond() / 7200 - 1;
        Instant tightWindowStart = Instant.ofEpochSecond(anchor * 7200);
        List<DeviceSignalPort.RestFrame> allFrames = new ArrayList<>();
        double[] wide = {0.0005, -0.0005, 0.0005, -0.0005, 0.0005, -0.0005};
        for (int window = 1; window <= 2; window++) {
            for (int i = 0; i < wide.length; i++) {
                allFrames.add(frame(tightWindowStart.minusSeconds(
                                (3 - window) * 7200L - i * 300L),
                        28.2400 + wide[i], 112.8400, 100));
            }
        }
        for (int i = 0; i < 6; i++) {
            allFrames.add(frame(tightWindowStart.plusSeconds(i * 300L),
                    28.2400 + (i % 3) * 0.000005, 112.8400, 100));
        }
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(allFrames);

        QualityEstimate estimate = provider().estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.sampleCount()).isEqualTo(18);
        assertThat(estimate.eMeters().doubleValue()).isGreaterThan(20.0);
    }

    /**
     * P2-2 exemption: candidates() (stationary confirmation, NOT an E
     * source) keeps querying the plain calendar window — never the trust
     * start. (No repository stub on purpose: candidates() must not even READ
     * the trust start.)
     */
    @Test
    void candidatesQueryStaysOnTheCalendarWindowDespiteATrustStart_p2_2() {
        Instant queryTime = Instant.now();
        provider().candidates(7L, queryTime);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        verify(deviceSignalPort).findRestFrames(eq(7L), from.capture(), any(), any());
        verifyNoInteractions(qualityRepository);
        assertThat(from.getValue()).isEqualTo(queryTime.minus(Duration.ofDays(30)));
    }

    /**
     * P2-2/acceptance-9 (T8 scope): candidates() keeps the legacy P95
     * semantics field-for-field. The expectations are the pre-Task-8 values
     * (candidates() code is byte-identical; the frozen spread literal below
     * was produced by the unchanged legacy path). Two qualifying windows;
     * the step-advancing third drops; and the trust-start carrier (the
     * quality repository) is never consulted.
     */
    @Test
    void candidatesOutputKeepsTheLegacyFieldsExactly_p2_2() {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        frames.addAll(stationaryFrames(6, 0, 100));
        frames.addAll(stationaryFrames(6, 2 * 3600L, 100));
        // A window whose step counter advances frame by frame — disqualified.
        for (int i = 0; i < 6; i++) {
            frames.add(frame(BASE.plusSeconds(4 * 3600L + i * 300L),
                    28.2400 + (i % 3) * 0.000005, 112.8400, i));
        }
        when(deviceSignalPort.findRestFrames(any(), any(), any(), any()))
                .thenReturn(frames);

        List<HistoricalRestQualityProvider.StationaryWindow> windows =
                provider().candidates(7L, BASE.plusSeconds(6 * 3600));

        assertThat(windows).hasSize(2);
        assertThat(windows.get(0).windowStart()).isEqualTo(BASE);
        assertThat(windows.get(0).windowEnd()).isEqualTo(BASE.plusSeconds(7200));
        assertThat(windows.get(0).frameCount()).isEqualTo(6);
        assertThat(windows.get(0).spreadP95M()).isEqualTo(0.6075224384245832);
        assertThat(windows.get(1).windowStart()).isEqualTo(BASE.plusSeconds(2 * 3600));
        assertThat(windows.get(1).windowEnd()).isEqualTo(BASE.plusSeconds(2 * 3600 + 7200));
        assertThat(windows.get(1).frameCount()).isEqualTo(6);
        assertThat(windows.get(1).spreadP95M()).isEqualTo(0.6075224384245832);
        verifyNoInteractions(qualityRepository);
    }

    /** A quality row carrying only the trust start under test. */
    private static DeviceGpsQuality qualityRow(Long deviceId, Instant effectiveSince) {
        DeviceGpsQuality row = new DeviceGpsQuality();
        row.setDeviceId(deviceId);
        row.setEffectiveSince(effectiveSince);
        return row;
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
