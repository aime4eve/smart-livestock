package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.GpsFixSample;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.service.FenceStateClassifier;
import com.smartlivestock.ranch.domain.service.LocalMetricProjection;
import com.smartlivestock.ranch.domain.service.SignedDistanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Issue #140: the entry-evidence decision matrix. Geometry is real (the
 * association service over the JTS projection); only the alert repository
 * and the IoT port are mocked, mirroring
 * {@code ThreeLevelFenceAlertEngineTest#setUp}.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FenceEntryEvidenceServiceTest {

    private static final double LAT = 28.240;
    private static final double LNG = 112.840;
    private static final Instant RECORDED_AT = Instant.parse("2026-12-20T00:30:00Z");

    @Mock private AlertRepository alertRepository;
    @Mock private IoTQueryPort ioTQueryPort;

    private FenceEntryEvidenceService service;
    private Livestock livestock;
    private Fence fence;

    @BeforeEach
    void setUp() {
        service = new FenceEntryEvidenceService(
                new FenceAssociationService(new SignedDistanceService(), new FenceStateClassifier()),
                alertRepository, ioTQueryPort);
        livestock = new Livestock(1L, "C001", "ANGUS", "FEMALE", null, null);
        livestock.setId(10L);
        fence = squareFence();
        // Default "no evidence beyond position"; overridden per test.
        when(alertRepository.findByLivestockIdAndFenceId(any(), any())).thenReturn(List.of());
        when(ioTQueryPort.findGpsFixesInBoxForLivestock(any(), any(), any(),
                any(), any(), any(), any())).thenReturn(List.of());
    }

    // ── evidence 1: position ─────────────────────────────────────────────

    @Test
    void previousInsideYieldsPosition() {
        FenceEntryEvidenceService.Evidence evidence = service.evaluate(
                context(center(), farOutside(), RECORDED_AT), fence);

        assertThat(evidence).isEqualTo(FenceEntryEvidenceService.Evidence.POSITION);
        verify(alertRepository, never()).findByLivestockIdAndFenceId(any(), any());
        verifyPortNeverCalled();
    }

    @Test
    void currentInsideYieldsPosition() {
        FenceEntryEvidenceService.Evidence evidence = service.evaluate(
                context(farOutside(), center(), RECORDED_AT), fence);

        assertThat(evidence).isEqualTo(FenceEntryEvidenceService.Evidence.POSITION);
        verify(alertRepository, never()).findByLivestockIdAndFenceId(any(), any());
        verifyPortNeverCalled();
    }

    // ── evidence 2: active episode ───────────────────────────────────────

    @Test
    void activeEpisodeYieldsActiveEpisode() {
        when(alertRepository.findByLivestockIdAndFenceId(10L, 1L))
                .thenReturn(List.of(alert(AlertStatus.ACTIVE)));

        FenceEntryEvidenceService.Evidence evidence = service.evaluate(
                context(farOutside(), farOutside(), RECORDED_AT), fence);

        assertThat(evidence).isEqualTo(FenceEntryEvidenceService.Evidence.ACTIVE_EPISODE);
        verifyPortNeverCalled();
    }

    @Test
    void resolvedEpisodeDoesNotCount() {
        when(alertRepository.findByLivestockIdAndFenceId(10L, 1L))
                .thenReturn(List.of(alert(AlertStatus.DISMISSED)));

        FenceEntryEvidenceService.Evidence evidence = service.evaluate(
                context(farOutside(), farOutside(), RECORDED_AT), fence);

        assertThat(evidence).isEqualTo(FenceEntryEvidenceService.Evidence.NONE);
    }

    // ── evidence 3: history ──────────────────────────────────────────────

    @Test
    void trustedInsideSampleYieldsHistory() {
        portReturns(List.of(fix(center(), null, null)));

        FenceEntryEvidenceService.Evidence evidence = service.evaluate(
                context(farOutside(), farOutside(), RECORDED_AT), fence);

        assertThat(evidence).isEqualTo(FenceEntryEvidenceService.Evidence.HISTORY);
    }

    @Test
    void onlyOutsideSamplesYieldNone() {
        portReturns(List.of(fix(farOutside(), null, null)));

        FenceEntryEvidenceService.Evidence evidence = service.evaluate(
                context(farOutside(), farOutside(), RECORDED_AT), fence);

        assertThat(evidence).isEqualTo(FenceEntryEvidenceService.Evidence.NONE);
    }

    @Test
    void emptyHistoryYieldsNone() {
        portReturns(List.of());

        FenceEntryEvidenceService.Evidence evidence = service.evaluate(
                context(farOutside(), farOutside(), RECORDED_AT), fence);

        assertThat(evidence).isEqualTo(FenceEntryEvidenceService.Evidence.NONE);
    }

    /** All samples inside the fence but past the frame-quality gate: no history. */
    @Test
    void untrustedInsideSamplesYieldNone() {
        portReturns(List.of(fix(center(), 5.1, 9)));

        FenceEntryEvidenceService.Evidence evidence = service.evaluate(
                context(farOutside(), farOutside(), RECORDED_AT), fence);

        assertThat(evidence).isEqualTo(FenceEntryEvidenceService.Evidence.NONE);
    }

    // ── quality-filter boundaries ────────────────────────────────────────

    @Test
    void hdopAtTheGateLimitPasses() {
        portReturns(List.of(fix(center(), 5.0, 9)));

        assertThat(service.evaluate(context(farOutside(), farOutside(), RECORDED_AT), fence))
                .isEqualTo(FenceEntryEvidenceService.Evidence.HISTORY);
    }

    @Test
    void hdopAboveTheGateLimitIsExcluded() {
        portReturns(List.of(fix(center(), 5.1, 9)));

        assertThat(service.evaluate(context(farOutside(), farOutside(), RECORDED_AT), fence))
                .isEqualTo(FenceEntryEvidenceService.Evidence.NONE);
    }

    @Test
    void fourSatellitesPass() {
        portReturns(List.of(fix(center(), null, 4)));

        assertThat(service.evaluate(context(farOutside(), farOutside(), RECORDED_AT), fence))
                .isEqualTo(FenceEntryEvidenceService.Evidence.HISTORY);
    }

    @Test
    void threeSatellitesAreExcluded() {
        portReturns(List.of(fix(center(), null, 3)));

        assertThat(service.evaluate(context(farOutside(), farOutside(), RECORDED_AT), fence))
                .isEqualTo(FenceEntryEvidenceService.Evidence.NONE);
    }

    @Test
    void nullQualityIndicatorsPass() {
        portReturns(List.of(fix(center(), null, null)));

        assertThat(service.evaluate(context(farOutside(), farOutside(), RECORDED_AT), fence))
                .isEqualTo(FenceEntryEvidenceService.Evidence.HISTORY);
    }

    /** Firmware-inflated accuracy is a capped participant, never an excluder. */
    @Test
    void inflatedAccuracyDoesNotExclude() {
        portReturns(List.of(new GpsFixSample(center().latitude(), center().longitude(),
                300.0, null, null, RECORDED_AT)));

        assertThat(service.evaluate(context(farOutside(), farOutside(), RECORDED_AT), fence))
                .isEqualTo(FenceEntryEvidenceService.Evidence.HISTORY);
    }

    // ── time window ──────────────────────────────────────────────────────

    @Test
    void historyWindowUsesTheFrameTime() {
        service.evaluate(context(farOutside(), farOutside(), RECORDED_AT), fence);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> to = ArgumentCaptor.forClass(Instant.class);
        verify(ioTQueryPort).findGpsFixesInBoxForLivestock(eq(10L), from.capture(), to.capture(),
                any(), any(), any(), any());
        assertThat(to.getValue()).isEqualTo(RECORDED_AT);
        assertThat(from.getValue())
                .isEqualTo(RECORDED_AT.minus(FenceEntryEvidenceService.LOOKBACK));
    }

    @Test
    void historyWindowFallsBackToNow() {
        Instant before = Instant.now();
        service.evaluate(context(farOutside(), farOutside(), null), fence);

        ArgumentCaptor<Instant> to = ArgumentCaptor.forClass(Instant.class);
        verify(ioTQueryPort).findGpsFixesInBoxForLivestock(eq(10L), any(), to.capture(),
                any(), any(), any(), any());
        assertThat(to.getValue()).isCloseTo(before, within(5, ChronoUnit.SECONDS));
    }

    // ── bounding box ─────────────────────────────────────────────────────

    @Test
    void historyBoxPadsTheVerticesByBufferPlusMargin() {
        service.evaluate(context(farOutside(), farOutside(), RECORDED_AT), fence);

        ArgumentCaptor<BigDecimal> latMin = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<BigDecimal> latMax = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<BigDecimal> lngMin = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<BigDecimal> lngMax = ArgumentCaptor.forClass(BigDecimal.class);
        verify(ioTQueryPort).findGpsFixesInBoxForLivestock(eq(10L), any(), any(),
                latMin.capture(), latMax.capture(), lngMin.capture(), lngMax.capture());

        // buffer 50 + margin 20 = 70 m at 110000 m per degree; lng scaled at
        // the fence's centre latitude.
        double latPad = 70 / FenceEntryEvidenceService.METERS_PER_DEGREE;
        double lngPad = 70 / (FenceEntryEvidenceService.METERS_PER_DEGREE
                * Math.cos(Math.toRadians(LAT + dLat() / 2)));
        assertThat(latMin.getValue().doubleValue()).isCloseTo(LAT - latPad, within(1e-9));
        assertThat(latMax.getValue().doubleValue()).isCloseTo(LAT + dLat() + latPad, within(1e-9));
        assertThat(lngMin.getValue().doubleValue()).isCloseTo(LNG - lngPad, within(1e-9));
        assertThat(lngMax.getValue().doubleValue()).isCloseTo(LNG + dLng() + lngPad, within(1e-9));
    }

    // ── degenerate ring ──────────────────────────────────────────────────

    @Test
    void degenerateRingSkipsThePort() {
        fence.setVertices(List.of(point(LAT, LNG), point(LAT, LNG + dLng())));

        FenceEntryEvidenceService.Evidence evidence = service.evaluate(
                context(farOutside(), farOutside(), RECORDED_AT), fence);

        assertThat(evidence).isEqualTo(FenceEntryEvidenceService.Evidence.NONE);
        verifyPortNeverCalled();
    }

    @Test
    void emptyRingSkipsThePort() {
        fence.setVertices(List.of());

        FenceEntryEvidenceService.Evidence evidence = service.evaluate(
                context(farOutside(), farOutside(), RECORDED_AT), fence);

        assertThat(evidence).isEqualTo(FenceEntryEvidenceService.Evidence.NONE);
        verifyPortNeverCalled();
    }

    // ── fixtures ─────────────────────────────────────────────────────────

    /** Frame with the given fixes; recordedAt is the frame time under test. */
    private FenceAlertContext context(GpsCoordinate previous, GpsCoordinate current,
                                      Instant recordedAt) {
        Instant previousAt = recordedAt == null ? null : recordedAt.minus(Duration.ofMinutes(30));
        return new FenceAlertContext(livestock, 1L, 30L, current, previous,
                MovementState.NORMAL, MovementState.NORMAL, true, true,
                previousAt, recordedAt, "AGENTIC_PLATFORM");
    }

    private void portReturns(List<GpsFixSample> samples) {
        when(ioTQueryPort.findGpsFixesInBoxForLivestock(eq(10L), any(), any(),
                any(), any(), any(), any())).thenReturn(samples);
    }

    private void verifyPortNeverCalled() {
        verify(ioTQueryPort, never()).findGpsFixesInBoxForLivestock(any(), any(), any(),
                any(), any(), any(), any());
    }

    /** FENCE_APPROACH row on the fixture fence; status set explicitly. */
    private static Alert alert(AlertStatus status) {
        Alert alert = new Alert(1L, 10L, 1L,
                AlertType.FENCE_APPROACH, Severity.WARNING, "zone exit");
        alert.setPhase(FenceState.JUST_LEFT.name());
        alert.setStatus(status);
        return alert;
    }

    /** Fix sample at the fixture point; quality indicators as given. */
    private static GpsFixSample fix(GpsCoordinate at, Double hdop, Integer satellites) {
        return new GpsFixSample(at.latitude(), at.longitude(), null,
                hdop == null ? null : BigDecimal.valueOf(hdop), satellites, RECORDED_AT);
    }

    private static Fence squareFence() {
        Fence fence = new Fence();
        fence.setId(1L);
        fence.setFarmId(1L);
        fence.setVertices(List.of(
                point(LAT, LNG),
                point(LAT, LNG + dLng()),
                point(LAT + dLat(), LNG + dLng()),
                point(LAT + dLat(), LNG)));
        fence.setBufferDistance(50);
        return fence;
    }

    private static GpsCoordinate center() {
        return point(LAT + dLat() / 2, LNG + dLng() / 2);
    }

    private static GpsCoordinate farOutside() {
        return point(LAT + dLat() / 2, LNG + dLng() + 60 / metersPerDegreeLng());
    }

    private static double dLat() {
        return 100 / LocalMetricProjection.METERS_PER_DEGREE_LAT;
    }

    private static double dLng() {
        return 100 / metersPerDegreeLng();
    }

    private static double metersPerDegreeLng() {
        return LocalMetricProjection.METERS_PER_DEGREE_LAT * Math.cos(Math.toRadians(LAT));
    }

    private static GpsCoordinate point(double lat, double lng) {
        return new GpsCoordinate(BigDecimal.valueOf(lat), BigDecimal.valueOf(lng));
    }
}
