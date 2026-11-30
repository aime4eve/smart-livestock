package com.smartlivestock.shared.domain;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

/**
 * Pure movement physics shared by the two contexts that evaluate GPS fixes:
 * IoT (segment distance for activity) and Ranch (fence alerts, movement
 * records). Keeping the math in one place is what stops the two from
 * drifting apart on what counts as an implausible fix.
 */
public final class MovementPhysics {

    /**
     * Beyond this gap no speed can be inferred (the animal had time to walk
     * anywhere); the fix is trusted and its speed is unknown.
     */
    public static final Duration MAX_SPEED_INFERENCE_INTERVAL = Duration.ofHours(12);

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    private MovementPhysics() {}

    /**
     * @param distanceMeters great-circle distance from the previous fix (0 when unknown)
     * @param speedMps      implied speed, null when it cannot be inferred
     * @param trusted       false only when the implied speed exceeds {@code maxSpeedMps}
     */
    public record Assessment(double distanceMeters, Double speedMps, boolean trusted) {

        public static final Assessment NO_PREVIOUS = new Assessment(0.0, null, true);
    }

    public static Assessment assess(BigDecimal prevLatitude, BigDecimal prevLongitude, Instant prevAt,
                                    BigDecimal latitude, BigDecimal longitude, Instant recordedAt,
                                    double maxSpeedMps) {
        if (!isValid(prevLatitude, prevLongitude) || prevAt == null
                || !isValid(latitude, longitude) || recordedAt == null) {
            return Assessment.NO_PREVIOUS;
        }
        Duration elapsed = Duration.between(prevAt, recordedAt);
        if (elapsed.isZero() || elapsed.isNegative()) {
            // Replayed or clock-reversed fix: nothing to infer from, never suppress.
            return Assessment.NO_PREVIOUS;
        }
        double distance = haversineMeters(prevLatitude.doubleValue(), prevLongitude.doubleValue(),
                latitude.doubleValue(), longitude.doubleValue());
        if (elapsed.compareTo(MAX_SPEED_INFERENCE_INTERVAL) > 0) {
            return new Assessment(distance, null, true);
        }
        // Nanos, not millis: a sub-millisecond gap must not truncate to zero.
        double seconds = elapsed.toNanos() / 1_000_000_000.0;
        double speed = distance / seconds;
        return new Assessment(distance, speed, speed <= maxSpeedMps);
    }

    /** Haversine great-circle distance (same convention as TrackLineCalculator). */
    public static double haversineMeters(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_METERS * c;
    }

    /** Initial compass bearing of the step from one point to the next (0 = north, 90 = east). */
    public static double bearingDegrees(double lat1, double lng1, double lat2, double lng2) {
        double p1 = Math.toRadians(lat1);
        double p2 = Math.toRadians(lat2);
        double dLng = Math.toRadians(lng2 - lng1);
        double y = Math.sin(dLng) * Math.cos(p2);
        double x = Math.cos(p1) * Math.sin(p2) - Math.sin(p1) * Math.cos(p2) * Math.cos(dLng);
        return (Math.toDegrees(Math.atan2(y, x)) + 360.0) % 360.0;
    }

    /** Smallest angle between two compass bearings, 0 to 180. */
    public static double headingDifference(double bearingA, double bearingB) {
        double diff = Math.abs(bearingA - bearingB) % 360.0;
        return diff > 180.0 ? 360.0 - diff : diff;
    }

    private static boolean isValid(BigDecimal latitude, BigDecimal longitude) {
        return latitude != null && longitude != null
                && latitude.abs().compareTo(BigDecimal.valueOf(90)) <= 0
                && longitude.abs().compareTo(BigDecimal.valueOf(180)) <= 0
                && !(latitude.signum() == 0 && longitude.signum() == 0);
    }
}
