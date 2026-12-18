package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.application.dto.ThresholdOverrideStatus;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Issue #141 B4 (Task 8): threshold override write-side guardrail, stale
 * override reporting and the engine cache invalidation loop.
 */
@ExtendWith(MockitoExtension.class)
class ThresholdOverrideServiceTest {

    private static final Long DEVICE_ID = 7L;
    private static final Long FARM_ID = 5L;
    private static final Long USER_ID = 11L;

    @Mock
    private DeviceGpsQualityRepository qualityRepository;
    @Mock
    private AutoDeviceQualityProvider qualityProvider;

    /** In-memory stand-in for the quality row the tests share. */
    private final Map<Long, DeviceGpsQuality> store = new HashMap<>();

    private ThresholdOverrideService service;

    @BeforeEach
    void setUp() {
        service = new ThresholdOverrideService(
                qualityRepository, qualityProvider,
                new ThresholdOverrideCache(), new GpsQualityProperties());
    }

    // ── shared stubbing ───────────────────────────────────────────────────

    /** Lenient on purpose: each test uses only the store methods it hits. */
    private void stubStore() {
        lenient().when(qualityRepository.findById(any()))
                .thenAnswer(inv -> Optional.ofNullable(store.get(inv.getArgument(0, Long.class))));
        lenient().when(qualityRepository.save(any())).thenAnswer(inv -> {
            DeviceGpsQuality quality = inv.getArgument(0);
            store.put(quality.getDeviceId(), quality);
            return quality;
        });
        lenient().doAnswer(inv -> {
            Long deviceId = inv.getArgument(0);
            BigDecimal override = inv.getArgument(1);
            DeviceGpsQuality row = store.get(deviceId);
            if (row == null && override != null) {
                row = new DeviceGpsQuality();
                row.setDeviceId(deviceId);
                store.put(deviceId, row);
            }
            if (row != null) {
                row.setThresholdOverrideM(override);
            }
            return null;
        }).when(qualityRepository).updateThresholdOverride(any(), any());
    }

    private static DeviceGpsQuality row(Long deviceId, String override) {
        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(deviceId);
        quality.setEStaticM(BigDecimal.valueOf(12));
        quality.setThresholdOverrideM(override == null ? null : new BigDecimal(override));
        return quality;
    }

    /** Envelope 40 / p50 21 / static 12 (or null) — layered estimate. */
    private static QualityEstimate estimateWithStatic(BigDecimal eStatic) {
        return new QualityEstimate(BigDecimal.valueOf(40), "MEDIUM", "HISTORICAL_REST", 10,
                Instant.now(), BigDecimal.valueOf(21), 10, eStatic,
                eStatic == null ? null : "CALIBRATION_POINT");
    }

    // ── PUT ───────────────────────────────────────────────────────────────

    @Test
    void put_happyPath_writesOverrideAndReportsValid() {
        stubStore();
        store.put(DEVICE_ID, row(DEVICE_ID, null));
        when(qualityProvider.estimate(DEVICE_ID)).thenReturn(estimateWithStatic(BigDecimal.valueOf(12)));

        ThresholdOverrideStatus status = service.put(
                FARM_ID, DEVICE_ID, BigDecimal.valueOf(18), USER_ID);

        verify(qualityRepository).updateThresholdOverride(
                DEVICE_ID, new BigDecimal("18.00"));
        verify(qualityRepository, never()).save(any());
        assertThat(status.thresholdOverrideM()).isEqualByComparingTo("18.00");
        assertThat(status.overrideValid()).isTrue();
        assertThat(status.guardrailMinM()).isEqualByComparingTo("6.00");
        assertThat(status.guardrailMaxM()).isEqualByComparingTo("24.00");
        assertThat(status.eStaticM()).isEqualByComparingTo("12");
    }

