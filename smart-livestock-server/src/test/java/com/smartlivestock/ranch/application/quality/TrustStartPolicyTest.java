package com.smartlivestock.ranch.application.quality;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Lifecycle spec §2.1: trust-start clamp + the Task-8 sample-window bound. */
class TrustStartPolicyTest {

    private static final Instant NOW_CALENDAR =
            Instant.now().minus(Duration.ofDays(30));

    // ── clamp (Task 3/6 writers, unchanged) ──────────────────────────────

    @Test
    void clampCapsTheFuture() {
        Instant future = Instant.now().plusSeconds(3600);
        assertThat(TrustStartPolicy.clamp(future))
                .isCloseTo(Instant.now(), within(2, java.time.temporal.ChronoUnit.SECONDS));
    }

    @Test
    void clampLiftsPreHdopValuesToTheFloor() {
        assertThat(TrustStartPolicy.clamp(Instant.parse("2026-12-01T00:00:00Z")))
                .isEqualTo(TrustStartPolicy.TRUST_START_LOWER_BOUND);
    }

    // ── sampleWindowFrom (Task 8: max(calendar, effective_since)) ────────

    @Test
    void nullTrustStartKeepsTheCalendarBound() {
        assertThat(TrustStartPolicy.sampleWindowFrom(NOW_CALENDAR, null))
                .isEqualTo(NOW_CALENDAR);
    }

    @Test
    void trustStartInsideTheWindowMovesTheBoundForward() {
        Instant trustStart = Instant.now().minusSeconds(3600);
        assertThat(TrustStartPolicy.sampleWindowFrom(NOW_CALENDAR, trustStart))
                .isEqualTo(trustStart);
    }

    @Test
    void trustStartOlderThanTheWindowCannotExtendIt() {
        // The helper is a pure max(): a start older than the calendar bound
        // (only possible below the clamp floor today; the real 2026-12-18
        // floor ages out of the rolling window from 2027-01-17 on) must not
        // extend the window into history.
        Instant trustStart = Instant.parse("2026-11-01T00:00:00Z");
        assertThat(TrustStartPolicy.sampleWindowFrom(NOW_CALENDAR, trustStart))
                .isEqualTo(NOW_CALENDAR);
    }

    @Test
    void trustStartExactlyOnTheCalendarBoundIsReturnedAsIs() {
        assertThat(TrustStartPolicy.sampleWindowFrom(NOW_CALENDAR, NOW_CALENDAR))
                .isEqualTo(NOW_CALENDAR);
    }
}
