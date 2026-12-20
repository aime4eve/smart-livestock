package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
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
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Lifecycle plan Task 8: the P6 (REPORTED_ACCURACY) 7-day sample window is
 * intersected with the per-device trust start —
 * {@code max(now − 7d, effective_since)} (spec §2.1, ISS-04).
 */
@ExtendWith(MockitoExtension.class)
class ReportedAccuracyStaticSourceTest {

    private static final Long DEVICE_ID = 7L;

    @Mock
    private GpsLogRepository gpsLogRepository;
    @Mock
    private DeviceGpsQualityRepository qualityRepository;
    /** Plan Task 11: Mockito default false = LEGACY = unfiltered query. */
    @Mock
    private GnssLinkTierService gnssLinkTierService;

    private ReportedAccuracyStaticSource source() {
        return new ReportedAccuracyStaticSource(
                gpsLogRepository, qualityRepository, gnssLinkTierService);
    }

    private void givenAccuracies(int count) {
        // Ascending 1..count so the nearest-rank P90 is deterministic.
        lenient().when(gpsLogRepository.findAccuraciesByDeviceIds(any(), any(), any()))
                .thenReturn(IntStream.rangeClosed(1, count)
                        .mapToObj(BigDecimal::valueOf)
                        .toList());
    }

    @Test
    void queryLowerBoundIntersectsTheTrustStart() {
        Instant trustStart = Instant.now().minusSeconds(3600);
        when(qualityRepository.findById(DEVICE_ID))
                .thenReturn(Optional.of(row(trustStart)));
        givenAccuracies(50);

        source().estimate(DEVICE_ID);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        verify(gpsLogRepository).findAccuraciesByDeviceIds(
                eq(List.of(DEVICE_ID)), from.capture(), any());
        assertThat(from.getValue()).isEqualTo(trustStart);
    }

    /** No row / NULL trust start → the plain rolling 7-day window. */
    @Test
    void withoutATrustStartQueriesTheRolling7dWindow() {
        givenAccuracies(50);

        source().estimate(DEVICE_ID);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        verify(gpsLogRepository).findAccuraciesByDeviceIds(
                eq(List.of(DEVICE_ID)), from.capture(), any());
        assertThat(from.getValue()).isCloseTo(
                Instant.now().minus(Duration.ofDays(7)), within(10, ChronoUnit.SECONDS));
    }

    /** The cut also applies behaviourally: pre-start samples cannot feed the P90. */
    @Test
    void preTrustStartSamplesCannotProduceTheEstimate() {
        Instant trustStart = Instant.now().minusSeconds(3600);
        when(qualityRepository.findById(DEVICE_ID))
                .thenReturn(Optional.of(row(trustStart)));
        // Repository contract keyed on the from argument: the trust-start
        // bound returns nothing (pre-start samples are cut), while the plain
        // calendar bound would have returned the full 50 — so the emptiness
        // below is the cut's doing, not missing data.
        when(gpsLogRepository.findAccuraciesByDeviceIds(any(), any(), any()))
                .thenAnswer(invocation -> {
                    Instant from = invocation.getArgument(1, Instant.class);
                    return trustStart.equals(from)
                            ? List.<BigDecimal>of()
                            : IntStream.rangeClosed(1, 50)
                                    .mapToObj(BigDecimal::valueOf)
                                    .toList();
                });

        assertThat(source().estimate(DEVICE_ID)).isEmpty();
    }

    private static DeviceGpsQuality row(Instant effectiveSince) {
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(DEVICE_ID);
        quality.setEffectiveSince(effectiveSince);
        return quality;
    }

    // ── Task 11 · GNSS-only accuracy sampling (lifecycle spec §2.4) ──────

    /**
     * A GNSS-tier device samples hdop-bearing accuracies only — the old-link
     * frames' claimed values (15–37 m claimed, 89–184 m scattered,
     * 512@0fb98e) never reach the P90, and the unfiltered read is not issued.
     */
    @Test
    void gnssTierDeviceSamplesOnlyHdopBearingAccuracies() {
        when(gnssLinkTierService.filterAppliesOverGpsLogs(eq(DEVICE_ID), any(), any()))
                .thenReturn(true);
        // 60 constant 42 m samples (≥ MIN_FRAMES; P90 raw 42 stays inside the
        // clamp — the gate, not the percentile, is what this test pins).
        when(gpsLogRepository.findAccuraciesByDeviceIdsGnssOnly(any(), any(), any()))
                .thenReturn(java.util.Collections.nCopies(60, new BigDecimal("42")));

        Optional<BigDecimal> estimate = source().estimate(DEVICE_ID);

        assertThat(estimate).isPresent();
        assertThat(estimate.get()).isEqualByComparingTo("42");
        verify(gpsLogRepository).findAccuraciesByDeviceIdsGnssOnly(
                eq(List.of(DEVICE_ID)), any(), any());
        verify(gpsLogRepository, never()).findAccuraciesByDeviceIds(any(), any(), any());
    }

    /** LEGACY device (0 hdop frames in the sample window): the original
     * unfiltered read stands — the P6 chain never breaks on old firmware. */
    @Test
    void legacyDeviceKeepsTheUnfilteredAccuracySample() {
        givenAccuracies(50);

        Optional<BigDecimal> estimate = source().estimate(DEVICE_ID);

        assertThat(estimate).isPresent();
        verify(gpsLogRepository).findAccuraciesByDeviceIds(
                eq(List.of(DEVICE_ID)), any(), any());
        verify(gpsLogRepository, never())
                .findAccuraciesByDeviceIdsGnssOnly(any(), any(), any());
    }

    /** The tier observation window is the sample window itself (7d ∩ trust). */
    @Test
    void tierObservationWindowIsTheSampleWindow() {
        Instant trustStart = Instant.now().minusSeconds(1800);
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.of(row(trustStart)));
        when(gnssLinkTierService.filterAppliesOverGpsLogs(eq(DEVICE_ID), any(), any()))
                .thenReturn(true);
        when(gpsLogRepository.findAccuraciesByDeviceIdsGnssOnly(any(), any(), any()))
                .thenReturn(List.of());

        source().estimate(DEVICE_ID);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        verify(gnssLinkTierService).filterAppliesOverGpsLogs(
                eq(DEVICE_ID), from.capture(), any());
        assertThat(from.getValue()).isEqualTo(trustStart);
    }
}
