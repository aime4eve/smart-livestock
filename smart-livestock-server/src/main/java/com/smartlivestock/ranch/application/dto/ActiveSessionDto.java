package com.smartlivestock.ranch.application.dto;

/**
 * Active session summary for the app home banner (spec §5.3 GET /active).
 *
 * @param controlledRounds  valid controlled EXIT rounds so far
 * @param gpsAccuracyLabel  localized good / fair / poor / unknown label
 *                          ({@code fenceValidation.gpsAccuracy.*})
 */
public record ActiveSessionDto(
        Long sessionId,
        Long siteFenceId,
        String siteFenceName,
        String status,
        long controlledRounds,
        int minControlledEvents,
        String gpsAccuracyLabel,
        boolean forced
) {
}
