package com.smartlivestock.platform.messaging.push;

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
 * #42 regression: the shipped application.yml must bind the APNs block into
 * {@link PushProperties} — above all {@code key-base64}, whose value arrives
 * via the {@code SMARTLIVESTOCK_PUSH_APNS_KEY_B64} env placeholder. The old
 * {@code key-b64} key did not match the relaxed-bound field name, so Spring
 * silently dropped it and {@code keyBase64} stayed null. Env values here are
 * dummies and the system-environment source is simulated in-memory — the
 * real environment is never touched and no real key material is used.
 */
class PushPropertiesBindingTest {

    private static final String PREFIX = "smartlivestock.push.apns";

    /** Loads the real application.yml and binds the APNs block, with the given simulated env vars at top priority. */
    private PushProperties bindWithEnvironment(Map<String, Object> simulatedEnv) throws IOException {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources()
                .replace("systemEnvironment",
                        new SystemEnvironmentPropertySource("systemEnvironment", simulatedEnv));
        List<PropertySource<?>> yaml = new YamlPropertySourceLoader()
                .load("applicationConfig", new ClassPathResource("application.yml"));
        yaml.forEach(source -> environment.getPropertySources().addLast(source));

        return new Binder(ConfigurationPropertySources.get(environment),
                new PropertySourcesPlaceholdersResolver(environment))
                .bind(PREFIX, Bindable.of(PushProperties.class))
                .get();
    }

    @Test
    void envVarsBindThroughYmlPlaceholdersIntoPushProperties() throws Exception {
        Map<String, Object> env = new HashMap<>();
        env.put("SMARTLIVESTOCK_PUSH_APNS_ENABLED", "true");
        env.put("SMARTLIVESTOCK_PUSH_APNS_KEY_B64", "QUJD");
        env.put("SMARTLIVESTOCK_PUSH_APNS_KEY_ID", "KEYID");
        env.put("SMARTLIVESTOCK_PUSH_APNS_TEAM_ID", "TEAMID");
        env.put("SMARTLIVESTOCK_PUSH_APNS_ENVIRONMENT", "production");
        env.put("SMARTLIVESTOCK_PUSH_MERGE_WINDOW_MINUTES", "7");

        PushProperties properties = bindWithEnvironment(env);

        assertThat(properties.isEnabled()).isTrue();
        // The #42 core: keyBase64 receives the env value bridged by the yml
        // placeholder — under the old key-b64 name this stayed null.
        assertThat(properties.getKeyBase64()).isEqualTo("QUJD");
        assertThat(properties.getKeyId()).isEqualTo("KEYID");
        assertThat(properties.getTeamId()).isEqualTo("TEAMID");
        assertThat(properties.getEnvironment()).isEqualTo("production");
        // No KEY_PATH variable, so the placeholder default resolves empty.
        assertThat(properties.getKeyPath()).isEmpty();
        assertThat(properties.getTopic()).isEqualTo("com.hktlora.smartlivestock");
        assertThat(properties.getLocale()).isEqualTo("zh");
        assertThat(properties.getMergeWindowMinutes()).isEqualTo(7);
    }

    @Test
    void missingEnvVarsLeaveBlankDefaults() throws Exception {
        PushProperties properties = bindWithEnvironment(new HashMap<>());

        assertThat(properties.isEnabled()).isFalse();
        // Placeholder defaults are empty strings (never null) — the exact
        // shape that slipped past the old null-based guards.
        assertThat(properties.getKeyBase64()).isEmpty();
        assertThat(properties.getKeyPath()).isEmpty();
        assertThat(properties.getKeyId()).isEmpty();
        assertThat(properties.getTeamId()).isEmpty();
        assertThat(properties.getEnvironment()).isEqualTo("sandbox");
        assertThat(properties.getTopic()).isEqualTo("com.hktlora.smartlivestock");
        assertThat(properties.getLocale()).isEqualTo("zh");
        assertThat(properties.getMergeWindowMinutes()).isEqualTo(5);
    }
}
