package com.smartlivestock.ranch.domain.port.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Ranch-side read-only projection of one gps_logs row for the issue #140
 * location evidence (a trusted fix inside the fence before a zone-exit
 * alert may open). {@code accuracyM} is null when the source row carries
 * no accuracy.
 */
public record GpsFixSample(
        BigDecimal lat,
        BigDecimal lng,
        Double accuracyM,
        BigDecimal hdop,
        Integer satelliteCount,
        Instant recordedAt
) {
}
