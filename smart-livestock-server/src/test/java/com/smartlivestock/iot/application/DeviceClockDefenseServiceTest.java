package com.smartlivestock.iot.application;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plan Task 4 (spec §2.3): the consecutive-normal-frame streak that drives
 * the clock recovery. recordNormalFrame counts up monotonically per device;
 * a rejected future stamp resets the streak to zero so the recovery re-counts
 * (the same in-memory, restart-tolerant approach as the rejection counters).
 */
class DeviceClockDefenseServiceTest {

    private final DeviceClockDefenseService service = new DeviceClockDefenseService();

    @Test
    void normalFramesCountUpConsecutively() {
        assertThat(service.recordNormalFrame(1L)).isEqualTo(1);
        assertThat(service.recordNormalFrame(1L)).isEqualTo(2);
        assertThat(service.recordNormalFrame(1L)).isEqualTo(3);
    }

    @Test
    void streaksArePerDevice() {
        service.recordNormalFrame(1L);
        service.recordNormalFrame(1L);
        assertThat(service.recordNormalFrame(2L)).isEqualTo(1);
        assertThat(service.recordNormalFrame(1L)).isEqualTo(3);
    }

    @Test
    void rejectionResetsTheStreakToZero() {
        service.recordNormalFrame(1L);
        service.recordNormalFrame(1L);

        assertThat(service.recordRejection(1L)).isEqualTo(1);

        // The streak restarts from zero: the next normal frame is the FIRST
        // consecutive one again, so a recovery can only fire after a fresh 3.
        assertThat(service.recordNormalFrame(1L)).isEqualTo(1);
    }

    @Test
    void rejectionWithoutPriorStreakIsHarmless() {
        assertThat(service.recordRejection(42L)).isEqualTo(1);
        assertThat(service.recordNormalFrame(42L)).isEqualTo(1);
    }

    @Test
    void futureToleranceIsUnchanged() {
        Instant now = Instant.now();
        assertThat(service.isFutureStamped(now.plusSeconds(60))).isFalse();
        assertThat(service.isFutureStamped(now.plusSeconds(301))).isTrue();
    }
}
