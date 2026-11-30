package com.smartlivestock.shared.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class MovementPhysicsTest {

    private static final Instant T0 = Instant.parse("2026-11-28T09:10:32Z");

    @Test
    void noPreviousFix_isTrustedWithNoDistance() {
        MovementPhysics.Assessment a = MovementPhysics.assess(
                null, null, null, bd("28.2460"), bd("112.8510"), T0, 5.0);

        assertThat(a.trusted()).isTrue();
        assertThat(a.distanceMeters()).isZero();
        assertThat(a.speedMps()).isNull();
    }

    @Test
    void reversedClock_isTrustedWithNoDistance() {
        MovementPhysics.Assessment a = MovementPhysics.assess(
                bd("28.2460"), bd("112.8510"), T0, bd("28.3000"), bd("112.8510"), T0.minusSeconds(5), 5.0);

        assertThat(a.trusted()).isTrue();
        assertThat(a.distanceMeters()).isZero();
    }

    @Test
    void gapTooLongToInferSpeed_isTrustedWithDistanceAndNoSpeed() {
        MovementPhysics.Assessment a = MovementPhysics.assess(
                bd("28.2460"), bd("112.8510"), T0, bd("28.2462"), bd("112.8510"),
                T0.plus(MovementPhysics.MAX_SPEED_INFERENCE_INTERVAL).plusSeconds(1), 5.0);

        assertThat(a.trusted()).isTrue();
        assertThat(a.speedMps()).isNull();
        assertThat(a.distanceMeters()).isBetween(20.0, 25.0);
    }

    @Test
    void testDevice359Jump_218mIn14s_isUntrustedForCattle() {
        // Standing animal whose fix alternates between two points (2026-11-28, test env).
        MovementPhysics.Assessment a = MovementPhysics.assess(
                bd("28.24637"), bd("112.85218"), T0,
                bd("28.24637"), bd("112.85440"), T0.plusSeconds(14),
                LivestockSpecies.CATTLE.normalMaxSpeedMps());

        assertThat(a.distanceMeters()).isBetween(210.0, 225.0);
        assertThat(a.speedMps()).isBetween(15.0, 16.0);
        assertThat(a.trusted()).isFalse();
    }

    @Test
    void theSameJumpAt30MinuteCadence_isTrusted() {
        // 218 m in 30 min is 0.12 m/s: a normal walk at the default cadence.
        MovementPhysics.Assessment a = MovementPhysics.assess(
                bd("28.24637"), bd("112.85218"), T0,
                bd("28.24637"), bd("112.85440"), T0.plusSeconds(1800),
                LivestockSpecies.CATTLE.normalMaxSpeedMps());

        assertThat(a.trusted()).isTrue();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        // speed m/s | trusted under the CATTLE ceiling (5.0)
        "1.4          | true",
        "4.99         | true",
        "5.01         | false",
        "8.0          | false"
    })
    void cattleCeilingAtFiveMetersPerSecond(double speedMps, boolean trusted) {
        // 1 degree of latitude is ~111 km: pick the latitude offset that gives the speed.
        double seconds = 1000.0;
        double meters = speedMps * seconds;
        double degrees = meters / 111_194.9;
        String lat = String.format("%.9f", 28.0 + degrees);

        MovementPhysics.Assessment a = MovementPhysics.assess(
                bd("28.000000000"), bd("112.000000"), T0,
                bd(lat), bd("112.000000"), T0.plusMillis((long) (seconds * 1000)),
                LivestockSpecies.CATTLE.normalMaxSpeedMps());

        assertThat(a.trusted()).isEqualTo(trusted);
    }

    @Test
    void uncalibratedSpeciesKeepTheLegacyCeiling() {
        MovementPhysics.Assessment horse = MovementPhysics.assess(
                bd("28.000000000"), bd("112.000000"), T0,
                bd("28.062950000"), bd("112.000000"), T0.plusSeconds(1000),
                LivestockSpecies.HORSE.normalMaxSpeedMps());   // 7 m/s gallop

        assertThat(horse.trusted()).isTrue();
        assertThat(LivestockSpecies.SHEEP.normalMaxSpeedMps()).isEqualTo(15.0);
        assertThat(LivestockSpecies.CAMEL.normalMaxSpeedMps()).isEqualTo(15.0);
    }

    // ── heading (ruling R5 / D4: three drift fixes heading the same way) ──

    @Test
    void bearingIsACompassAngle() {
        assertThat(MovementPhysics.bearingDegrees(28.0, 112.0, 28.1, 112.0)).isCloseTo(0.0, within(1e-9));      // north
        assertThat(MovementPhysics.bearingDegrees(28.0, 112.0, 28.0, 112.1)).isCloseTo(90.0, within(0.1));      // east (along a parallel: 89.98°)
        assertThat(MovementPhysics.bearingDegrees(28.0, 112.0, 27.9, 112.0)).isCloseTo(180.0, within(1e-9));    // south
        assertThat(MovementPhysics.bearingDegrees(28.0, 112.0, 28.0, 111.9)).isCloseTo(270.0, within(0.1));     // west
    }

    @Test
    void aStepThatGoesNowhereHasNoHeading() {
        assertThat(MovementPhysics.bearingDegrees(28.0, 112.0, 28.0, 112.0)).isNaN();
        assertThat(MovementPhysics.bearingDegrees(28.0, 112.0, 28.00001, 112.0)).isNaN();   // ~1 m: jitter
        assertThat(Double.isNaN(MovementPhysics.bearingDegrees(28.0, 112.0, 28.0001, 112.0))).isFalse(); // ~11 m
    }

    @Test
    void headingDifferenceIsTheSmallestAngleBetweenBearings() {
        assertThat(MovementPhysics.headingDifference(85, 95)).isCloseTo(10.0, within(1e-9));    // a bending road
        assertThat(MovementPhysics.headingDifference(350, 10)).isCloseTo(20.0, within(1e-9));   // across north
        assertThat(MovementPhysics.headingDifference(90, 270)).isCloseTo(180.0, within(1e-9));  // a jump and its return
        assertThat(MovementPhysics.headingDifference(90, 150)).isCloseTo(60.0, within(1e-9));   // exactly at the tolerance
    }

    @Test
    void speciesCodeResolution() {
        assertThat(LivestockSpecies.fromCode(null)).isEqualTo(LivestockSpecies.CATTLE);
        assertThat(LivestockSpecies.fromCode(" ")).isEqualTo(LivestockSpecies.CATTLE);
        assertThat(LivestockSpecies.fromCode("horse")).isEqualTo(LivestockSpecies.HORSE);
        assertThat(LivestockSpecies.fromCode("UNKNOWN")).isEqualTo(LivestockSpecies.CATTLE);
    }

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }
}
