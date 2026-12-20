package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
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

/**
 * Lifecycle plan Task 8: the CALIBRATION_POINT source's standalone query is
 * hard-cut at the per-device trust start (spec §2.1, ISS-04 — switch
 * independent). The provider-path overload consumes the already-cut frames
 * and must not touch the quality repository at all.
 */
@ExtendWith(MockitoExtension.class)
class CalibrationPointStaticSourceTest {

    private static final Long DEVICE_ID = 7L;

    @Mock
    private DeviceSignalPort deviceSignalPort;
    @Mock
    private DeviceGpsQualityRepository qualityRepository;
    /** Plan Task 11: Mockito default false = LEGACY = unfiltered queries. */
    @Mock
    private GnssLinkTierService gnssLinkTierService;

    private CalibrationPointStaticSource source(GpsQualityProperties properties) {
        return new CalibrationPointStaticSource(
                deviceSignalPort, properties, qualityRepository, gnssLinkTierService);
    }

    /** One RTK point and a lowered near-frame threshold. */
    private static GpsQualityProperties pointProperties() {
        GpsQualityProperties properties = new GpsQualityProperties();
        GpsQualityProperties.StaticCalibrationPoint point =
                new GpsQualityProperties.StaticCalibrationPoint();
        point.setLat(28.2400);
        point.setLng(112.8400);
        properties.getStaticCalibrationPoints().add(point);
        properties.setStaticMinFrames(5);
        return properties;
    }

    /** Near-point frames inside one 2 h bucket starting at {@code windowStart}. */
    private static List<DeviceSignalPort.RestFrame> nearPointFrames(
            Instant windowStart, int count) {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            frames.add(new DeviceSignalPort.RestFrame(
                    windowStart.plusSeconds(i * 300L),
                    BigDecimal.valueOf(28.2400 + (i % 3) * 0.000005),
                    BigDecimal.valueOf(112.8400 + (i % 2) * 0.000005),
                    100));
        }
        return frames;
    }

    @Test
    void standaloneQueryLowerBoundMovesToTheTrustStart() {
        Instant trustStart = Instant.now().minusSeconds(3600);
        when(qualityRepository.findById(DEVICE_ID))
                .thenReturn(Optional.of(row(trustStart)));
        lenient().when(deviceSignalPort.findRestFrames(eq(DEVICE_ID), any(), any(), any()))
                .thenReturn(nearPointFrames(Instant.now().minusSeconds(600), 6));

        source(pointProperties()).estimate(DEVICE_ID);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        verify(deviceSignalPort).findRestFrames(eq(DEVICE_ID), from.capture(), any(), any());
        assertThat(from.getValue()).isEqualTo(trustStart);
    }

    /** No row / NULL trust start → the plain 30-day calendar bound. */
    @Test
    void standaloneWithoutATrustStartQueriesTheCalendarWindow() {
        lenient().when(deviceSignalPort.findRestFrames(eq(DEVICE_ID), any(), any(), any()))
                .thenReturn(nearPointFrames(Instant.now().minusSeconds(600), 6));

        source(pointProperties()).estimate(DEVICE_ID);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        verify(deviceSignalPort).findRestFrames(eq(DEVICE_ID), from.capture(), any(), any());
        assertThat(from.getValue()).isCloseTo(
                Instant.now().minus(Duration.ofDays(30)), within(10, ChronoUnit.SECONDS));
    }

    /**
     * Behavioural cut: four post-start near frames (< staticMinFrames) plus
     * six pre-start ones. With the cut the count stays 4 → empty; without it
     * the pre-start frames push the count to 10 → an estimate appears. The
     * Answer emulates the repository BETWEEN contract.
     */
    @Test
    void trustStartCutsPreStartNearFramesFromTheCount() {
        Instant now = Instant.now();
        long anchor = now.getEpochSecond() / 7200 - 1;
        Instant postWindowStart = Instant.ofEpochSecond(anchor * 7200);
        Instant trustStart = postWindowStart;
        List<DeviceSignalPort.RestFrame> allFrames = new ArrayList<>();
        allFrames.addAll(nearPointFrames(postWindowStart.minusSeconds(7200), 6));
        allFrames.addAll(nearPointFrames(postWindowStart, 4));
        when(qualityRepository.findById(DEVICE_ID))
                .thenReturn(Optional.of(row(trustStart)));
        when(deviceSignalPort.findRestFrames(eq(DEVICE_ID), any(), any(), any()))
                .thenAnswer(invocation -> {
                    Instant from = invocation.getArgument(1, Instant.class);
                    Instant to = invocation.getArgument(2, Instant.class);
                    return allFrames.stream()
                            .filter(f -> !f.reportTime().isBefore(from)
                                    && f.reportTime().isBefore(to))
                            .toList();
                });

        assertThat(source(pointProperties()).estimate(DEVICE_ID)).isEmpty();

        // Counterfactual: same frames, no trust start → 10 near frames ≥ 5 →
        // an estimate IS produced. The emptiness above is the cut's doing.
        assertThat(source(pointProperties()).estimate(allFrames)).isPresent();
    }

    /** Provider path: the frames are already cut upstream — no repo read. */
    @Test
    void providerPathResolvesFromGivenFramesWithoutTheQualityRepository() {
        // Bucket-aligned so the six frames form one qualifying window.
        Instant windowStart = Instant.ofEpochSecond(
                Instant.now().getEpochSecond() / 7200 * 7200);

        assertThat(source(pointProperties())
                .estimate(nearPointFrames(windowStart, 6)))
                .as("six near frames in one bucket → clamped floor estimate")
                .isPresent();
        verifyNoInteractions(qualityRepository);
    }

    // ── lifecycle Task 9: the near-point count lives inside the window set ──

    /**
     * R4: near-point frames exist ONLY in a window ≈20 days old. rolling
     * (30-day accumulation) lets the stale frames light the point — the
     * hazard; sliding drops the window from the set (maxAge) → empty, so
     * the stale frames cannot light CALIBRATION_POINT any more.
     */
    @Test
    void slidingStandaloneDropsStaleNearPointFrames() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        Instant staleWindowStart = Instant.ofEpochSecond((anchor - 240) * 7200L);
        List<DeviceSignalPort.RestFrame> staleFrames = nearPointFrames(staleWindowStart, 6);
        when(deviceSignalPort.findRestFrames(eq(DEVICE_ID), any(), any(), any()))
                .thenReturn(staleFrames);

        GpsQualityProperties sliding = pointProperties();
        sliding.setEWindowSemantics("sliding");
        assertThat(source(sliding).estimate(DEVICE_ID)).isEmpty();

        // Counterfactual: rolling still counts the 30-day accumulation.
        assertThat(source(pointProperties()).estimate(DEVICE_ID)).isPresent();
    }

    /** Recent near-point window inside the sliding set → estimate stands. */
    @Test
    void slidingStandaloneProducesAnEstimateFromRecentWindows() {
        long anchor = Instant.now().getEpochSecond() / 7200;
        Instant recentWindowStart = Instant.ofEpochSecond((anchor - 1) * 7200L);
        when(deviceSignalPort.findRestFrames(eq(DEVICE_ID), any(), any(), any()))
                .thenReturn(nearPointFrames(recentWindowStart, 6));

        GpsQualityProperties sliding = pointProperties();
        sliding.setEWindowSemantics("sliding");

        assertThat(source(sliding).estimate(DEVICE_ID)).isPresent();
    }

    private static DeviceGpsQuality row(Instant effectiveSince) {
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(DEVICE_ID);
        quality.setEffectiveSince(effectiveSince);
        return quality;
    }
}
