package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Issue #141 Task 5: the four-priority static error chain (spec §1/§5.6). */
@ExtendWith(MockitoExtension.class)
class StaticErrorResolverTest {

    private static final Instant BASE = Instant.parse("2026-12-01T00:00:00Z");
    private static final Long DEVICE_ID = 7L;

    @Mock
    private DeviceCalibrationSessionRepository sessionRepository;
    @Mock
    private DeviceSignalPort deviceSignalPort;
    @Mock
    private GpsLogRepository gpsLogRepository;
    /** Trust-start read of the Task-8 wired sources; unstubbed → no row →
     * the pre-Task-8 calendar-window behaviour (Mockito default empty). */
    @Mock
    private DeviceGpsQualityRepository qualityRepository;
    /** Plan Task 11: GNSS tiering; Mockito default false = LEGACY. */
    @Mock
    private GnssLinkTierService gnssLinkTierService;

    // ── helpers ──────────────────────────────────────────────────────────

    private StaticErrorResolver resolver(GpsQualityProperties properties) {
        return resolver(properties, mock(ReportedAccuracyStaticSource.class));
    }

    private StaticErrorResolver resolver(GpsQualityProperties properties,
                                         ReportedAccuracyStaticSource p6) {
        return resolver(properties, p6, new CalibrationProperties());
    }

    private StaticErrorResolver resolver(GpsQualityProperties properties,
                                         ReportedAccuracyStaticSource p6,
                                         CalibrationProperties calibrationProperties) {
        return new StaticErrorResolver(sessionRepository,
                new CalibrationPointStaticSource(
                        deviceSignalPort, properties, qualityRepository, gnssLinkTierService),
                p6, properties, calibrationProperties);
    }

    /** Properties with one RTK point and a lowered near-frame threshold. */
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

    private DeviceCalibrationSession session(String status, Instant endedAt, String eP90) {
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setDeviceId(DEVICE_ID);
        session.setStatus(status);
        session.setEndedAt(endedAt);
        session.setEP90M(eP90 == null ? null : new BigDecimal(eP90));
        return session;
    }

