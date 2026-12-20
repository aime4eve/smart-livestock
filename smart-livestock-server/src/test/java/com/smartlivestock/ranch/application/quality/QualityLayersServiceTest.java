package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.application.dto.QualityLayersDto;
import com.smartlivestock.ranch.application.dto.ThresholdOverrideStatus;
import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Issue #141 Task 10: three-layer quality read — direct read of a fresh
 * row, lazy recompute on a missing/stale row, last-session summary,
 * threshold-override passthrough (three states) and the farm-membership
 * 404 guard.
 */
@ExtendWith(MockitoExtension.class)
class QualityLayersServiceTest {

    private static final Long FARM_ID = 5L;
    private static final Long DEVICE_ID = 7L;

    @Mock
    private DeviceGpsQualityRepository qualityRepository;
    @Mock
    private DeviceCalibrationSessionRepository sessionRepository;
    @Mock
    private DeviceGpsQualityRecomputeService recomputeService;
    @Mock
    private ThresholdOverrideService thresholdOverrideService;
    @Mock
    private DeviceSignalPort deviceSignalPort;

    private QualityLayersService service;

    @BeforeEach
    void setUp() {
        service = new QualityLayersService(qualityRepository, sessionRepository,
                recomputeService, thresholdOverrideService, deviceSignalPort);
    }

    // ── shared stubbing ───────────────────────────────────────────────────

