package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.iot.domain.model.DeviceType;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.PropertySourcesPlaceholdersResolver;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Calibration-lifecycle plan 2026-12-19 Task 1: the shipped application.yml
 * must carry every new {@code smartlivestock.gps-quality.*} and
 * {@code smartlivestock.calibration.*} key at the correct prefix level with
 * defaults that keep current behaviour (keys only — no consumer is wired in
 * Task 1).
 *
 * <p>Both directions are asserted. Defaults from the real yml catch a wrong
 * or missing placeholder fallback; the env-override test proves the whole
 * env → yml placeholder → properties chain resolves at the right block
 * level — a key misplaced into another block would bind nothing and stay at
 * its Java field default (the spec §3.3 prefix warning).</p>
 */
class GpsQualityPropertiesTest {

    private static final String GPS_PREFIX = "smartlivestock.gps-quality";
    private static final String CALIBRATION_PREFIX = "smartlivestock.calibration";

    /** Loads the real application.yml and binds the given prefix, with the given simulated env vars at top priority. */
    private <T> T bind(String prefix, Class<T> type, Map<String, Object> simulatedEnv) throws IOException {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources()
                .replace("systemEnvironment",
                        new SystemEnvironmentPropertySource("systemEnvironment", simulatedEnv));
        List<PropertySource<?>> yaml = new YamlPropertySourceLoader()
                .load("applicationConfig", new ClassPathResource("application.yml"));
        yaml.forEach(source -> environment.getPropertySources().addLast(source));

        return new Binder(ConfigurationPropertySources.get(environment),
                new PropertySourcesPlaceholdersResolver(environment))
                .bind(prefix, Bindable.of(type))
                .get();
    }

    @Test
    void shippedYmlBindsEveryNewKeyToItsDefault() throws Exception {
        GpsQualityProperties gps = bind(GPS_PREFIX, GpsQualityProperties.class, new HashMap<>());
        CalibrationProperties calibration = bind(CALIBRATION_PREFIX, CalibrationProperties.class, new HashMap<>());

        // Existing keys stay untouched (regression spot checks).
        assertThat(gps.getSource()).isEqualTo("AUTO");
        assertThat(gps.getEngineUses()).isEqualTo("static");
        assertThat(gps.getStaticModelMeters()).isEqualTo(15.0);
        assertThat(gps.getStaticMinFrames()).isEqualTo(20);
        assertThat(gps.isP6Enabled()).isFalse();
        assertThat(gps.getSessionTimeoutHours()).isEqualTo(24);

        // New keys, defaults per plan T1 verification line / spec §3.3.
        // radius=50 — the tuned §2.5 value, live since T12 switched every
        // consumer to this field (the 100 m compile-time constant is gone).
        assertThat(gps.getCalibrationRadiusM()).isEqualTo(50.0);
        assertThat(gps.getStaticWindow().getMaxWindows()).isEqualTo(8);
        assertThat(gps.getStaticWindow().getMaxAgeDays()).isEqualTo(7);
        assertThat(gps.getStaticWindow().getChangepointK()).isEqualTo(3);
        assertThat(gps.getStaticWindow().getChangepointRatio()).isEqualTo(0.5);
        assertThat(gps.getGnssTierMinFrames()).isEqualTo(1);
        assertThat(gps.isGnssOnlyFilter()).isFalse();
        assertThat(gps.getEWindowSemantics()).isEqualTo("rolling");

        assertThat(calibration.isEnforceBeforeInstall()).isFalse();
        assertThat(calibration.getSessionValidityDays()).isEqualTo(30);
        assertThat(calibration.getLocatingDeviceTypes()).containsExactly(DeviceType.TRACKER);
    }

    @Test
    void envOverridesReachEveryNewKeyThroughYmlPlaceholders() throws Exception {
        Map<String, Object> env = new HashMap<>();
        env.put("GPS_QUALITY_CALIBRATION_RADIUS_M", "75");
        env.put("GPS_QUALITY_STATIC_WINDOW_MAX_WINDOWS", "4");
        env.put("GPS_QUALITY_STATIC_WINDOW_MAX_AGE_DAYS", "3");
        env.put("GPS_QUALITY_STATIC_WINDOW_CHANGEPOINT_K", "2");
        env.put("GPS_QUALITY_STATIC_WINDOW_CHANGEPOINT_RATIO", "0.3");
        env.put("GPS_QUALITY_GNSS_TIER_MIN_FRAMES", "5");
        env.put("GPS_QUALITY_GNSS_ONLY_FILTER", "true");
        env.put("GPS_QUALITY_E_WINDOW_SEMANTICS", "sliding");
        env.put("SMARTLIVESTOCK_CALIBRATION_ENFORCE_BEFORE_INSTALL", "true");
        env.put("SMARTLIVESTOCK_CALIBRATION_SESSION_VALIDITY_DAYS", "45");
        env.put("SMARTLIVESTOCK_CALIBRATION_LOCATING_DEVICE_TYPES", "TRACKER,CAPSULE");

        GpsQualityProperties gps = bind(GPS_PREFIX, GpsQualityProperties.class, env);
        CalibrationProperties calibration = bind(CALIBRATION_PREFIX, CalibrationProperties.class, env);

        assertThat(gps.getCalibrationRadiusM()).isEqualTo(75.0);
        assertThat(gps.getStaticWindow().getMaxWindows()).isEqualTo(4);
        assertThat(gps.getStaticWindow().getMaxAgeDays()).isEqualTo(3);
        assertThat(gps.getStaticWindow().getChangepointK()).isEqualTo(2);
        assertThat(gps.getStaticWindow().getChangepointRatio()).isEqualTo(0.3);
        assertThat(gps.getGnssTierMinFrames()).isEqualTo(5);
        assertThat(gps.isGnssOnlyFilter()).isTrue();
        assertThat(gps.getEWindowSemantics()).isEqualTo("sliding");

        assertThat(calibration.isEnforceBeforeInstall()).isTrue();
        assertThat(calibration.getSessionValidityDays()).isEqualTo(45);
        // Comma-separated env value splits into the whitelist via the binder.
        assertThat(calibration.getLocatingDeviceTypes())
                .containsExactly(DeviceType.TRACKER, DeviceType.CAPSULE);
    }

    /** Plan Task 9 switch contract: trim/lowercase; unknown/null → rolling. */
    @Test
    void windowSemanticsNormalizesAndUnknownFallsBackToRolling() {
        GpsQualityProperties gps = new GpsQualityProperties();
        assertThat(gps.effectiveWindowSemantics()).isEqualTo("rolling");
        assertThat(gps.isSlidingWindow()).isFalse();

        gps.setEWindowSemantics("  SLIDING ");
        assertThat(gps.effectiveWindowSemantics()).isEqualTo("sliding");
        assertThat(gps.isSlidingWindow()).isTrue();

        gps.setEWindowSemantics("weird");
        assertThat(gps.effectiveWindowSemantics()).isEqualTo("rolling");
        assertThat(gps.isSlidingWindow()).isFalse();

        gps.setEWindowSemantics(null);
        assertThat(gps.isSlidingWindow()).isFalse();
    }
}
