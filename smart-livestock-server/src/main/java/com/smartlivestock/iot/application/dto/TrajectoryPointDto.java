package com.smartlivestock.iot.application.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * GPS log point enriched with the query-time trusted-trajectory verdict
 * (GitLab issue #29). Additive fields only ({@code trusted} +
 * {@code untrustedReason}) on top of {@link GpsLogDto}: existing consumers
 * that ignore them keep working unchanged.
 *
 * <p>{@code trusted} is a display-quality verdict, never a data change — the
 * raw frame stays untouched in gps_logs (NIX-220).
 */
public record TrajectoryPointDto(
        Long id,
        Long deviceId,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal accuracy,
        Instant recordedAt,
        boolean trusted,
        String untrustedReason) {

    public static TrajectoryPointDto trusted(GpsLogDto log) {
        return of(log, true, null);
    }

    public static TrajectoryPointDto flagged(GpsLogDto log, String reason) {
        return of(log, false, reason);
    }

    private static TrajectoryPointDto of(GpsLogDto log, boolean trusted, String reason) {
        return new TrajectoryPointDto(log.id(), log.deviceId(), log.latitude(), log.longitude(),
                log.accuracy(), log.recordedAt(), trusted, reason);
    }
}
