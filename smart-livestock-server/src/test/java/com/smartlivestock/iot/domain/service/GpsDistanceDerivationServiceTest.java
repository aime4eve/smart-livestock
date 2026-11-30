package com.smartlivestock.iot.domain.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class GpsDistanceDerivationServiceTest {

    private final GpsDistanceDerivationService service = new GpsDistanceDerivationService();

    @Test
    void deriveDistanceMeters_returnsHaversineDistanceForValidSegment() {
        var previous = point("28.000000", "112.000000", "2026-08-31T10:00:00Z");
        var current = point("28.001000", "112.000000", "2026-08-31T10:30:00Z");

        Optional<BigDecimal> result = service.deriveDistanceMeters(previous, current);

        assertThat(result).isPresent();
        assertThat(result.get().doubleValue()).isBetween(105.0, 115.0);
    }

    @Test
    void deriveDistanceMeters_treatsSmallMovementAsJitter() {
        var previous = point("28.000000", "112.000000", "2026-08-31T10:00:00Z");
        var current = point("28.000010", "112.000000", "2026-08-31T10:30:00Z");

        assertThat(service.deriveDistanceMeters(previous, current))
                .contains(new BigDecimal("0.0"));
    }

    @Test
    void deriveDistanceMeters_rejectsImplausibleSpeedAsGpsJump() {
        var previous = point("28.000000", "112.000000", "2026-08-31T10:00:00Z");
        var current = point("29.000000", "112.000000", "2026-08-31T10:00:01Z");

        assertThat(service.deriveDistanceMeters(previous, current))
                .contains(new BigDecimal("0.0"));
    }

    @Test
    void deriveDistanceMeters_ignoresStaleOrReversedPoint() {
        var previous = point("28.000000", "112.000000", "2026-08-31T10:00:00Z");
        var stale = point("28.001000", "112.000000", "2026-08-31T23:00:01Z");
        var reversed = point("28.001000", "112.000000", "2026-08-31T09:59:59Z");

        assertThat(service.deriveDistanceMeters(previous, stale)).isEmpty();
        assertThat(service.deriveDistanceMeters(previous, reversed)).isEmpty();
    }

    // ── issue #23: species ceiling instead of the old 15 m/s constant ────

    @Test
    void derive_zeroesAndFlagsTheTestDevice359Jump_underTheCattleCeiling() {
        // 217.5 m in 21 s = 10.4 m/s: passed the old 15 m/s constant, fails cattle.
        var previous = point("28.246370", "112.852180", "2026-11-28T09:21:00Z");
        var current = point("28.246370", "112.854400", "2026-11-28T09:21:21Z");

        var derivation = service.derive(previous, current,
                com.smartlivestock.shared.domain.LivestockSpecies.CATTLE);

        assertThat(derivation).isPresent();
        assertThat(derivation.get().distanceMeters()).isEqualByComparingTo("0.0");
        assertThat(derivation.get().untrusted()).isTrue();
        assertThat(derivation.get().impliedSpeedMps()).isBetween(10.0, 11.0);
    }

    @Test
    void derive_sameSegmentStaysUnflaggedUnderTheLegacyCeiling() {
        var previous = point("28.246370", "112.852180", "2026-11-28T09:21:00Z");
        var current = point("28.246370", "112.854400", "2026-11-28T09:21:21Z");

        var derivation = service.derive(previous, current,
                com.smartlivestock.shared.domain.LivestockSpecies.HORSE);   // uncalibrated: 15 m/s

        assertThat(derivation.get().untrusted()).isFalse();
        assertThat(derivation.get().distanceMeters().doubleValue()).isBetween(210.0, 225.0);
    }

    @Test
    void derive_jitterIsZeroButNotUntrusted() {
        var previous = point("28.000000", "112.000000", "2026-08-31T10:00:00Z");
        var current = point("28.000010", "112.000000", "2026-08-31T10:00:01Z");

        var derivation = service.derive(previous, current,
                com.smartlivestock.shared.domain.LivestockSpecies.CATTLE);

        assertThat(derivation.get().distanceMeters()).isEqualByComparingTo("0.0");
        assertThat(derivation.get().untrusted()).isFalse();
        assertThat(derivation.get().impliedSpeedMps()).isZero();
    }

    @Test
    void derive_trustedSegmentKeepsItsDistance() {
        var previous = point("28.000000", "112.000000", "2026-08-31T10:00:00Z");
        var current = point("28.001000", "112.000000", "2026-08-31T10:30:00Z");

        var derivation = service.derive(previous, current,
                com.smartlivestock.shared.domain.LivestockSpecies.CATTLE);

        assertThat(derivation.get().untrusted()).isFalse();
        assertThat(derivation.get().distanceMeters().doubleValue()).isBetween(105.0, 115.0);
    }

    private GpsDistanceDerivationService.GpsSegmentPoint point(
            String latitude, String longitude, String recordedAt) {
        return new GpsDistanceDerivationService.GpsSegmentPoint(
                new BigDecimal(latitude), new BigDecimal(longitude), Instant.parse(recordedAt));
    }
}
