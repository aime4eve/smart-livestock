package com.smartlivestock.iot.domain.service;

import com.smartlivestock.shared.domain.LivestockSpecies;
import com.smartlivestock.shared.domain.MovementPhysics;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Optional;

/**
 * Derives one activity segment distance from consecutive valid GPS fixes.
 *
 * <p>The speed ceiling comes from the animal's species profile (issue #23).
 * Before that it was a single 15 m/s constant, which let a standing animal's
 * 217 m / 21 s coordinate jump (10.4 m/s) through as real movement. An
 * untrusted fix now zeroes the segment and is reported so the caller can
 * flag it (NIX-220 governance counters).
 */
@Service
public class GpsDistanceDerivationService {

    private static final BigDecimal JITTER_METERS = new BigDecimal("5.0");

    public record GpsSegmentPoint(
            BigDecimal latitude, BigDecimal longitude, Instant recordedAt) {}

    /**
     * @param distanceMeters  segment distance, 0 for jitter or untrusted fixes
     * @param untrusted       true when zeroed because the implied speed exceeded the ceiling
     * @param impliedSpeedMps speed between the two fixes, 0 for jitter
     */
    public record Derivation(BigDecimal distanceMeters, boolean untrusted, double impliedSpeedMps) {}

    /** Legacy shape: CATTLE ceiling. */
    public Optional<BigDecimal> deriveDistanceMeters(
            GpsSegmentPoint previous, GpsSegmentPoint current) {
        return deriveDistanceMeters(previous, current, LivestockSpecies.CATTLE);
    }

    public Optional<BigDecimal> deriveDistanceMeters(
            GpsSegmentPoint previous, GpsSegmentPoint current, LivestockSpecies species) {
        return derive(previous, current, species).map(Derivation::distanceMeters);
    }

    public Optional<Derivation> derive(
            GpsSegmentPoint previous, GpsSegmentPoint current, LivestockSpecies species) {
        if (!isValid(previous) || !isValid(current)
                || !current.recordedAt().isAfter(previous.recordedAt())) {
            return Optional.empty();
        }

        MovementPhysics.Assessment assessment = MovementPhysics.assess(
                previous.latitude(), previous.longitude(), previous.recordedAt(),
                current.latitude(), current.longitude(), current.recordedAt(),
                species.normalMaxSpeedMps());
        if (assessment.speedMps() == null) {
            // Gap too long to infer a speed: no segment (pre-existing rule).
            return Optional.empty();
        }
        if (assessment.distanceMeters() < JITTER_METERS.doubleValue()) {
            return Optional.of(new Derivation(
                    BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP), false, 0.0));
        }
        if (!assessment.trusted()) {
            return Optional.of(new Derivation(
                    BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP), true, assessment.speedMps()));
        }
        return Optional.of(new Derivation(
                BigDecimal.valueOf(assessment.distanceMeters()).setScale(1, RoundingMode.HALF_UP),
                false, assessment.speedMps()));
    }

    private boolean isValid(GpsSegmentPoint point) {
        return point != null
                && point.latitude() != null
                && point.longitude() != null
                && point.recordedAt() != null
                && point.latitude().abs().compareTo(BigDecimal.valueOf(90)) <= 0
                && point.longitude().abs().compareTo(BigDecimal.valueOf(180)) <= 0
                && (point.latitude().compareTo(BigDecimal.ZERO) != 0
                || point.longitude().compareTo(BigDecimal.ZERO) != 0);
    }
}
