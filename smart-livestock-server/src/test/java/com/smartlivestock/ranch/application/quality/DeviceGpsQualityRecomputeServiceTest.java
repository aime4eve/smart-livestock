package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.Mockito.when;

/** Issue #78 P3-T2: persist the per-device quality roll idempotently. */
@ExtendWith(MockitoExtension.class)
class DeviceGpsQualityRecomputeServiceTest {

    @Mock private DeviceSignalPort deviceSignalPort;
    @Mock private HistoricalRestQualityProvider historicalProvider;
    @Mock private DefaultQualityProvider defaultProvider;
    @Mock private DeviceGpsQualityRepository qualityRepository;
    @Mock private StaticErrorResolver staticResolver;
    @Mock private DeviceCalibrationSessionRepository calibrationSessionRepository;
    @Mock private ReportedAccuracyStaticSource reportedAccuracySource;
    /** Plan Task 11: GNSS tiering; Mockito default false = LEGACY = the
     *  unfiltered queries every pre-Task-11 assertion was frozen on. */
    @Mock private GnssLinkTierService gnssLinkTierService;

    private DeviceGpsQualityRecomputeService service() {
        return service(new GpsQualityProperties());
    }

    private DeviceGpsQualityRecomputeService service(GpsQualityProperties properties) {
        return new DeviceGpsQualityRecomputeService(deviceSignalPort, historicalProvider,
                defaultProvider, qualityRepository, staticResolver, properties);
    }

    /** Real provider + resolver chain for end-to-end dual-component checks. */
    private DeviceGpsQualityRecomputeService realChainService(GpsQualityProperties properties) {
        StaticErrorResolver resolver = new StaticErrorResolver(
                calibrationSessionRepository,
                new CalibrationPointStaticSource(
                        deviceSignalPort, properties, qualityRepository, gnssLinkTierService),
                reportedAccuracySource,
                properties,
                new CalibrationProperties());
        HistoricalRestQualityProvider provider = new HistoricalRestQualityProvider(
                deviceSignalPort, resolver, qualityRepository,
                calibrationSessionRepository, new CalibrationProperties(),
                properties, gnssLinkTierService);
        return new DeviceGpsQualityRecomputeService(deviceSignalPort, provider,
                defaultProvider, qualityRepository, resolver, properties);
    }