    /** Lenient on purpose: each test stubs only what it exercises. */
    private void stubDeviceOnFarm() {
        lenient().when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(new DeviceSignalPort.DeviceSignal(
                        DEVICE_ID, FARM_ID, 3L, "T301", "online", Instant.now())));
    }

    private void stubNoSession() {
        lenient().when(sessionRepository.findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                        DEVICE_ID, CalibrationSessionService.STATUS_COMPLETED))
                .thenReturn(Optional.empty());
    }

    /** Envelope 40 / p50 21 / static 12, fresh one hour ago. */
    private static DeviceGpsQuality freshRow() {
        return row(Instant.now().minus(1, ChronoUnit.HOURS));
    }

    private static DeviceGpsQuality row(Instant updatedAt) {
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(DEVICE_ID);
        quality.setEStaticM(BigDecimal.valueOf(12));
        quality.setEStaticSource("CALIBRATION_POINT");
        quality.setEP95M(BigDecimal.valueOf(40));
        quality.setEP50M(BigDecimal.valueOf(21));
        quality.setConfidence("MEDIUM");
        quality.setSampleCount(10);
        quality.setRestSampleCount(8);
        quality.setUpdatedAt(updatedAt);
        return quality;
    }

    private static ThresholdOverrideStatus status(BigDecimal override, boolean valid,
                                                 String min, String max, BigDecimal eStatic) {
        return new ThresholdOverrideStatus(override, valid,
                min == null ? null : new BigDecimal(min),
                max == null ? null : new BigDecimal(max),
                eStatic);
    }

    private void stubStatus(ThresholdOverrideStatus override) {
        lenient().when(thresholdOverrideService.status(FARM_ID, DEVICE_ID))
                .thenReturn(override);
    }

    // ── direct read / lazy refresh ────────────────────────────────────────

    @Test
    void freshRow_readDirectly_noRecompute() {
        stubDeviceOnFarm();
        stubNoSession();
        stubStatus(status(null, false, null, null, BigDecimal.valueOf(12)));
        DeviceGpsQuality row = freshRow();
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.of(row));

        QualityLayersDto dto = service.get(FARM_ID, DEVICE_ID);

        assertThat(dto.eStaticM()).isEqualByComparingTo("12");
        assertThat(dto.eStaticSource()).isEqualTo("CALIBRATION_POINT");
        assertThat(dto.eP95M()).isEqualByComparingTo("40");
        assertThat(dto.eP50M()).isEqualByComparingTo("21");
        assertThat(dto.confidence()).isEqualTo("MEDIUM");
        assertThat(dto.sampleCount()).isEqualTo(10);
        assertThat(dto.restSampleCount()).isEqualTo(8);
        assertThat(dto.updatedAt()).isNotNull();
        verify(recomputeService, never()).recompute(DEVICE_ID);
    }

    @Test
    void missingRow_triggersRecomputeAndReadsFreshRow() {
        stubDeviceOnFarm();
        stubNoSession();
        stubStatus(status(null, false, null, null, BigDecimal.valueOf(12)));
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.empty());
        DeviceGpsQuality recomputed = freshRow();
        recomputed.setEStaticM(new BigDecimal("12.50"));
        when(recomputeService.recompute(DEVICE_ID)).thenReturn(recomputed);

        QualityLayersDto dto = service.get(FARM_ID, DEVICE_ID);

        verify(recomputeService).recompute(DEVICE_ID);
        assertThat(dto.eStaticM()).isEqualByComparingTo("12.50");
        assertThat(dto.sampleCount()).isEqualTo(10);
    }

    @Test
    void staleRow_olderThanSevenDays_triggersRecompute() {
        stubDeviceOnFarm();
        stubNoSession();
        stubStatus(status(null, false, null, null, BigDecimal.valueOf(12)));
        when(qualityRepository.findById(DEVICE_ID))
                .thenReturn(Optional.of(row(Instant.now().minus(8, ChronoUnit.DAYS))));
        DeviceGpsQuality recomputed = freshRow();
        when(recomputeService.recompute(DEVICE_ID)).thenReturn(recomputed);

        QualityLayersDto dto = service.get(FARM_ID, DEVICE_ID);

        verify(recomputeService).recompute(DEVICE_ID);
        assertThat(dto.updatedAt()).isEqualTo(recomputed.getUpdatedAt().atOffset(ZoneOffset.UTC));
    }

    @Test
    void rowExactlyAtStalenessBoundary_triggersRecompute() {
        stubDeviceOnFarm();
        stubNoSession();
        stubStatus(status(null, false, null, null, BigDecimal.valueOf(12)));
        // 7 days + 1 minute → strictly older than the window.
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.of(row(
                Instant.now().minus(QualityLayersService.STALE_AFTER)
                        .minus(1, ChronoUnit.MINUTES))));
        when(recomputeService.recompute(DEVICE_ID)).thenReturn(freshRow());

        service.get(FARM_ID, DEVICE_ID);

        verify(recomputeService).recompute(DEVICE_ID);
    }

    // ── lastSession ───────────────────────────────────────────────────────

    @Test
    void noCompletedSession_lastSessionNull() {
        stubDeviceOnFarm();
        stubNoSession();
        stubStatus(status(null, false, null, null, BigDecimal.valueOf(12)));
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.of(freshRow()));

        QualityLayersDto dto = service.get(FARM_ID, DEVICE_ID);

        assertThat(dto.lastSession()).isNull();
        // Only COMPLETED rows are looked up — the query itself proves it.
        verify(sessionRepository).findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                DEVICE_ID, "COMPLETED");
    }

    @Test
    void completedSession_lastSessionMapped() {
        stubDeviceOnFarm();
        stubStatus(status(null, false, null, null, BigDecimal.valueOf(12)));
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.of(freshRow()));
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setId(77L);
        session.setDeviceId(DEVICE_ID);
        session.setStartedAt(Instant.parse("2026-12-18T02:00:00Z"));
        session.setEndedAt(Instant.parse("2026-12-18T06:00:00Z"));
        session.setFrameCount(52);
        session.setEP90M(BigDecimal.valueOf(9.90));
        when(sessionRepository.findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                DEVICE_ID, "COMPLETED")).thenReturn(Optional.of(session));

        QualityLayersDto dto = service.get(FARM_ID, DEVICE_ID);

        assertThat(dto.lastSession()).isNotNull();
        assertThat(dto.lastSession().startedAt().toInstant())
                .isEqualTo(Instant.parse("2026-12-18T02:00:00Z"));
        assertThat(dto.lastSession().endedAt().toInstant())
                .isEqualTo(Instant.parse("2026-12-18T06:00:00Z"));
        assertThat(dto.lastSession().frameCount()).isEqualTo(52);
        assertThat(dto.lastSession().eP90M()).isEqualByComparingTo("9.90");
    }

    // ── threshold override passthrough (three states) ─────────────────────

    @Test
    void overrideValid_baselineIsOverride() {
        stubDeviceOnFarm();
        stubNoSession();
        stubStatus(status(new BigDecimal("18.00"), true, "6.00", "24.00",
                BigDecimal.valueOf(12)));
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.of(freshRow()));

        QualityLayersDto dto = service.get(FARM_ID, DEVICE_ID);

        assertThat(dto.threshold().overrideM()).isEqualByComparingTo("18.00");
        assertThat(dto.threshold().overrideValid()).isTrue();
        assertThat(dto.threshold().guardrailMinM()).isEqualByComparingTo("6.00");
        assertThat(dto.threshold().guardrailMaxM()).isEqualByComparingTo("24.00");
        assertThat(dto.currentBaselineM()).isEqualByComparingTo("18.00");
    }

    @Test
    void overrideStaleAfterRecalibration_baselineFallsBackToEStatic() {
        stubDeviceOnFarm();
        stubNoSession();
        // E_static moved 12 → 40; the override 18 left the interval (B4).
        stubStatus(status(new BigDecimal("18.00"), false, "20.00", "80.00",
                BigDecimal.valueOf(40)));
        DeviceGpsQuality row = freshRow();
        row.setEStaticM(BigDecimal.valueOf(40));
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.of(row));

        QualityLayersDto dto = service.get(FARM_ID, DEVICE_ID);

        assertThat(dto.threshold().overrideM()).isEqualByComparingTo("18.00");
        assertThat(dto.threshold().overrideValid()).isFalse();
        assertThat(dto.currentBaselineM()).isEqualByComparingTo("40");
    }

    @Test
    void overrideAbsent_baselineIsEStatic() {
        stubDeviceOnFarm();
        stubNoSession();
        stubStatus(status(null, false, "6.00", "24.00", BigDecimal.valueOf(12)));
        when(qualityRepository.findById(DEVICE_ID)).thenReturn(Optional.of(freshRow()));

        QualityLayersDto dto = service.get(FARM_ID, DEVICE_ID);

        assertThat(dto.threshold().overrideM()).isNull();
        assertThat(dto.threshold().overrideValid()).isFalse();
        assertThat(dto.currentBaselineM()).isEqualByComparingTo("12");
    }

    // ── farm membership guard ─────────────────────────────────────────────

    @Test
    void deviceOnAnotherFarm_404_beforeAnyQualityRead() {
        stubDeviceOnFarm();
        assertThatThrownBy(() -> service.get(99L, DEVICE_ID))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
                    assertThat(ex.getMessage()).isEqualTo("error.qualityDeviceNotOnFarm");
                });
        verifyNoInteractions(qualityRepository, recomputeService,
                thresholdOverrideService, sessionRepository);
    }

    @Test
    void uninstalledDevice_404() {
        when(deviceSignalPort.findInstalledDeviceSignals()).thenReturn(List.of());
        assertThatThrownBy(() -> service.get(FARM_ID, DEVICE_ID))
                .isInstanceOf(ApiException.class)
                .hasMessage("error.qualityDeviceNotOnFarm");
        verifyNoInteractions(qualityRepository, recomputeService);
    }
}
