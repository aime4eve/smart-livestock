package com.smartlivestock.iot.application;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Issue #121: telemetry ingestion-layer defense against devices whose clock
 * runs ahead of real time. A frame stamped more than {@link #FUTURE_TOLERANCE}
 * into the future cannot be trusted: it would poison gps_logs, the credible
 * position projection and every time-window query built on top of them.
 * <p>
 * The service tracks two counters per device (in-memory on purpose — losing
 * them on restart only delays the next alert, it never loses telemetry data):
 * <ul>
 *   <li>a cumulative rejection count since process start (issue #121 "按设备
 *       累计拒绝计数"), surfaced for diagnostics;</li>
 *   <li>a sliding window of rejection instants — when at least
 *       {@link #ALERT_THRESHOLD} rejections land inside
 *       {@link #ALERT_WINDOW}, the caller raises DEVICE_CLOCK_ABNORMAL.</li>
 * </ul>
 * The pre-existing stale-skip semantics (out-of-order fixes) are untouched:
 * only frames stamped in the FUTURE beyond the tolerance are rejected here.
 */
@Component
public class DeviceClockDefenseService {

    /** How far ahead of real time a report stamp may hold a drifting clock. */
    public static final Duration FUTURE_TOLERANCE = Duration.ofMinutes(5);

    /** Sliding window for the abnormal-clock alert. */
    public static final Duration ALERT_WINDOW = Duration.ofMinutes(5);

    /** Rejections inside the window that trigger DEVICE_CLOCK_ABNORMAL. */
    public static final int ALERT_THRESHOLD = 3;

    private final Map<Long, AtomicLong> cumulativeRejections = new ConcurrentHashMap<>();
    private final Map<Long, Deque<Instant>> recentRejections = new ConcurrentHashMap<>();
    /** Task 4 (spec §2.3): consecutive normal-stamped frames per device. */
    private final Map<Long, AtomicInteger> consecutiveNormalFrames = new ConcurrentHashMap<>();

    /** True when the frame is stamped beyond the future tolerance. */
    public boolean isFutureStamped(Instant recordedAt) {
        return recordedAt.isAfter(Instant.now().plus(FUTURE_TOLERANCE));
    }

    /**
     * Task 4 (spec §2.3): record one frame whose stamp is inside the
     * tolerance and return the running count of consecutive normal frames.
     * The caller treats reaching {@code 3} as "clock recovered" and acts on
     * that frame only — the count keeps growing past 3 without re-triggering
     * the recovery query. In-memory like the rejection counters: a restart
     * merely delays the recovery by up to 3 frames.
     */
    public int recordNormalFrame(Long deviceId) {
        return consecutiveNormalFrames
                .computeIfAbsent(deviceId, k -> new AtomicInteger())
                .incrementAndGet();
    }

    /**
     * Record one rejected frame for the device. Returns the number of
     * rejections inside the current {@link #ALERT_WINDOW}; the caller alerts
     * when this reaches {@link #ALERT_THRESHOLD}. A rejected future-stamped
     * frame also resets the consecutive-normal count (spec §2.3: the clock
     * recovery streak restarts from zero).
     */
    public long recordRejection(Long deviceId) {
        AtomicInteger streak = consecutiveNormalFrames.remove(deviceId);
        if (streak != null) {
            streak.set(0);
        }

        long total = cumulativeRejections
                .computeIfAbsent(deviceId, k -> new AtomicLong())
                .incrementAndGet();

        Deque<Instant> window = recentRejections
                .computeIfAbsent(deviceId, k -> new ConcurrentLinkedDeque<>());
        Instant now = Instant.now();
        window.addLast(now);
        Instant cutoff = now.minus(ALERT_WINDOW);
        while (!window.isEmpty() && window.peekFirst().isBefore(cutoff)) {
            window.pollFirst();
        }
        return window.size();
    }

    /** Cumulative rejection count for the device since process start. */
    public long cumulativeRejections(Long deviceId) {
        AtomicLong counter = cumulativeRejections.get(deviceId);
        return counter != null ? counter.get() : 0L;
    }
}
