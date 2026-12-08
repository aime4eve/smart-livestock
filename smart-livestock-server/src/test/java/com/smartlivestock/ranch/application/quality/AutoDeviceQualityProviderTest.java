package com.smartlivestock.ranch.application.quality;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** P2-T0: AUTO prefers reported -> historical -> default, with fallbacks. */
class AutoDeviceQualityProviderTest {

    private static DeviceQualityProvider stub(String source, BigDecimal eMeters) {
        return new DeviceQualityProvider() {
            @Override
            public String source() {
                return source;
            }

            @Override
            public QualityEstimate estimate(Long deviceId) {
                return new QualityEstimate(eMeters, "MEDIUM", source, 10, Instant.now());
            }
        };
    }

    @Test
    void autoPrefersReportedThenHistoricalThenDefault() {
        AutoDeviceQualityProvider auto = new AutoDeviceQualityProvider(
                List.of(new DefaultQualityProvider(),
                        stub("HISTORICAL_REST", BigDecimal.valueOf(20)),
                        stub("REPORTED_ACCURACY", BigDecimal.valueOf(8))),
                new GpsQualityProperties());

        assertThat(auto.estimate(1L).source()).isEqualTo("REPORTED_ACCURACY");
    }

    @Test
    void autoFallsBackToHistoricalWhenReportedAbsent() {
        AutoDeviceQualityProvider auto = new AutoDeviceQualityProvider(
                List.of(new DefaultQualityProvider(),
                        stub("HISTORICAL_REST", BigDecimal.valueOf(20))),
                new GpsQualityProperties());

        assertThat(auto.estimate(1L).source()).isEqualTo("HISTORICAL_REST");
    }

    @Test
    void autoFallsBackToDefaultWhenNoP6OrHistoricalData() {
        AutoDeviceQualityProvider auto = new AutoDeviceQualityProvider(
                List.of(new DefaultQualityProvider()),
                new GpsQualityProperties());

        QualityEstimate estimate = auto.estimate(1L);
        assertThat(estimate.source()).isEqualTo("DEFAULT");
        assertThat(estimate.eMeters()).isEqualByComparingTo("30");
        assertThat(estimate.confidence()).isEqualTo("UNCALIBRATED");
    }

    @Test
    void explicitHistoricalFallsBackToDefaultWhenAbsent() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setSource("HISTORICAL");
        AutoDeviceQualityProvider auto = new AutoDeviceQualityProvider(
                List.of(new DefaultQualityProvider()), properties);

        assertThat(auto.estimate(1L).source()).isEqualTo("DEFAULT");
    }

    @Test
    void unknownSourceFallsBackToAutoInsteadOfSilentlyDefaulting() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setSource("TYPO");
        AutoDeviceQualityProvider auto = new AutoDeviceQualityProvider(
                List.of(new DefaultQualityProvider(),
                        stub("HISTORICAL_REST", BigDecimal.valueOf(20))),
                properties);

        assertThat(auto.estimate(1L).source()).isEqualTo("HISTORICAL_REST");
    }

    @Test
    void explicitReportedSelectsReported() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setSource("REPORTED");
        AutoDeviceQualityProvider auto = new AutoDeviceQualityProvider(
                List.of(new DefaultQualityProvider(),
                        stub("REPORTED_ACCURACY", BigDecimal.valueOf(8))),
                properties);

        assertThat(auto.estimate(1L).source()).isEqualTo("REPORTED_ACCURACY");
    }
}