    private void givenSession(DeviceCalibrationSession session) {
        when(sessionRepository.findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                DEVICE_ID, StaticErrorResolver.STATUS_COMPLETED))
                .thenReturn(Optional.of(session));
    }

    private void givenPointFrames() {
        lenient().when(deviceSignalPort.findRestFrames(
                        eq(DEVICE_ID), any(), any(), any()))
                .thenReturn(stationaryFrames(6));
    }

    private void givenAccuracyFrames(int count) {
        // Ascending 1..count so the nearest-rank P90 is deterministic.
        List<BigDecimal> accuracies = IntStream.rangeClosed(1, count)
                .mapToObj(BigDecimal::valueOf)
                .collect(java.util.stream.Collectors.toList());
        lenient().when(gpsLogRepository.findAccuraciesByDeviceIds(
                        any(), any(), any()))
                .thenReturn(accuracies);
    }

    private void givenAccuracyValue(double value, int count) {
        List<BigDecimal> accuracies = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            accuracies.add(BigDecimal.valueOf(value));
        }
        lenient().when(gpsLogRepository.findAccuraciesByDeviceIds(
                        any(), any(), any()))
                .thenReturn(accuracies);
    }

    /** Six frames in one 2 h window, sub-metre jitter around the RTK point. */
    private static List<DeviceSignalPort.RestFrame> stationaryFrames(int count) {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            frames.add(new DeviceSignalPort.RestFrame(
                    BASE.plusSeconds(i * 300L),
                    BigDecimal.valueOf(28.2400 + (i % 3) * 0.000005),
                    BigDecimal.valueOf(112.8400 + (i % 2) * 0.000005),
                    100));
        }
        return frames;
    }

    // ── priority matrix ──────────────────────────────────────────────────

    @Test
    void freshCompletedSessionBeatsPointAndP6() {
        GpsQualityProperties properties = pointProperties();
        properties.setP6Enabled(true);
        givenSession(session("COMPLETED",
                Instant.now().minus(Duration.ofDays(1)), "8.1"));
        givenPointFrames();
        givenAccuracyFrames(60);

        StaticErrorResolver.StaticEstimation estimation =
                resolver(properties, new ReportedAccuracyStaticSource(gpsLogRepository, qualityRepository, gnssLinkTierService))
                        .resolve(DEVICE_ID);

        assertThat(estimation.source()).isEqualTo("CALIBRATION_SESSION");
        assertThat(estimation.eStaticM()).isEqualByComparingTo("8.10");
    }

    @Test
    void sessionExpiredAfter30DaysFallsToTheCalibrationPoint() {
        givenSession(session("COMPLETED",
                Instant.now().minus(Duration.ofDays(31)), "8.1"));
        givenPointFrames();

        StaticErrorResolver.StaticEstimation estimation =
                resolver(pointProperties()).resolve(DEVICE_ID);

        assertThat(estimation.source()).isEqualTo("CALIBRATION_POINT");
        // Sub-metre jitter clamps to the [5, 50] floor.
        assertThat(estimation.eStaticM()).isEqualByComparingTo("5.00");
    }

    @Test
    void pointBeatsP6WhenBothAvailable() {
        GpsQualityProperties properties = pointProperties();
        properties.setP6Enabled(true);
        givenPointFrames();
        givenAccuracyFrames(60);

        StaticErrorResolver.StaticEstimation estimation =
                resolver(properties, new ReportedAccuracyStaticSource(gpsLogRepository, qualityRepository, gnssLinkTierService))
                        .resolve(DEVICE_ID);

        assertThat(estimation.source()).isEqualTo("CALIBRATION_POINT");
    }

    @Test
    void everythingEmptyFallsToTheModelDefault() {
        givenPointFrames();

        StaticErrorResolver.StaticEstimation estimation =
                resolver(new GpsQualityProperties()).resolve(DEVICE_ID);

        assertThat(estimation.source()).isEqualTo("MODEL_DEFAULT");
        assertThat(estimation.eStaticM()).isEqualByComparingTo("15.00");
    }

    @Test
    void sessionWithNullEP90IsNotUsable() {
        givenSession(session("COMPLETED",
                Instant.now().minus(Duration.ofDays(1)), null));
        givenPointFrames();

        StaticErrorResolver.StaticEstimation estimation =
                resolver(new GpsQualityProperties()).resolve(DEVICE_ID);

        assertThat(estimation.source()).isEqualTo("MODEL_DEFAULT");
    }

    @Test
    void nullDeviceIdGoesStraightToTheModelDefault() {
        StaticErrorResolver.StaticEstimation estimation =
                resolver(new GpsQualityProperties()).resolve(null);

        assertThat(estimation.source()).isEqualTo("MODEL_DEFAULT");
        verifyNoInteractions(sessionRepository, deviceSignalPort,
                gpsLogRepository);
    }

    // ── P6 grey-scale switch (B6, default off) ───────────────────────────

    @Test
    void p6OffSkipsReportedAccuracyEvenWithEnoughFrames() {
        givenPointFrames();
        ReportedAccuracyStaticSource p6 = mock(ReportedAccuracyStaticSource.class);

        StaticErrorResolver.StaticEstimation estimation =
                resolver(new GpsQualityProperties(), p6).resolve(DEVICE_ID);

        assertThat(estimation.source()).isEqualTo("MODEL_DEFAULT");
        verifyNoInteractions(p6);
    }

    @Test
    void p6OnWith49FramesIsIgnored() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setP6Enabled(true);
        givenPointFrames();
        givenAccuracyFrames(49);

        StaticErrorResolver.StaticEstimation estimation =
                resolver(properties, new ReportedAccuracyStaticSource(gpsLogRepository, qualityRepository, gnssLinkTierService))
                        .resolve(DEVICE_ID);

        assertThat(estimation.source()).isEqualTo("MODEL_DEFAULT");
        assertThat(estimation.eStaticM()).isEqualByComparingTo("15.00");
    }

    @Test
    void p6OnWith50FramesProducesTheAccuracyP90() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setP6Enabled(true);
        givenPointFrames();
        // Ascending 1..50: nearest-rank P90 = 45, inside [5, 50].
        givenAccuracyFrames(50);

        StaticErrorResolver.StaticEstimation estimation =
                resolver(properties, new ReportedAccuracyStaticSource(gpsLogRepository, qualityRepository, gnssLinkTierService))
                        .resolve(DEVICE_ID);

        assertThat(estimation.source()).isEqualTo("REPORTED_ACCURACY");
        assertThat(estimation.eStaticM()).isEqualByComparingTo("45.00");
    }

    @Test
    void reportedAccuracyBelowTheFloorIsClampedToFive() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setP6Enabled(true);
        givenPointFrames();
        givenAccuracyValue(3.0, 50);

        StaticErrorResolver.StaticEstimation estimation =
                resolver(properties, new ReportedAccuracyStaticSource(gpsLogRepository, qualityRepository, gnssLinkTierService))
                        .resolve(DEVICE_ID);

        assertThat(estimation.source()).isEqualTo("REPORTED_ACCURACY");
        assertThat(estimation.eStaticM()).isEqualByComparingTo("5.00");
    }

    @Test
    void reportedAccuracyAboveTheCeilingIsClampedToFifty() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setP6Enabled(true);
        givenPointFrames();
        givenAccuracyValue(80.0, 50);

        StaticErrorResolver.StaticEstimation estimation =
                resolver(properties, new ReportedAccuracyStaticSource(gpsLogRepository, qualityRepository, gnssLinkTierService))
                        .resolve(DEVICE_ID);

        assertThat(estimation.source()).isEqualTo("REPORTED_ACCURACY");
        assertThat(estimation.eStaticM()).isEqualByComparingTo("50.00");
    }

    // ── provider-path overload (frames handed over, no re-query) ─────────

    @Test
    void providerPathReusesTheGivenFramesWithoutRequery() {
        givenSession(session("COMPLETED",
                Instant.now().minus(Duration.ofDays(31)), "8.1"));

        StaticErrorResolver.StaticEstimation estimation =
                resolver(new GpsQualityProperties())
                        .resolve(DEVICE_ID, stationaryFrames(6));

        assertThat(estimation.source()).isEqualTo("MODEL_DEFAULT");
        verify(deviceSignalPort, never()).findRestFrames(
                any(), any(), any(), any());
    }

    // ── single freshness authority (lifecycle ISS-05, plan Task 3) ────────

    @Test
    void sessionValidityDaysConfigMovesTheFreshnessBoundaryOutwards() {
        // 40 days old: outside the default 30-day window, inside a 45-day one.
        givenSession(session("COMPLETED",
                Instant.now().minus(Duration.ofDays(40)), "8.1"));
        givenPointFrames();
        CalibrationProperties calibrationProperties = new CalibrationProperties();
        calibrationProperties.setSessionValidityDays(45);

        StaticErrorResolver.StaticEstimation estimation =
                resolver(pointProperties(), mock(ReportedAccuracyStaticSource.class),
                        calibrationProperties)
                        .resolve(DEVICE_ID);

        assertThat(estimation.source()).isEqualTo("CALIBRATION_SESSION");
        assertThat(estimation.eStaticM()).isEqualByComparingTo("8.10");
    }

    @Test
    void sessionValidityDaysConfigMovesTheFreshnessBoundaryInwards() {
        // 10 days old: inside the default 30-day window, outside a 7-day one.
        givenSession(session("COMPLETED",
                Instant.now().minus(Duration.ofDays(10)), "8.1"));
        givenPointFrames();
        CalibrationProperties calibrationProperties = new CalibrationProperties();
        calibrationProperties.setSessionValidityDays(7);

        StaticErrorResolver.StaticEstimation estimation =
                resolver(pointProperties(), mock(ReportedAccuracyStaticSource.class),
                        calibrationProperties)
                        .resolve(DEVICE_ID);

        assertThat(estimation.source()).isEqualTo("CALIBRATION_POINT");
    }
}
