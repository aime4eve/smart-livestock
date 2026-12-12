package com.smartlivestock.ranch.application.dto;

import java.time.Instant;

/** P5-T2: one backend-generated stationary candidate window. */
public record StationaryCandidateDto(
        Long deviceId,
        Long livestockId,
        String deviceCode,
        Instant windowStart,
        Instant windowEnd,
        int frameCount,
        double spreadP95M
) {
}
