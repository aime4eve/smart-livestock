package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.MovementState;

import java.time.Duration;
import java.time.Instant;

/**
 * One trustworthy GPS fix as seen by a {@link FenceAlertEngine}. The consumer
 * assembles it after the movement assessment and the position projection.
 */
public record FenceAlertContext(
        Livestock livestock,
        Long farmId,
        Long deviceId,
        GpsCoordinate position,
        GpsCoordinate previous,
        GpsCoordinate previousRaw,
        MovementState from,
        MovementState to,
        boolean trusted,
        boolean continuous,
        Instant previousAt,
        Instant recordedAt,
        String source,
        java.math.BigDecimal accuracy,
        Integer stepNumber) {

    /** Backward-compatible constructor: no raw previous fix / accuracy / steps. */
    public FenceAlertContext(Livestock livestock, Long farmId, Long deviceId,
                             GpsCoordinate position, GpsCoordinate previous,
                             MovementState from, MovementState to, boolean trusted,
                             boolean continuous, Instant previousAt, Instant recordedAt,
                             String source) {
        this(livestock, farmId, deviceId, position, previous, null,
                from, to, trusted, continuous, previousAt, recordedAt, source, null, null);
    }

    /** Backward-compatible constructor: raw previous fix and accuracy, no steps. */
    public FenceAlertContext(Livestock livestock, Long farmId, Long deviceId,
                             GpsCoordinate position, GpsCoordinate previous,
                             GpsCoordinate previousRaw,
                             MovementState from, MovementState to, boolean trusted,
                             boolean continuous, Instant previousAt, Instant recordedAt,
                             String source, java.math.BigDecimal accuracy) {
        this(livestock, farmId, deviceId, position, previous, previousRaw,
                from, to, trusted, continuous, previousAt, recordedAt, source, accuracy, null);
    }

    public boolean hasPrevious() {
        return previous != null;
    }

    /** Real fix interval; null when either timestamp is missing. */
    public Duration elapsed() {
        if (previousAt == null || recordedAt == null) {
            return null;
        }
        return Duration.between(previousAt, recordedAt);
    }
}
