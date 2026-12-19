package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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

    private DeviceGpsQualityRecomputeService service() {
        return new DeviceGpsQualityRecomputeService(deviceSignalPort, historicalProvider,
                defaultProvider, qualityRepository, staticResolver);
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
}
