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
import static org.mockito.Mockito.never;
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

    /** Plan Task 11: GNSS-link tiering; the Mockito default verdict is
     * false (LEGACY) — every pre-Task-11 test keeps the unfiltered query. */
    @Mock
    private GnssLinkTierService gnssLinkTierService;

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
                new CalibrationPointStaticSource(
                        deviceSignalPort, properties, qualityRepository, gnssLinkTierService),
                reportedAccuracySource,
                properties,
                new CalibrationProperties());
        return new HistoricalRestQualityProvider(
                deviceSignalPort, resolver, qualityRepository,
                calibrationSessionRepository, new CalibrationProperties(),
                properties, gnssLinkTierService);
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
        // Lifecycle plan Task 12: the clamp ceiling (50 m) needs frames
        // BETWEEN the ceiling and the radius — unreachable at the tuned
        // default 50 m radius (a collected frame can never exceed it), so
        // this ceiling probe runs at the 100 m rollback radius. Frames
        // symmetric ±55 m off the truth point, window spread ~55 m stays
        // under the 100 m window ceiling: the point-distance P90 ~55 m must
        // clamp to the 50 m ceiling.
        properties.setCalibrationRadiusM(100.0);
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

    /**
     * T1-A1: a fresh COMPLETED session that started before the trust start
     * anchors the sample window to its own start (the binding-time writer
     * would have done the same had the device been bound then), while the
     * stored trust start itself is not rewritten.
     */
    @Test
    void estimateUsesStartedEarlierCompletedSessionAsLowerBound() {
        Instant now = Instant.now();
        Instant trustStart = now.minusSeconds(3600);
        Instant sessionStart = now.minus(Duration.ofDays(2));
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setDeviceId(7L);
        session.setStatus("COMPLETED");
        session.setStartedAt(sessionStart);
        session.setEndedAt(now.minus(Duration.ofDays(1)));
        session.setEP90M(new BigDecimal("9.73"));
        when(calibrationSessionRepository
                .findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(7L, "COMPLETED"))
                .thenReturn(Optional.of(session));
        when(qualityRepository.findById(7L))
                .thenReturn(Optional.of(qualityRow(7L, trustStart)));
        lenient().when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(stationaryFrames(6, 0, 100));

        provider().estimate(7L);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        verify(deviceSignalPort).findRestFrames(eq(7L), from.capture(), any(), any());
        assertThat(from.getValue()).isEqualTo(sessionStart);
    }

    /** T1-A1: an expired session no longer pulls the lower bound back. */
    @Test
    void estimateIgnoresExpiredCompletedSessionAsLowerBound() {
        Instant now = Instant.now();
        Instant trustStart = now.minusSeconds(3600);
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setDeviceId(7L);
        session.setStatus("COMPLETED");
        session.setStartedAt(now.minus(Duration.ofDays(40)));
        session.setEndedAt(now.minus(Duration.ofDays(31)));
        session.setEP90M(new BigDecimal("9.73"));
        when(calibrationSessionRepository
                .findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(7L, "COMPLETED"))
                .thenReturn(Optional.of(session));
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

    // ── lifecycle Task 9: sliding window set (spec §2.2) ─────────────────

    /**
     * Acceptance-6 fixture: three big-error but QUALIFIED windows ≈20 days
     * old plus two recent tight windows. Rolling lets the stale windows set
     * the median; sliding (N=2) keeps only the recent ones. The frozen
     * rolling literal below was produced by the unchanged legacy path.
     */
    @Test
    void slidingTakesOnlyRecentQualifiedWindows_acceptance6() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        List<DeviceSignalPort.RestFrame> frames = staleWideAndRecentTightFrames(anchor);
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(frames);

        QualityEstimate rolling = provider(new GpsQualityProperties()).estimate(7L);

        GpsQualityProperties slidingProps = new GpsQualityProperties();
        slidingProps.setEWindowSemantics("sliding");
        slidingProps.getStaticWindow().setMaxWindows(2);
        QualityEstimate sliding = provider(slidingProps).estimate(7L);

        // rolling: the stale wide windows out-dominate the 5-window median
        // (nearest-rank 3 of [0.6, 0.6, ~55, ~55, ~55]) — the R1 hazard E.
        assertThat(rolling).isNotNull();
        assertThat(rolling.sampleCount()).isEqualTo(30);
        assertThat(rolling.eMeters()).isEqualTo(new BigDecimal("55.60"));
        assertThat(rolling.estimationWindowFrom()).isNull();

        // sliding: only the two recent tight windows survive — stale windows
        // cannot lift E any more.
        assertThat(sliding).isNotNull();
        assertThat(sliding.sampleCount()).isEqualTo(12);
        assertThat(sliding.restSampleCount()).isEqualTo(12);
        assertThat(sliding.eMeters().doubleValue()).isLessThan(5.0);
        // Window-set component: start of the OLDEST kept window (2 buckets back).
        assertThat(sliding.estimationWindowFrom())
                .isEqualTo(Instant.ofEpochSecond((anchor - 2) * 7200L));
    }

    /** The N cap: five recent tight windows, maxWindows=3 → the 3 newest. */
    @Test
    void slidingCapsTheWindowSetAtMaxWindows() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        for (int k = 5; k >= 1; k--) {
            frames.addAll(stationaryFramesAt(anchor - k, 6, 100));
        }
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(frames);

        GpsQualityProperties props = new GpsQualityProperties();
        props.setEWindowSemantics("sliding");
        props.getStaticWindow().setMaxWindows(3);
        QualityEstimate estimate = provider(props).estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.sampleCount()).isEqualTo(18);
        assertThat(estimate.restSampleCount()).isEqualTo(18);
        // Confidence counts the KEPT-window frames only: 18/18 → below the
        // MEDIUM sample floor → LOW.
        assertThat(estimate.confidence()).isEqualTo("LOW");
        assertThat(estimate.estimationWindowFrom())
                .isEqualTo(Instant.ofEpochSecond((anchor - 3) * 7200L));
    }

    /**
     * maxAge cut is window-level (spec §2.2 "stop collecting"): the bucket
     * straddling now−7d drops WHOLE — the half-open bucket is a trust-start
     * rule only. k=85 buckets back is always past the cutoff, k=83 always
     * inside (independent of the sub-bucket remainder of now).
     */
    @Test
    void slidingDropsWindowsOlderThanMaxAge() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        frames.addAll(stationaryFramesAt(anchor - 83, 6, 100));
        frames.addAll(stationaryFramesAt(anchor - 85, 6, 100));
        frames.addAll(stationaryFramesAt(anchor - 240, 6, 100));
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(frames);

        GpsQualityProperties props = new GpsQualityProperties();
        props.setEWindowSemantics("sliding");
        QualityEstimate estimate = provider(props).estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.sampleCount()).isEqualTo(6);
        assertThat(estimate.estimationWindowFrom())
                .isEqualTo(Instant.ofEpochSecond((anchor - 83) * 7200L));
    }

    /** Degenerate: qualified windows exist but all sit past maxAge → empty. */
    @Test
    void slidingWithOnlyStaleQualifiedWindowsReturnsNullWithoutLoosening() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        frames.addAll(stationaryFramesAt(anchor - 85, 6, 100));
        frames.addAll(stationaryFramesAt(anchor - 240, 6, 100));
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(frames);

        GpsQualityProperties props = new GpsQualityProperties();
        props.setEWindowSemantics("sliding");

        assertThat(provider(props).estimate(7L)).isNull();
    }

    /** A single qualifying window keeps its own median — no bar is loosened. */
    @Test
    void slidingWithASingleQualifiedWindowKeepsItsMedian() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(stationaryFramesAt(anchor - 1, 6, 100));

        GpsQualityProperties props = new GpsQualityProperties();
        props.setEWindowSemantics("sliding");
        QualityEstimate estimate = provider(props).estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.sampleCount()).isEqualTo(6);
        assertThat(estimate.eMeters().doubleValue()).isLessThan(5.0);
    }

    /**
     * R4 at the provider level: frames handed to the static resolver shrink
     * to the window set. Near-point frames exist ONLY in a stale window —
     * rolling lets them light CALIBRATION_POINT, sliding does not.
     */
    @Test
    void slidingShrinksTheFramesHandedToTheStaticResolver() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        GpsQualityProperties pointProps = new GpsQualityProperties();
        GpsQualityProperties.StaticCalibrationPoint point =
                new GpsQualityProperties.StaticCalibrationPoint();
        point.setLat(28.2466);
        point.setLng(112.8512);
        pointProps.getStaticCalibrationPoints().add(point);
        pointProps.setStaticMinFrames(5);
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        // stale near-point window (~20 days old, tight → qualifies)
        frames.addAll(nearPointFramesAt(anchor - 240, 6));
        // recent tight window ≈730 m away from the point (not near)
        frames.addAll(stationaryFramesAt(anchor - 1, 6, 100));
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(frames);

        QualityEstimate rolling = provider(pointProps).estimate(7L);

        GpsQualityProperties slidingProps = new GpsQualityProperties();
        slidingProps.setEWindowSemantics("sliding");
        slidingProps.getStaticCalibrationPoints().add(point);
        slidingProps.setStaticMinFrames(5);
        QualityEstimate sliding = provider(slidingProps).estimate(7L);

        assertThat(rolling).isNotNull();
        assertThat(rolling.staticSource()).isEqualTo("CALIBRATION_POINT");
        assertThat(sliding).isNotNull();
        assertThat(sliding.staticSource()).isEqualTo("MODEL_DEFAULT");
    }

    /**
     * Switch contract: trim/lowercase normalization still selects sliding,
     * and any unknown value falls back to rolling — byte-for-byte the
     * default-mode output on the same fixture.
     */
    @Test
    void windowSemanticsSwitchIsNormalizedAndUnknownFallsBackToRolling() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        List<DeviceSignalPort.RestFrame> frames = staleWideAndRecentTightFrames(anchor);
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(frames);

        GpsQualityProperties normalized = new GpsQualityProperties();
        normalized.setEWindowSemantics("  SLIDING ");
        normalized.getStaticWindow().setMaxWindows(2);
        QualityEstimate sliding = provider(normalized).estimate(7L);
        assertThat(sliding).isNotNull();
        assertThat(sliding.sampleCount()).isEqualTo(12);

        GpsQualityProperties unknown = new GpsQualityProperties();
        unknown.setEWindowSemantics("weird");
        QualityEstimate fallback = provider(unknown).estimate(7L);
        assertThat(fallback).isNotNull();
        assertThat(fallback.eMeters()).isEqualTo(new BigDecimal("55.60"));
        assertThat(fallback.sampleCount()).isEqualTo(30);
        assertThat(fallback.estimationWindowFrom()).isNull();
    }

    /**
     * Half-open bucket, mid-bucket state (OQ6): the trust start falls 10 min
     * into a 2 h bucket — the bucket's pre-start frames are cut (by the
     * query contract) while its 5 remaining frames still qualify at the
     * ≥5-frame bar. The fully pre-start previous bucket is gone entirely.
     * The cut is switch-independent (ISS-04): rolling mode.
     */
    @Test
    void trustStartInsideABucketKeepsOnlyItsPostStartFrames_halfOpenBucket() {
        long anchor = Instant.now().getEpochSecond() / 7200 - 1;
        Instant bucketStart = Instant.ofEpochSecond(anchor * 7200L);
        Instant trustStart = bucketStart.plusSeconds(600);
        List<DeviceSignalPort.RestFrame> allFrames = new ArrayList<>();
        // previous bucket: entirely pre-start → cut as a whole
        allFrames.addAll(stationaryFramesAt(anchor - 1, 6, 100));
        // starting bucket: 3 pre-start frames + 5 post-start frames
        for (int i = 0; i < 3; i++) {
            allFrames.add(frame(bucketStart.plusSeconds(i * 120L), 28.2400, 112.8400, 100));
        }
        for (int i = 0; i < 5; i++) {
            allFrames.add(frame(bucketStart.plusSeconds(600L + i * 300L),
                    28.2400 + (i % 3) * 0.000005, 112.8400, 100));
        }
        when(qualityRepository.findById(7L))
                .thenReturn(Optional.of(qualityRow(7L, trustStart)));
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
        // Exactly the 5 post-start frames of the starting bucket — the
        // half-open bucket still qualifies at the unchanged ≥5 bar.
        assertThat(estimate.sampleCount()).isEqualTo(5);
        assertThat(estimate.restSampleCount()).isEqualTo(5);
    }

    /**
     * Half-open bucket, on-boundary state: the trust start sits exactly on a
     * bucket edge — the bucket starting there is kept whole, the previous
     * bucket is cut whole.
     */
    @Test
    void trustStartOnABucketBoundaryKeepsTheWholeBucketAndCutsThePreviousOne() {
        long anchor = Instant.now().getEpochSecond() / 7200 - 1;
        Instant bucketStart = Instant.ofEpochSecond(anchor * 7200L);
        List<DeviceSignalPort.RestFrame> allFrames = new ArrayList<>();
        allFrames.addAll(stationaryFramesAt(anchor - 1, 6, 100));
        allFrames.addAll(stationaryFramesAt(anchor, 6, 100));
        when(qualityRepository.findById(7L))
                .thenReturn(Optional.of(qualityRow(7L, bucketStart)));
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
        assertThat(estimate.sampleCount()).isEqualTo(6);
        assertThat(estimate.restSampleCount()).isEqualTo(6);
    }

    // ── lifecycle Task 10: changepoint rule (spec §2.3) ───────────────────

    /**
     * Acceptance-7 (fires): recent (the K=3 newest tight windows) median is
     * below ratio × trailing (the 7-window wide-majority median) → the
     * estimate ADOPTS the recent regime. Every statistic shrinks with the
     * adopted set ("只用最近 K 窗计算"): E = recent median, frame counts =
     * the K windows' frames, and the window-set bound moves to the ADOPTED
     * set's oldest window (k=3), not the full set's (k=7).
     */
    @Test
    void changepointAdoptsTheRecentRegimeWhenItImproves_acceptance7() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(regimeShiftFrames(anchor));

        GpsQualityProperties props = new GpsQualityProperties();
        props.setEWindowSemantics("sliding");
        QualityEstimate estimate = provider(props).estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.eMeters().doubleValue()).isLessThan(5.0);
        assertThat(estimate.sampleCount()).isEqualTo(18);
        assertThat(estimate.restSampleCount()).isEqualTo(18);
        assertThat(estimate.estimationWindowFrom())
                .isEqualTo(Instant.ofEpochSecond((anchor - 3) * 7200L));
    }

    /**
     * Acceptance-7 (ratio not met): with ratio=0.001 the recent median is
     * NOT below ratio × trailing — the full 7-window set stands (wide-scale
     * median E, all 42 frames, full-set window bound k=2). Doubles as the
     * proof that ratio is consumed from the Task-1 config knob, not a
     * hardcoded constant (the default ratio fires on the same fixture).
     */
    @Test
    void changepointKeepsTheFullSetWhenTheRatioIsNotMet_acceptance7() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(regimeShiftFrames(anchor));

        GpsQualityProperties props = new GpsQualityProperties();
        props.setEWindowSemantics("sliding");
        props.getStaticWindow().setChangepointRatio(0.001);
        QualityEstimate estimate = provider(props).estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.eMeters().doubleValue()).isGreaterThan(20.0);
        assertThat(estimate.sampleCount()).isEqualTo(42);
        assertThat(estimate.restSampleCount()).isEqualTo(42);
        assertThat(estimate.estimationWindowFrom())
                .isEqualTo(Instant.ofEpochSecond((anchor - 7) * 7200L));
    }

    /**
     * K comes from the Task-1 config too: K=5 adopts the recent FIVE
     * windows (still tight-majority → still fires) — 30 frames, bound at
     * k=5. A hardcoded K=3 would have kept 18 frames at k=3.
     */
    @Test
    void changepointReadsKFromTheConfiguredKnob() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(regimeShiftFrames(anchor));

        GpsQualityProperties props = new GpsQualityProperties();
        props.setEWindowSemantics("sliding");
        props.getStaticWindow().setChangepointK(5);
        QualityEstimate estimate = provider(props).estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.eMeters().doubleValue()).isLessThan(5.0);
        assertThat(estimate.sampleCount()).isEqualTo(30);
        assertThat(estimate.estimationWindowFrom())
                .isEqualTo(Instant.ofEpochSecond((anchor - 5) * 7200L));
    }

    /**
     * S3 guard (review S3): with at most K qualified windows the recent and
     * trailing sets coincide — the ratio comparison is meaningless, no
     * decision, the FULL-set median stands. Also proves a K larger than the
     * set never throws (a naive subList(0, K) would IndexOutOfBounds).
     */
    @Test
    void changepointGuardKeepsTheFullSetWhenWindowsAtMostK_s3() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(twoWideAndOneTightWindows(anchor));

        GpsQualityProperties props = new GpsQualityProperties();
        props.setEWindowSemantics("sliding");
        QualityEstimate defaultK = provider(props).estimate(7L);

        assertThat(defaultK).isNotNull();
        // Full 3-window set: 2 wide + 1 tight → wide-scale nearest-rank
        // median, all 18 frames, bound at the oldest window (k=3).
        assertThat(defaultK.eMeters().doubleValue()).isGreaterThan(20.0);
        assertThat(defaultK.sampleCount()).isEqualTo(18);
        assertThat(defaultK.estimationWindowFrom())
                .isEqualTo(Instant.ofEpochSecond((anchor - 3) * 7200L));

        // K beyond the set size: same behaviour, no exception.
        GpsQualityProperties bigK = new GpsQualityProperties();
        bigK.setEWindowSemantics("sliding");
        bigK.getStaticWindow().setChangepointK(10);
        QualityEstimate estimate = provider(bigK).estimate(7L);
        assertThat(estimate).isNotNull();
        assertThat(estimate.sampleCount()).isEqualTo(18);
        assertThat(estimate.eMeters().doubleValue()).isGreaterThan(20.0);
    }

    /**
     * OQ5 one-sidedness: the WORSENING shift (recent 3 wide windows,
     * trailing tight-majority) never flips — the full 8-window set stands
     * (48 frames), E stays the full-set tight-scale median instead of the
     * recent wide value. No automatic E lowering / raising on the worsening
     * side anywhere: recalibration + alerting own that case.
     */
    @Test
    void changepointNeverFlipsOnTheWorseningSide_oq5() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(worseningShiftFrames(anchor));

        GpsQualityProperties props = new GpsQualityProperties();
        props.setEWindowSemantics("sliding");
        QualityEstimate estimate = provider(props).estimate(7L);

        assertThat(estimate).isNotNull();
        // Full-set median (5 tight vs 3 wide) stays tight-scale — the rule
        // did NOT switch to the recent wide regime.
        assertThat(estimate.eMeters().doubleValue()).isLessThan(5.0);
        assertThat(estimate.sampleCount()).isEqualTo(48);
        assertThat(estimate.estimationWindowFrom())
                .isEqualTo(Instant.ofEpochSecond((anchor - 8) * 7200L));
    }

    /**
     * Sliding-only by construction: the SAME fixture that fires under
     * sliding keeps the pre-Task-10 rolling behaviour — full-set median E,
     * all frames, no window-set bound (rolling never enters the sliding
     * branch, so no changepoint decision can exist there).
     */
    @Test
    void rollingModeNeverAppliesTheChangepoint() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(regimeShiftFrames(anchor));

        QualityEstimate rolling = provider(new GpsQualityProperties()).estimate(7L);

        assertThat(rolling).isNotNull();
        assertThat(rolling.eMeters().doubleValue()).isGreaterThan(20.0);
        assertThat(rolling.sampleCount()).isEqualTo(42);
        assertThat(rolling.estimationWindowFrom()).isNull();

        // Contrast on the identical fixture: sliding fires and shrinks.
        GpsQualityProperties slidingProps = new GpsQualityProperties();
        slidingProps.setEWindowSemantics("sliding");
        QualityEstimate sliding = provider(slidingProps).estimate(7L);
        assertThat(sliding).isNotNull();
        assertThat(sliding.eMeters().doubleValue()).isLessThan(5.0);
        assertThat(sliding.sampleCount()).isEqualTo(18);
    }

    /**
     * 先剪除后变点 (spec §2.3): the trust-start cut runs FIRST. Cutting at
     * (anchor−5) removes the two OLDEST wide windows (k=6,7 — bucket
     * anchor−k: larger k = older), leaving 3 recent tight + 2 wide — the
     * changepoint then re-judges on the ALREADY-cut set and the outcome
     * FLIPS versus acceptance-7: 5 > K so the rule runs, but the trailing
     * median collapsed to tight scale (2 wide are no longer a majority) →
     * the ratio is never satisfied → the full remaining set stands (30
     * frames, tight-scale E, bound k=5). Without the cut the same fixture
     * fires (18 tight frames, bound k=3) — acceptance-7.
     */
    @Test
    void trustStartCutRunsBeforeTheChangepointDecision() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        Instant trustStart = Instant.ofEpochSecond((anchor - 5) * 7200L);
        List<DeviceSignalPort.RestFrame> allFrames = regimeShiftFrames(anchor);
        when(qualityRepository.findById(7L))
                .thenReturn(Optional.of(qualityRow(7L, trustStart)));
        // Emulate the repository contract (reportTime >= :from AND < :to).
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenAnswer(invocation -> {
                    Instant from = invocation.getArgument(1, Instant.class);
                    Instant to = invocation.getArgument(2, Instant.class);
                    return allFrames.stream()
                            .filter(f -> !f.reportTime().isBefore(from)
                                    && f.reportTime().isBefore(to))
                            .toList();
                });

        GpsQualityProperties props = new GpsQualityProperties();
        props.setEWindowSemantics("sliding");
        QualityEstimate estimate = provider(props).estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.eMeters().doubleValue()).isLessThan(5.0);
        assertThat(estimate.sampleCount()).isEqualTo(30);
        assertThat(estimate.restSampleCount()).isEqualTo(30);
        assertThat(estimate.estimationWindowFrom())
                .isEqualTo(Instant.ofEpochSecond((anchor - 5) * 7200L));
    }

    /**
     * Adoption shrinks the frames handed to the static resolver too: the
     * near-point frames live ONLY in the stale wide windows — under the
     * fired changepoint the recent tight windows carry none, so
     * CALIBRATION_POINT goes dark (MODEL_DEFAULT). With the rule disabled
     * (ratio=0.001, full set) the 18 stale near-point frames light it.
     */
    @Test
    void changepointAdoptionShrinksTheFramesHandedToTheResolver() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        GpsQualityProperties.StaticCalibrationPoint point =
                new GpsQualityProperties.StaticCalibrationPoint();
        point.setLat(28.2466);
        point.setLng(112.8512);
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(nearPointRegimeShiftFrames(anchor));

        GpsQualityProperties fired = new GpsQualityProperties();
        fired.setEWindowSemantics("sliding");
        fired.setStaticMinFrames(5);
        fired.getStaticCalibrationPoints().add(point);
        QualityEstimate adopted = provider(fired).estimate(7L);

        GpsQualityProperties suppressed = new GpsQualityProperties();
        suppressed.setEWindowSemantics("sliding");
        suppressed.getStaticWindow().setChangepointRatio(0.001);
        suppressed.setStaticMinFrames(5);
        suppressed.getStaticCalibrationPoints().add(point);
        QualityEstimate fullSet = provider(suppressed).estimate(7L);

        assertThat(adopted).isNotNull();
        assertThat(adopted.staticSource()).isEqualTo("MODEL_DEFAULT");
        assertThat(fullSet).isNotNull();
        assertThat(fullSet.staticSource()).isEqualTo("CALIBRATION_POINT");
    }

    /** Three ≈20-day-old wide (but qualified) windows + two recent tight ones. */
    private static List<DeviceSignalPort.RestFrame> staleWideAndRecentTightFrames(long anchor) {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        double[] wide = {0.0005, -0.0005, 0.0005, -0.0005, 0.0005, -0.0005};
        for (int k = 243; k >= 241; k--) {
            for (int i = 0; i < wide.length; i++) {
                frames.add(frame(Instant.ofEpochSecond((anchor - k) * 7200L + i * 300L),
                        28.2400 + wide[i], 112.8400, 100));
            }
        }
        for (int k = 2; k >= 1; k--) {
            frames.addAll(stationaryFramesAt(anchor - k, 6, 100));
        }
        return frames;
    }

    /**
     * Acceptance-7 regime shift, all buckets inside the 7-day maxAge
     * (bucket anchor−k: LARGER k = OLDER): recent 3 tight windows
     * (k=1,2,3) + stale 4 wide (k=4..7). The wide majority makes the
     * 7-window trailing median wide-scale while the K=3 recent median is
     * tight-scale — the rule fires under defaults.
     */
    private static List<DeviceSignalPort.RestFrame> regimeShiftFrames(long anchor) {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        for (int k = 1; k <= 3; k++) {
            frames.addAll(stationaryFramesAt(anchor - k, 6, 100));
        }
        double[] wide = {0.0005, -0.0005, 0.0005, -0.0005, 0.0005, -0.0005};
        for (int k = 4; k <= 7; k++) {
            for (int i = 0; i < wide.length; i++) {
                frames.add(frame(Instant.ofEpochSecond((anchor - k) * 7200L + i * 300L),
                        28.2400 + wide[i], 112.8400, 100));
            }
        }
        return frames;
    }

    /**
     * The worsening counterpart (OQ5): recent 3 wide windows (k=1,2,3) +
     * stale 5 tight (k=4..8) — the recent median is ABOVE the
     * tight-majority trailing, the rule must never flip on this side.
     */
    private static List<DeviceSignalPort.RestFrame> worseningShiftFrames(long anchor) {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        double[] wide = {0.0005, -0.0005, 0.0005, -0.0005, 0.0005, -0.0005};
        for (int k = 1; k <= 3; k++) {
            for (int i = 0; i < wide.length; i++) {
                frames.add(frame(Instant.ofEpochSecond((anchor - k) * 7200L + i * 300L),
                        28.2400 + wide[i], 112.8400, 100));
            }
        }
        for (int k = 4; k <= 8; k++) {
            frames.addAll(stationaryFramesAt(anchor - k, 6, 100));
        }
        return frames;
    }

    /**
     * Regime shift with the near-point frames on the STALE side: four wide
     * windows whose frames sit ±35 m around the RTK truth point (lifecycle
     * plan Task 12 — kept INSIDE the tuned 50 m radius so this Task 10
     * fixture carries no radius coupling; the wide-ness is relative to the
     * sub-metre tight windows and still qualifies under the 100 m window
     * ceiling, every frame counts as near; k=4..7) + three recent tight far
     * windows (k=1,2,3). Fires under defaults (wide 4/7 majority trailing).
     */
    private static List<DeviceSignalPort.RestFrame> nearPointRegimeShiftFrames(long anchor) {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        double[] wide = {0.000315, -0.000315, 0.000315, -0.000315, 0.000315, -0.000315};
        for (int k = 4; k <= 7; k++) {
            for (int i = 0; i < wide.length; i++) {
                frames.add(frame(Instant.ofEpochSecond((anchor - k) * 7200L + i * 300L),
                        28.2466 + wide[i], 112.8512, 100));
            }
        }
        for (int k = 1; k <= 3; k++) {
            frames.addAll(stationaryFramesAt(anchor - k, 6, 100));
        }
        return frames;
    }

    /** Exactly three qualified windows — two wide newest + one tight oldest. */
    private static List<DeviceSignalPort.RestFrame> twoWideAndOneTightWindows(long anchor) {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        double[] wide = {0.0005, -0.0005, 0.0005, -0.0005, 0.0005, -0.0005};
        for (int k = 2; k >= 1; k--) {
            for (int i = 0; i < wide.length; i++) {
                frames.add(frame(Instant.ofEpochSecond((anchor - k) * 7200L + i * 300L),
                        28.2400 + wide[i], 112.8400, 100));
            }
        }
        frames.addAll(stationaryFramesAt(anchor - 3, 6, 100));
        return frames;
    }

    // ── Task 11 · GNSS-only window filter (lifecycle spec §2.4) ──────────

    /**
     * 验收 8①: a GNSS-tier device (≥1 hdop frame in the observation window)
     * queries through the hdop presence gate — the mixed-quality frame set
     * (511@1264f9 pattern: hdop frames P50 3 m vs hdop-less frames P50
     * 33–73 m) is replaced by the gate's hdop-only frame set, and the
     * unfiltered query is never issued.
     */
    @Test
    void gnssTierDeviceQueriesThroughTheHdopPresenceGate() {
        // The gate's answer: ONLY hdop-bearing frames (tight 3 m-class cluster).
        List<DeviceSignalPort.RestFrame> hdopFrames = stationaryFrames(6, 0, 100);
        when(gnssLinkTierService.filterAppliesOverTelemetry(eq(7L), any(), any()))
                .thenReturn(true);
        when(deviceSignalPort.findRestFramesGnssOnly(eq(7L), any(), any(), any()))
                .thenReturn(hdopFrames);

        QualityEstimate estimate = provider().estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.sampleCount()).isEqualTo(6);
        verify(deviceSignalPort).findRestFramesGnssOnly(eq(7L), any(), any(), any());
        verify(deviceSignalPort, never()).findRestFrames(eq(7L), any(), any(), any());
    }

    /**
     * 验收 8②: a LEGACY device (0 hdop frames in the window — old firmware
     * or a regressed link) keeps the unfiltered query and the estimate chain
     * runs untouched — degradation never interrupts calibration.
     */
    @Test
    void legacyDeviceKeepsTheUnfilteredQueryAndTheChainIntact() {
        // Mockito default verdict: false (LEGACY). Full fixture: hdop-less
        // frames only — exactly what a GNSS-tier query would have stripped.
        List<DeviceSignalPort.RestFrame> legacyFrames = stationaryFrames(6, 0, 100);
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(legacyFrames);

        QualityEstimate estimate = provider().estimate(7L);

        assertThat(estimate).isNotNull();
        assertThat(estimate.sampleCount()).isEqualTo(6);
        verify(deviceSignalPort).findRestFrames(eq(7L), any(), any(), any());
        verify(deviceSignalPort, never()).findRestFramesGnssOnly(eq(7L), any(), any(), any());
    }

    /**
     * ISS-06 observation window: the tier is judged over the SAME window the
     * query runs on — the trust-start hard cut moves both bounds together.
     */
    @Test
    void tierObservationWindowFollowsTheEstimationWindow() {
        Instant trustStart = Instant.parse("2026-12-20T03:00:00Z");
        when(qualityRepository.findById(7L)).thenReturn(Optional.of(
                qualityRowWithEffectiveSince(trustStart)));
        when(gnssLinkTierService.filterAppliesOverTelemetry(eq(7L), any(), any()))
                .thenReturn(false);
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenReturn(stationaryFrames(6, 0, 100));

        provider().estimate(7L);

        ArgumentCaptor<Instant> tierFrom = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> tierTo = ArgumentCaptor.forClass(Instant.class);
        verify(gnssLinkTierService).filterAppliesOverTelemetry(
                eq(7L), tierFrom.capture(), tierTo.capture());
        // Window = [max(now − 30d, trust start), now): the trust start is
        // fresher than the calendar bound here, so it IS the lower bound.
        assertThat(tierFrom.getValue()).isEqualTo(trustStart);
        assertThat(tierTo.getValue()).isCloseTo(Instant.now(), within(10, ChronoUnit.SECONDS));
    }

    /** Quality row carrying only the Task-8 trust start (all else null). */
    private static DeviceGpsQuality qualityRowWithEffectiveSince(Instant effectiveSince) {
        DeviceGpsQuality row = new DeviceGpsQuality();
        row.setDeviceId(7L);
        row.setEffectiveSince(effectiveSince);
        return row;
    }

    /** Six tight frames inside the 2 h bucket with the given index. */
    private static List<DeviceSignalPort.RestFrame> stationaryFramesAt(
            long bucketIndex, int count, int step) {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        Instant windowStart = Instant.ofEpochSecond(bucketIndex * 7200L);
        for (int i = 0; i < count; i++) {
            frames.add(frame(windowStart.plusSeconds(i * 300L),
                    28.2400 + (i % 3) * 0.000005,
                    112.8400 + (i % 2) * 0.000005, step));
        }
        return frames;
    }

    /** Six tight near-point frames inside the 2 h bucket with the given index. */
    private static List<DeviceSignalPort.RestFrame> nearPointFramesAt(long bucketIndex, int count) {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        Instant windowStart = Instant.ofEpochSecond(bucketIndex * 7200L);
        for (int i = 0; i < count; i++) {
            frames.add(frame(windowStart.plusSeconds(i * 300L),
                    28.2466 + (i % 3) * 0.000005,
                    112.8512 + (i % 2) * 0.000005, 100));
        }
        return frames;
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
