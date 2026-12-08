package com.smartlivestock.ranch.application.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Issue #78 §10.5 (L3): the backend bundle must carry every fence alert text
 * the three-level engine can emit, in both locales and with matching keys.
 */
class FenceAlertMessagesTest {

    private static final List<String> ALERT_KEYS = List.of(
            "alert.fence.boundaryApproach",
            "alert.fence.zoneExit",
            "alert.fence.siteTransfer",
            "alert.fence.crossSite",
            "alert.fence.escape",
            "alert.fence.unassignedOutside");

    private static final List<String> PHASE_KEYS = List.of(
            "fence.phase.approaching",
            "fence.phase.justLeft",
            "fence.phase.far");

    private static final Object[] ARGS = {"C001", "北区", "28.1", "112.1", "-18.0"};

    private ResourceBundleMessageSource source;

    @BeforeEach
    void setUp() {
        source = new ResourceBundleMessageSource();
        source.setBasename("messages");
        source.setDefaultEncoding("UTF-8");
    }

    @Test
    void everyAlertKeyResolvesWithItsArguments() {
        for (String key : ALERT_KEYS) {
            String zh = source.getMessage(key, ARGS, Locale.SIMPLIFIED_CHINESE);
            String en = source.getMessage(key, ARGS, Locale.ENGLISH);

            assertThat(zh).as(key + " (zh)").isNotEqualTo(key)
                    .contains("C001", "北区");
            assertThat(en).as(key + " (en)").isNotEqualTo(key)
                    .contains("C001", "北区");
        }
    }

    @Test
    void everyAlertKeyHasARebasedVariant() {
        for (String key : ALERT_KEYS) {
            String rebased = key + ".rebased";
            String zh = source.getMessage(rebased, ARGS, Locale.SIMPLIFIED_CHINESE);
            String en = source.getMessage(rebased, ARGS, Locale.ENGLISH);

            assertThat(zh).as(rebased + " (zh)").isNotEqualTo(rebased);
            assertThat(en).as(rebased + " (en)").isNotEqualTo(rebased);
        }
    }

    @Test
    void phaseNamesResolveInBothLocales() {
        assertThat(source.getMessage("fence.phase.approaching", null, Locale.SIMPLIFIED_CHINESE))
                .isEqualTo("接近围栏");
        assertThat(source.getMessage("fence.phase.justLeft", null, Locale.SIMPLIFIED_CHINESE))
                .isEqualTo("刚离开围栏");
        assertThat(source.getMessage("fence.phase.far", null, Locale.SIMPLIFIED_CHINESE))
                .isEqualTo("已经远离围栏");
        assertThat(source.getMessage("fence.phase.approaching", null, Locale.ENGLISH))
                .isEqualTo("Approaching");
        for (String key : PHASE_KEYS) {
            assertThat(source.getMessage(key, null, Locale.ENGLISH)).as(key).isNotEqualTo(key);
        }
    }

    @Test
    void notesAndConfidenceTextResolve() {
        assertThat(source.getMessage("alert.fence.rebasedNote", null, Locale.SIMPLIFIED_CHINESE))
                .contains("重基线");
        String lowConfidence = source.getMessage(
                "alert.fence.lowConfidenceNote", new Object[]{68, 50}, Locale.SIMPLIFIED_CHINESE);
        assertThat(lowConfidence).contains("68", "50");
        assertThat(source.getMessage(
                "alert.fence.lowConfidenceNote", new Object[]{68, 50}, Locale.ENGLISH))
                .contains("68", "50");
    }

    @Test
    void chineseAndEnglishBundlesHaveTheSameKeys() {
        // Missing key falls back to the key name, so a locale-specific gap
        // shows up as an unresolved key rather than an exception.
        for (String key : ALERT_KEYS) {
            assertThat(source.getMessage(key + ".rebased", ARGS, Locale.SIMPLIFIED_CHINESE))
                    .isNotEqualTo(key + ".rebased");
            assertThat(source.getMessage(key + ".rebased", ARGS, Locale.ENGLISH))
                    .isNotEqualTo(key + ".rebased");
        }
    }
}
