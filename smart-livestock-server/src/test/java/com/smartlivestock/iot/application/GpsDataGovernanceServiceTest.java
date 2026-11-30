package com.smartlivestock.iot.application;

import com.smartlivestock.iot.domain.repository.GpsQualityFlagRepository;
import com.smartlivestock.iot.domain.model.TelemetrySource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** issue #23: the implausible-movement flag of the NIX-220 governance counters. */
@ExtendWith(MockitoExtension.class)
class GpsDataGovernanceServiceTest {

    @Mock private GpsQualityFlagRepository gpsQualityFlagRepository;
    @InjectMocks private GpsDataGovernanceService service;

    private static final Instant AT = Instant.parse("2026-11-28T09:21:21Z");

    @Test
    void untrustedMove_isCountedOnTheDailyQualityCounter() {
        service.flagUntrustedMove(TelemetrySource.AGENTIC_PLATFORM, 359L, AT, 10.4);

        verify(gpsQualityFlagRepository).increment(
                eq(359L), eq("gps_untrusted_move"), eq(LocalDate.of(2026, 11, 28)), contains("10.4 m/s"));
    }

    @Test
    void syntheticFrames_doNotPolluteQualityMetrics() {
        service.flagUntrustedMove(TelemetrySource.DATAGEN, 359L, AT, 10.4);

        verify(gpsQualityFlagRepository, never()).increment(eq(359L), eq("gps_untrusted_move"), eq(LocalDate.of(2026, 11, 28)), contains("10.4 m/s"));
    }

    @Test
    void aBrokenCounter_neverBreaksIngestion() {
        doThrow(new RuntimeException("db down"))
                .when(gpsQualityFlagRepository).increment(eq(1L), eq("gps_untrusted_move"), eq(LocalDate.of(2026, 11, 28)), contains("8.0 m/s"));

        service.flagUntrustedMove(TelemetrySource.THINGSBOARD, 1L, AT, 8.0);
        // no exception escapes
    }
}
