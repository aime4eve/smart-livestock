package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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

    /** Two-arg builder with an empty quality-row store (pre-B4 tests). */
    private static AutoDeviceQualityProvider autoOf(List<DeviceQualityProvider> delegates,
                                                    GpsQualityProperties properties) {
        return new AutoDeviceQualityProvider(
                delegates, properties, new MapQualityRepository(), new ThresholdOverrideCache());
    }

    /**
     * In-memory stand-in for the persisted quality rows (issue #141 B4
     * tests): enough behaviour for the override lookup path, no Mockito.
     */
    private static final class MapQualityRepository implements DeviceGpsQualityRepository {

        private final Map<Long, DeviceGpsQuality> rows = new HashMap<>();

        DeviceGpsQuality put(DeviceGpsQuality quality) {
            rows.put(quality.getDeviceId(), quality);
            return quality;
        }

        @Override
        public DeviceGpsQuality save(DeviceGpsQuality quality) {
            return put(quality);
        }

        @Override
        public Optional<DeviceGpsQuality> findById(Long deviceId) {
            return Optional.ofNullable(rows.get(deviceId));
        }

        @Override
        public List<DeviceGpsQuality> findAllByIds(Collection<Long> deviceIds) {
            return deviceIds.stream().map(rows::get).filter(java.util.Objects::nonNull).toList();
        }

        @Override
        public void updateThresholdOverride(Long deviceId, BigDecimal overrideM) {
            rows.computeIfAbsent(deviceId, id -> {
                DeviceGpsQuality quality = new DeviceGpsQuality();
                quality.setDeviceId(id);
                return quality;
            }).setThresholdOverrideM(overrideM);
        }

        /** Targeted trust-start carrier mirrored like the override above. */
        @Override
        public void updateEffectiveSince(Long deviceId, Instant effectiveSince) {
            rows.computeIfAbsent(deviceId, id -> {
                DeviceGpsQuality quality = new DeviceGpsQuality();
                quality.setDeviceId(id);
                return quality;
            }).setEffectiveSince(effectiveSince);
        }
    }

    // ── #141: engine-uses switch (static default, user ruling 2026-12-18) ──

    private static DeviceQualityProvider layeredStub(
            String source, BigDecimal eMeters, BigDecimal eP50M, BigDecimal eStaticM) {
        return new DeviceQualityProvider() {
            @Override
            public String source() {
                return source;
            }

            @Override
            public QualityEstimate estimate(Long deviceId) {
                return new QualityEstimate(eMeters, "MEDIUM", source, 10, Instant.now(),
                        eP50M, 10, eStaticM, eStaticM == null ? null : "CALIBRATION_POINT");
            }
        };
    }

    @Test
    void engineUsesStaticOverridesEMeters() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setEngineUses("static");
        AutoDeviceQualityProvider auto = autoOf(
                List.of(layeredStub("HISTORICAL_REST",
                        BigDecimal.valueOf(40), BigDecimal.valueOf(21),
                        BigDecimal.valueOf(12))),
                properties);

        assertThat(auto.estimate(1L).eMeters()).isEqualByComparingTo("12");
    }

    @Test
    void engineUsesP50OverridesEMeters() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setEngineUses("p50");
        AutoDeviceQualityProvider auto = autoOf(
                List.of(layeredStub("HISTORICAL_REST",
                        BigDecimal.valueOf(40), BigDecimal.valueOf(21), null)),
                properties);

        assertThat(auto.estimate(1L).eMeters()).isEqualByComparingTo("21");
    }

    @Test
    void engineUsesP95KeepsTheEnvelopeEstimate() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setEngineUses("p95");
        AutoDeviceQualityProvider auto = autoOf(
                List.of(layeredStub("HISTORICAL_REST",
                        BigDecimal.valueOf(40), BigDecimal.valueOf(21),
                        BigDecimal.valueOf(12))),
                properties);

        assertThat(auto.estimate(1L).eMeters()).isEqualByComparingTo("40");
    }

    @Test
    void engineUsesStaticWithoutALayerKeepsTheEnvelope() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setEngineUses("static");
        AutoDeviceQualityProvider auto = autoOf(
                List.of(layeredStub("HISTORICAL_REST",
                        BigDecimal.valueOf(40), BigDecimal.valueOf(21), null)),
                properties);

        assertThat(auto.estimate(1L).eMeters()).isEqualByComparingTo("40");
    }

    @Test
    void autoPrefersReportedThenHistoricalThenDefault() {
        AutoDeviceQualityProvider auto = autoOf(
                List.of(new DefaultQualityProvider(),
                        stub("HISTORICAL_REST", BigDecimal.valueOf(20)),
                        stub("REPORTED_ACCURACY", BigDecimal.valueOf(8))),
                new GpsQualityProperties());

        assertThat(auto.estimate(1L).source()).isEqualTo("REPORTED_ACCURACY");
    }

    @Test
    void autoFallsBackToHistoricalWhenReportedAbsent() {
        AutoDeviceQualityProvider auto = autoOf(
                List.of(new DefaultQualityProvider(),
                        stub("HISTORICAL_REST", BigDecimal.valueOf(20))),
                new GpsQualityProperties());

        assertThat(auto.estimate(1L).source()).isEqualTo("HISTORICAL_REST");
    }

    @Test
    void autoFallsBackToDefaultWhenNoP6OrHistoricalData() {
        AutoDeviceQualityProvider auto = autoOf(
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
        AutoDeviceQualityProvider auto = autoOf(
                List.of(new DefaultQualityProvider()), properties);

        assertThat(auto.estimate(1L).source()).isEqualTo("DEFAULT");
    }

    @Test
    void unknownSourceFallsBackToAutoInsteadOfSilentlyDefaulting() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setSource("TYPO");
        AutoDeviceQualityProvider auto = autoOf(
                List.of(new DefaultQualityProvider(),
                        stub("HISTORICAL_REST", BigDecimal.valueOf(20))),
                properties);

        assertThat(auto.estimate(1L).source()).isEqualTo("HISTORICAL_REST");
    }

    @Test
    void explicitReportedSelectsReported() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setSource("REPORTED");
        AutoDeviceQualityProvider auto = autoOf(
                List.of(new DefaultQualityProvider(),
                        stub("REPORTED_ACCURACY", BigDecimal.valueOf(8))),
                properties);

        assertThat(auto.estimate(1L).source()).isEqualTo("REPORTED_ACCURACY");
    }

    // ── #141 B4 (Task 8): threshold override read-side re-check ──────────

    private static final BigDecimal E_STATIC = BigDecimal.valueOf(12);

    private AutoDeviceQualityProvider providerWithOverride(BigDecimal overrideM,
                                                           GpsQualityProperties properties) {
        MapQualityRepository repository = new MapQualityRepository();
        if (overrideM != null) {
            DeviceGpsQuality row = new DeviceGpsQuality();
            row.setDeviceId(1L);
            row.setThresholdOverrideM(overrideM);
            repository.put(row);
        }
        return new AutoDeviceQualityProvider(
                List.of(layeredStub("HISTORICAL_REST",
                        BigDecimal.valueOf(40), BigDecimal.valueOf(21), E_STATIC)),
                properties,
                repository,
                new ThresholdOverrideCache());
    }

    @Test
    void overrideInsideGuardrailIsInjectedAsEngineE() {
        AutoDeviceQualityProvider auto = providerWithOverride(
                BigDecimal.valueOf(18), new GpsQualityProperties());

        // 18 ∈ [0.5×12, 2×12] = [6, 24] → the engine consumes the override.
        assertThat(auto.estimate(1L).eMeters()).isEqualByComparingTo("18");
    }

    @Test
    void overrideOutsideGuardrailIsIgnoredAndEStaticIsUsed() {
        // 5 < 6 − 0.01 → outside the interval: engine falls back to E_static.
        AutoDeviceQualityProvider auto = providerWithOverride(
                BigDecimal.valueOf(5), new GpsQualityProperties());

        assertThat(auto.estimate(1L).eMeters()).isEqualByComparingTo(E_STATIC);
    }

    @Test
    void noOverrideRowKeepsEStatic() {
        AutoDeviceQualityProvider auto = providerWithOverride(
                null, new GpsQualityProperties());

        assertThat(auto.estimate(1L).eMeters()).isEqualByComparingTo(E_STATIC);
    }

    @Test
    void overrideIsNotInjectedOutsideStaticEngineMode() {
        // The injection point lives in the static branch only — p50 keeps
        // its own layer and never consults the override.
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setEngineUses("p50");
        AutoDeviceQualityProvider auto = providerWithOverride(
                BigDecimal.valueOf(18), properties);

        assertThat(auto.estimate(1L).eMeters()).isEqualByComparingTo("21");
    }
}