    @Test
    void put_aboveUpperBound_rejectedWithIntervalMessage() {
        stubStore();
        store.put(DEVICE_ID, row(DEVICE_ID, null));
        when(qualityProvider.estimate(DEVICE_ID)).thenReturn(estimateWithStatic(BigDecimal.valueOf(12)));

        assertThatThrownBy(() -> service.put(
                FARM_ID, DEVICE_ID, BigDecimal.valueOf(30), USER_ID))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                    assertThat(ex.getMessage()).isEqualTo("error.thresholdOutOfGuardrail");
                    assertThat(ex.getMessageArgs())
                            .containsExactly(new BigDecimal("6.00"), new BigDecimal("24.00"));
                });
        verify(qualityRepository, never()).updateThresholdOverride(any(), any());
        verify(qualityRepository, never()).save(any());
    }

    @Test
    void put_belowLowerBound_rejected() {
        stubStore();
        store.put(DEVICE_ID, row(DEVICE_ID, null));
        when(qualityProvider.estimate(DEVICE_ID)).thenReturn(estimateWithStatic(BigDecimal.valueOf(12)));

        assertThatThrownBy(() -> service.put(
                FARM_ID, DEVICE_ID, new BigDecimal("5.98"), USER_ID))
                .isInstanceOf(ApiException.class)
                .hasMessage("error.thresholdOutOfGuardrail");
        verify(qualityRepository, never()).updateThresholdOverride(any(), any());
    }

    @Test
    void put_roundingToleranceEdgesAccepted() {
        stubStore();
        store.put(DEVICE_ID, row(DEVICE_ID, null));
        when(qualityProvider.estimate(DEVICE_ID)).thenReturn(estimateWithStatic(BigDecimal.valueOf(12)));

        // 0.5×12−0.01 = 5.99 and 2×12+0.01 = 24.01 — both inside tolerance.
        service.put(FARM_ID, DEVICE_ID, new BigDecimal("5.99"), USER_ID);
        service.put(FARM_ID, DEVICE_ID, new BigDecimal("24.01"), USER_ID);

        verify(qualityRepository).updateThresholdOverride(DEVICE_ID, new BigDecimal("5.99"));
        verify(qualityRepository).updateThresholdOverride(DEVICE_ID, new BigDecimal("24.01"));
    }

    @Test
    void put_rowAbsent_createsMinimalRowFromEstimate() {
        stubStore();
        when(qualityProvider.estimate(DEVICE_ID)).thenReturn(estimateWithStatic(BigDecimal.valueOf(12)));

        ThresholdOverrideStatus status = service.put(
                FARM_ID, DEVICE_ID, BigDecimal.valueOf(10), USER_ID);

        ArgumentCaptor<DeviceGpsQuality> captor = ArgumentCaptor.forClass(DeviceGpsQuality.class);
        verify(qualityRepository).save(captor.capture());
        DeviceGpsQuality created = captor.getValue();
        assertThat(created.getThresholdOverrideM()).isEqualByComparingTo("10.00");
        assertThat(created.getEStaticM()).isEqualByComparingTo("12");
        assertThat(created.getEStaticSource()).isEqualTo("CALIBRATION_POINT");
        assertThat(created.getConfidence()).isEqualTo("MEDIUM");
        assertThat(created.getSource()).isEqualTo("HISTORICAL_REST");
        assertThat(created.getSampleCount()).isZero();
        assertThat(created.getRestSampleCount()).isZero();
        verify(qualityRepository, never()).updateThresholdOverride(any(), any());
        assertThat(status.thresholdOverrideM()).isEqualByComparingTo("10.00");
        assertThat(status.overrideValid()).isTrue();
    }

    @Test
    void put_withoutStaticBaseline_rejected() {
        stubStore();
        when(qualityProvider.estimate(DEVICE_ID))
                .thenReturn(new QualityEstimate(
                        BigDecimal.valueOf(30), "UNCALIBRATED", "DEFAULT", 0, Instant.now()));

        assertThatThrownBy(() -> service.put(
                FARM_ID, DEVICE_ID, BigDecimal.valueOf(18), USER_ID))
                .isInstanceOf(ApiException.class)
                .hasMessage("error.thresholdNoStaticBaseline");
        verify(qualityRepository, never()).updateThresholdOverride(any(), any());
        verify(qualityRepository, never()).save(any());
    }

    // ── status (B4 read-side reporting) ──────────────────────────────────

    @Test
    void status_overrideStaleAfterRecalibration_reportsInvalidButKeepsValue() {
        stubStore();
        store.put(DEVICE_ID, row(DEVICE_ID, "18.00"));
        // Recalibration moved E_static 12 → 40: interval [20, 80] excludes 18.
        when(qualityProvider.estimate(DEVICE_ID)).thenReturn(estimateWithStatic(BigDecimal.valueOf(40)));

        ThresholdOverrideStatus status = service.status(FARM_ID, DEVICE_ID);

        assertThat(status.thresholdOverrideM()).isEqualByComparingTo("18.00");
        assertThat(status.overrideValid()).isFalse();
        assertThat(status.guardrailMinM()).isEqualByComparingTo("20.00");
        assertThat(status.guardrailMaxM()).isEqualByComparingTo("80.00");
        assertThat(status.eStaticM()).isEqualByComparingTo("40");
    }

    @Test
    void status_withoutRow_reportsNoOverride() {
        stubStore();
        when(qualityProvider.estimate(DEVICE_ID)).thenReturn(estimateWithStatic(BigDecimal.valueOf(12)));

        ThresholdOverrideStatus status = service.status(FARM_ID, DEVICE_ID);

        assertThat(status.thresholdOverrideM()).isNull();
        assertThat(status.overrideValid()).isFalse();
    }

    // ── DELETE ────────────────────────────────────────────────────────────

    @Test
    void delete_clearsOverrideKeepsRow() {
        stubStore();
        store.put(DEVICE_ID, row(DEVICE_ID, "18.00"));
        when(qualityProvider.estimate(DEVICE_ID)).thenReturn(estimateWithStatic(BigDecimal.valueOf(12)));

        ThresholdOverrideStatus status = service.delete(FARM_ID, DEVICE_ID);

        verify(qualityRepository).updateThresholdOverride(DEVICE_ID, null);
        assertThat(status.thresholdOverrideM()).isNull();
        assertThat(status.overrideValid()).isFalse();
    }

    // ── engine loop: cache invalidation + live re-check ──────────────────

    @Test
    void put_thenEngineEstimateSeesOverrideImmediately_andStaleAfterRecalibration() {
        stubStore();
        // Real provider over the mocked store — the full engine loop.
        AtomicReference<BigDecimal> eStatic =
                new AtomicReference<>(BigDecimal.valueOf(12));
        ThresholdOverrideCache cache = new ThresholdOverrideCache();
        GpsQualityProperties properties = new GpsQualityProperties();
        AutoDeviceQualityProvider realProvider = new AutoDeviceQualityProvider(
                List.of(new DeviceQualityProvider() {
                    @Override
                    public String source() {
                        return "HISTORICAL_REST";
                    }

                    @Override
                    public QualityEstimate estimate(Long deviceId) {
                        return estimateWithStatic(eStatic.get());
                    }
                }),
                properties, qualityRepository, cache);
        ThresholdOverrideService loopService = new ThresholdOverrideService(
                qualityRepository, realProvider, cache, properties);

        loopService.put(FARM_ID, DEVICE_ID, BigDecimal.valueOf(18), USER_ID);
        // The put evicted the cache entry: the next frame resolution (first
        // one here) already sees the override — no 60 s wait.
        assertThat(realProvider.estimate(DEVICE_ID).eMeters())
                .isEqualByComparingTo("18");

        // Recalibration moves E_static 12 → 40 while the cached override
        // stays warm: the live interval re-check must still reject it (B4).
        eStatic.set(BigDecimal.valueOf(40));
        assertThat(realProvider.estimate(DEVICE_ID).eMeters())
                .isEqualByComparingTo("40");
        ThresholdOverrideStatus status = loopService.status(FARM_ID, DEVICE_ID);
        assertThat(status.overrideValid()).isFalse();
        assertThat(status.thresholdOverrideM()).isEqualByComparingTo("18.00");
    }
}