    /** A persisted-row stub answering the recompute save. */
    private void saveReturnsTheArgument() {
        lenient().when(qualityRepository.save(any(DeviceGpsQuality.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void persistsHistoricalEstimateForDevicesWithRestWindows() {
        when(historicalProvider.estimate(7L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(12.5), "MEDIUM", "HISTORICAL_REST", 80, Instant.now(),
                BigDecimal.valueOf(8.0), 40, BigDecimal.valueOf(9.9), "CALIBRATION_POINT"));
        lenient().when(qualityRepository.save(any(DeviceGpsQuality.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DeviceGpsQuality quality = service().recompute(7L);

        assertThat(quality.getDeviceId()).isEqualTo(7L);
        assertThat(quality.getEP95M()).isEqualByComparingTo("12.5");
        assertThat(quality.getEP50M()).isEqualByComparingTo("8.0");
        assertThat(quality.getSource()).isEqualTo("HISTORICAL_REST");
        assertThat(quality.getConfidence()).isEqualTo("MEDIUM");
        assertThat(quality.getSampleCount()).isEqualTo(80);
        assertThat(quality.getRestSampleCount()).isEqualTo(40);
        assertThat(quality.getEStaticM()).isEqualByComparingTo("9.9");
        // #141 B1/R3: provenance moved to the e_static_source column; the
        // details JSONB must no longer carry a staticSource key.
        assertThat(quality.getEStaticSource()).isEqualTo("CALIBRATION_POINT");
        assertThat(quality.getDetails())
                .isEqualTo("{\"lookbackDays\":30,\"windowHours\":2}")
                .doesNotContain("staticSource");
        assertThat(quality.getWindowStart()).isBefore(quality.getWindowEnd());
    }

    @Test
    void defaultFallbackStillSurfacesACalibrationSessionOverlay() {
        // Live-verification fix (2026-12-19): TB-channel device with no rest
        // windows falls back to DEFAULT, but its COMPLETED session must
        // still be persisted as e_static with CALIBRATION_SESSION source.
        when(historicalProvider.estimate(7L)).thenReturn(null);
        when(defaultProvider.estimate(7L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(30), "UNCALIBRATED", "DEFAULT", 0, Instant.now()));
        when(staticResolver.resolve(7L)).thenReturn(new StaticErrorResolver.StaticEstimation(
                BigDecimal.valueOf(7.59), "CALIBRATION_SESSION"));
        lenient().when(qualityRepository.save(any(DeviceGpsQuality.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DeviceGpsQuality quality = service().recompute(7L);

        assertThat(quality.getEStaticM()).isEqualByComparingTo("7.59");
        assertThat(quality.getEStaticSource()).isEqualTo("CALIBRATION_SESSION");
    }

    @Test
    void fallsBackToTheDefaultSourceWhenNoRestWindowExists() {
        when(historicalProvider.estimate(8L)).thenReturn(null);
        when(defaultProvider.estimate(8L)).thenReturn(new QualityEstimate(
                DefaultQualityProvider.DEFAULT_E_METERS,
                DefaultQualityProvider.DEFAULT_CONFIDENCE,
                DefaultQualityProvider.DEFAULT_SOURCE, 0, Instant.now()));
        lenient().when(qualityRepository.save(any(DeviceGpsQuality.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DeviceGpsQuality quality = service().recompute(8L);

        assertThat(quality.getSource()).isEqualTo("DEFAULT");
        assertThat(quality.getConfidence()).isEqualTo("UNCALIBRATED");
        assertThat(quality.getEP95M()).isEqualByComparingTo("30");
        assertThat(quality.getRestSampleCount()).isZero();
        // Null static estimate falls back to the MODEL_DEFAULT provenance.
        assertThat(quality.getEStaticSource()).isEqualTo("MODEL_DEFAULT");
        assertThat(quality.getDetails()).doesNotContain("staticSource");
    }

    @Test
    void recomputesEveryInstalledDeviceOnce() {
        when(deviceSignalPort.findInstalledDeviceSignals()).thenReturn(List.of(
                new DeviceSignalPort.DeviceSignal(7L, 1L, 1L, "DEV-7", "online", Instant.now()),
                new DeviceSignalPort.DeviceSignal(8L, 1L, 2L, "DEV-8", "online", Instant.now()),
                new DeviceSignalPort.DeviceSignal(7L, 1L, 1L, "DEV-7", "online", Instant.now())));
        when(historicalProvider.estimate(any())).thenReturn(null);
        when(defaultProvider.estimate(any())).thenReturn(new QualityEstimate(
                DefaultQualityProvider.DEFAULT_E_METERS,
                DefaultQualityProvider.DEFAULT_CONFIDENCE,
                DefaultQualityProvider.DEFAULT_SOURCE, 0, Instant.now()));
        lenient().when(qualityRepository.save(any(DeviceGpsQuality.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service().recomputeAll()).isEqualTo(2);
    }

    // ── lifecycle Task 8: window_start = real estimation-window bound ────

    /**
     * Spec acceptance 6, Task-8 scope (effective_since component; the
     * window-set component re-verifies in Task 9): a stored trust start
     * inside the 30-day calendar window moves window_start up to itself.
     */
    @Test
    void windowStartFallsToTheTrustStartLowerBound() {
        Instant trustStart = Instant.now().minusSeconds(3600);
        when(qualityRepository.findById(7L))
                .thenReturn(Optional.of(qualityRow(7L, trustStart)));
        when(historicalProvider.estimate(7L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(12.5), "MEDIUM", "HISTORICAL_REST", 80, Instant.now(),
                BigDecimal.valueOf(8.0), 40, BigDecimal.valueOf(9.9), "CALIBRATION_POINT"));
        when(qualityRepository.save(any(DeviceGpsQuality.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DeviceGpsQuality quality = service().recompute(7L);

        assertThat(quality.getWindowStart()).isEqualTo(trustStart);
        assertThat(quality.getWindowEnd()).isCloseTo(
                Instant.now(), within(10, ChronoUnit.SECONDS));
    }

    /** No trust start → window_start stays on the 30-day calendar window. */
    @Test
    void windowStartKeepsTheCalendarWindowWithoutATrustStart() {
        when(historicalProvider.estimate(7L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(12.5), "MEDIUM", "HISTORICAL_REST", 80, Instant.now(),
                BigDecimal.valueOf(8.0), 40, BigDecimal.valueOf(9.9), "CALIBRATION_POINT"));
        lenient().when(qualityRepository.save(any(DeviceGpsQuality.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DeviceGpsQuality quality = service().recompute(7L);

        assertThat(quality.getWindowStart()).isCloseTo(
                Instant.now().minus(Duration.ofDays(30)), within(10, ChronoUnit.SECONDS));
    }

    /** A trust start older than the calendar window cannot move it back — max() wins. */
    @Test
    void windowStartCannotExtendPastTheCalendarWindow() {
        when(qualityRepository.findById(7L)).thenReturn(Optional.of(qualityRow(
                7L, Instant.now().minus(Duration.ofDays(40)))));
        when(historicalProvider.estimate(7L)).thenReturn(new QualityEstimate(
                BigDecimal.valueOf(12.5), "MEDIUM", "HISTORICAL_REST", 80, Instant.now(),
                BigDecimal.valueOf(8.0), 40, BigDecimal.valueOf(9.9), "CALIBRATION_POINT"));
        lenient().when(qualityRepository.save(any(DeviceGpsQuality.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DeviceGpsQuality quality = service().recompute(7L);

        assertThat(quality.getWindowStart()).isCloseTo(
                Instant.now().minus(Duration.ofDays(30)), within(10, ChronoUnit.SECONDS));
    }

    // ── lifecycle Task 9: window_start dual component (spec acceptance 6,
    //    review ISS-02 — sliding mode) ─────────────────────────────────────

    private static final Instant WINDOW_SET_START =
            Instant.parse("2026-12-19T00:00:00Z");

    private QualityEstimate slidingEstimate(Instant estimationWindowFrom) {
        // Post-Task-9 canonical shape: the estimate carries the oldest kept
        // window's start when the provider ran in sliding mode.
        return new QualityEstimate(
                BigDecimal.valueOf(12.5), "MEDIUM", "HISTORICAL_REST", 80, Instant.now(),
                BigDecimal.valueOf(8.0), 40, BigDecimal.valueOf(9.9), "CALIBRATION_POINT",
                estimationWindowFrom);
    }

    private DeviceGpsQuality recomputeWith(GpsQualityProperties properties,
                                           Instant effectiveSince,
                                           QualityEstimate estimate) {
        if (effectiveSince == null) {
            when(qualityRepository.findById(7L)).thenReturn(Optional.empty());
        } else {
            when(qualityRepository.findById(7L))
                    .thenReturn(Optional.of(qualityRow(7L, effectiveSince)));
        }
        when(historicalProvider.estimate(7L)).thenReturn(estimate);
        saveReturnsTheArgument();
        return service(properties).recompute(7L);
    }

    /** Window-set component wins when the trust start sits older. */
    @Test
    void slidingWindowStartFallsToTheWindowSetComponent() {
        Instant trustStart = WINDOW_SET_START.minusSeconds(3600);
        DeviceGpsQuality quality = recomputeWith(
                slidingProperties(), trustStart, slidingEstimate(WINDOW_SET_START));

        assertThat(quality.getWindowStart()).isEqualTo(WINDOW_SET_START);
    }

    /** Trust-start component wins when it sits newer than the window set. */
    @Test
    void slidingTrustStartWinsOverTheWindowSetComponent() {
        Instant trustStart = WINDOW_SET_START.plusSeconds(3600);
        DeviceGpsQuality quality = recomputeWith(
                slidingProperties(), trustStart, slidingEstimate(WINDOW_SET_START));

        assertThat(quality.getWindowStart()).isEqualTo(trustStart);
    }

    /** Degenerate dual component: no trust start → only the window set speaks. */
    @Test
    void slidingWithoutATrustStartOnlyTheWindowSetComponentSpeaks() {
        DeviceGpsQuality quality = recomputeWith(
                slidingProperties(), null, slidingEstimate(WINDOW_SET_START));

        assertThat(quality.getWindowStart()).isEqualTo(WINDOW_SET_START);
    }

    /** No window-set component on the estimate (fallback/mock) → maxAge floor. */
    @Test
    void slidingFallbackFloorsWindowStartAtNowMinusMaxAge() {
        DeviceGpsQuality quality = recomputeWith(
                slidingProperties(), null, slidingEstimate(null));

        assertThat(quality.getWindowStart()).isCloseTo(
                Instant.now().minus(Duration.ofDays(7)), within(10, ChronoUnit.SECONDS));
    }

    /** rolling re-run (Task-8 semantics): the calendar floor, never maxAge. */
    @Test
    void rollingWindowStartKeepsTheCalendarFloorDespiteAWindowSetBound() {
        DeviceGpsQuality quality = recomputeWith(
                new GpsQualityProperties(), null, slidingEstimate(WINDOW_SET_START));

        assertThat(quality.getWindowStart()).isCloseTo(
                Instant.now().minus(Duration.ofDays(30)), within(10, ChronoUnit.SECONDS));
    }

    /**
     * End to end through the REAL provider + resolver chain: sliding mode,
     * trust start 10 min inside the OLDEST kept bucket (which still
     * qualifies on its 5 post-start frames). Both components are present
     * and distinct — the trust start is newer, wins the max, and
     * window_start carries it.
     */
    @Test
    void slidingWindowStartIsTheRealDualComponentEndToEnd() {
        GpsQualityProperties props = new GpsQualityProperties();
        props.setEWindowSemantics("sliding");
        long anchor = Instant.now().getEpochSecond() / 7200;
        Instant oldestKeptStart = Instant.ofEpochSecond((anchor - 2) * 7200L);
        Instant trustStart = oldestKeptStart.plusSeconds(600);
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        // oldest kept bucket: 3 pre-start frames (cut) + 5 post-start ones
        // (the half-open bucket still qualifies at the ≥5 bar)
        for (int i = 0; i < 3; i++) {
            frames.add(new DeviceSignalPort.RestFrame(
                    oldestKeptStart.plusSeconds(i * 120L),
                    BigDecimal.valueOf(28.2400), BigDecimal.valueOf(112.8400), 100));
        }
        for (int i = 0; i < 5; i++) {
            frames.add(new DeviceSignalPort.RestFrame(
                    oldestKeptStart.plusSeconds(600L + i * 300L),
                    BigDecimal.valueOf(28.2400 + (i % 3) * 0.000005),
                    BigDecimal.valueOf(112.8400), 100));
        }
        for (int k = 1; k >= 0; k--) {
            Instant windowStart = Instant.ofEpochSecond((anchor - k) * 7200L);
            for (int i = 0; i < 6; i++) {
                frames.add(new DeviceSignalPort.RestFrame(
                        windowStart.plusSeconds(i * 300L),
                        BigDecimal.valueOf(28.2400 + (i % 3) * 0.000005),
                        BigDecimal.valueOf(112.8400), 100));
            }
        }
        when(qualityRepository.findById(7L))
                .thenReturn(Optional.of(qualityRow(7L, trustStart)));
        when(deviceSignalPort.findRestFrames(eq(7L), any(), any(), any()))
                .thenAnswer(invocation -> {
                    Instant from = invocation.getArgument(1, Instant.class);
                    Instant to = invocation.getArgument(2, Instant.class);
                    return frames.stream()
                            .filter(f -> !f.reportTime().isBefore(from)
                                    && f.reportTime().isBefore(to))
                            .toList();
                });
        saveReturnsTheArgument();

        DeviceGpsQuality quality = realChainService(props).recompute(7L);

        assertThat(quality.getSource()).isEqualTo("HISTORICAL_REST");
        // Both components present and distinct: the window-set bound
        // (oldestKeptStart) is real but loses the max to the newer trust start.
        assertThat(quality.getWindowStart()).isEqualTo(trustStart);
    }

    private static GpsQualityProperties slidingProperties() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setEWindowSemantics("sliding");
        return properties;
    }

    private static DeviceGpsQuality qualityRow(Long deviceId, Instant effectiveSince) {
        DeviceGpsQuality row = new DeviceGpsQuality();
        row.setDeviceId(deviceId);
        row.setEffectiveSince(effectiveSince);
        return row;
    }
}
