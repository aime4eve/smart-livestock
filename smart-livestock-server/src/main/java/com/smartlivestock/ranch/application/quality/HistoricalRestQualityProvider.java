package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.shared.domain.MovementPhysics;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Issue #78 D5-1: transitional device GPS error E from historical rest
 * windows. A window qualifies when it is classified rest (query filter),
 * motion stays at or below {@code rest_max_motion} (default 0.15 g, N19),
 * the step counter does not advance and the GPS scatter p95 stays under the
 * loose 100 m ceiling. E is the robust percentile of the qualifying windows'
 * scatter p95. No qualifying window → null so {@link AutoDeviceQualityProvider}
 * falls back to DEFAULT/UNCALIBRATED (spec §4.6 R6).
 *
 * <p>The 2 h window, 5-frame minimum and the 0.15 g default are the spec's
 * proposed values; the real calibration script lives outside this repository,
 * so these defaults are documented here instead of pretending to be calibrated
 * (N19).</p>
 */
@Component
@RequiredArgsConstructor
public class HistoricalRestQualityProvider implements DeviceQualityProvider {

    public static final String SOURCE = "HISTORICAL_REST";
    static final Duration LOOKBACK = Duration.ofDays(30);
    static final Duration WINDOW = Duration.ofHours(2);
    static final int MIN_FRAMES_PER_WINDOW = 5;
    static final double MAX_WINDOW_SPREAD_M = 100.0;
    static final double MAX_MOTION_G = 0.15;
    static final double WINDOW_PERCENTILE = 0.95;
    static final double DEVICE_PERCENTILE = 0.95;

    private final DeviceSignalPort deviceSignalPort;

    @Override
    public String source() {
        return SOURCE;
    }

    @Override
    public QualityEstimate estimate(Long deviceId) {
        if (deviceId == null) {
            return null;
        }
        Instant now = Instant.now();
        List<DeviceSignalPort.RestFrame> frames = deviceSignalPort.findRestFrames(
                deviceId, now.minus(LOOKBACK), now, BigDecimal.valueOf(MAX_MOTION_G));
        if (frames.isEmpty()) {
            return null;
        }

        Map<Long, List<DeviceSignalPort.RestFrame>> windows = new HashMap<>();
        for (DeviceSignalPort.RestFrame frame : frames) {
            long bucket = frame.reportTime().getEpochSecond() / WINDOW.getSeconds();
            windows.computeIfAbsent(bucket, key -> new ArrayList<>()).add(frame);
        }

        List<Double> windowSpreads = new ArrayList<>();
        int qualifyingFrames = 0;
        for (List<DeviceSignalPort.RestFrame> window : windows.values()) {
            if (window.size() < MIN_FRAMES_PER_WINDOW || !stepUnchanged(window)) {
                continue;
            }
            Double spread = scatterP95(window);
            if (spread == null || spread > MAX_WINDOW_SPREAD_M) {
                continue;
            }
            windowSpreads.add(spread);
            qualifyingFrames += window.size();
        }
        if (windowSpreads.isEmpty()) {
            return null;
        }

        double eP95 = percentile(windowSpreads, DEVICE_PERCENTILE);
        double eP50 = percentile(windowSpreads, 0.5);
        String confidence = confidence(frames.size(), qualifyingFrames);
        return new QualityEstimate(
                BigDecimal.valueOf(eP95).setScale(2, RoundingMode.HALF_UP),
                confidence,
                SOURCE,
                frames.size(),
                now,
                BigDecimal.valueOf(eP50).setScale(2, RoundingMode.HALF_UP),
                qualifyingFrames);
    }

    /** Backend-generated windows eligible for stationary confirmation (P5-T2). */
    public record StationaryWindow(
            Instant windowStart,
            Instant windowEnd,
            int frameCount,
            double spreadP95M
    ) {}

    public List<StationaryWindow> candidates(Long deviceId, Instant now) {
        if (deviceId == null) {
            return List.of();
        }
        List<DeviceSignalPort.RestFrame> frames = deviceSignalPort.findRestFrames(
                deviceId, now.minus(LOOKBACK), now, BigDecimal.valueOf(MAX_MOTION_G));
        if (frames.isEmpty()) {
            return List.of();
        }
        Map<Long, List<DeviceSignalPort.RestFrame>> windows = new HashMap<>();
        for (DeviceSignalPort.RestFrame frame : frames) {
            long bucket = frame.reportTime().getEpochSecond() / WINDOW.getSeconds();
            windows.computeIfAbsent(bucket, key -> new ArrayList<>()).add(frame);
        }
        List<StationaryWindow> result = new ArrayList<>();
        for (Map.Entry<Long, List<DeviceSignalPort.RestFrame>> entry : windows.entrySet()) {
            List<DeviceSignalPort.RestFrame> window = entry.getValue();
            if (window.size() < MIN_FRAMES_PER_WINDOW || !stepUnchanged(window)) {
                continue;
            }
            Double spread = scatterP95(window);
            if (spread == null || spread > MAX_WINDOW_SPREAD_M) {
                continue;
            }
            Instant start = Instant.ofEpochSecond(entry.getKey() * WINDOW.getSeconds());
            result.add(new StationaryWindow(
                    start, start.plus(WINDOW), window.size(), spread));
        }
        result.sort(java.util.Comparator.comparing(StationaryWindow::windowStart));
        return result;
    }

    private static boolean stepUnchanged(List<DeviceSignalPort.RestFrame> window) {
        Integer reference = null;
        for (DeviceSignalPort.RestFrame frame : window) {
            Integer step = frame.stepNumber();
            if (step == null) {
                continue;
            }
            if (reference == null) {
                reference = step;
            } else if (!Objects.equals(reference, step)) {
                return false;
            }
        }
        return true;
    }

    /** P95 of the distances from the window median centre; null on bad data. */
    private static Double scatterP95(List<DeviceSignalPort.RestFrame> window) {
        List<Double> lats = new ArrayList<>();
        List<Double> lngs = new ArrayList<>();
        for (DeviceSignalPort.RestFrame frame : window) {
            if (frame.latitude() == null || frame.longitude() == null) {
                return null;
            }
            lats.add(frame.latitude().doubleValue());
            lngs.add(frame.longitude().doubleValue());
        }
        double centerLat = median(lats);
        double centerLng = median(lngs);
        List<Double> distances = new ArrayList<>(window.size());
        for (DeviceSignalPort.RestFrame frame : window) {
            distances.add(MovementPhysics.haversineMeters(
                    frame.latitude().doubleValue(), frame.longitude().doubleValue(),
                    centerLat, centerLng));
        }
        return percentile(distances, WINDOW_PERCENTILE);
    }

    private static double median(List<Double> values) {
        List<Double> sorted = new ArrayList<>(values);
        java.util.Collections.sort(sorted);
        int size = sorted.size();
        if (size % 2 == 1) {
            return sorted.get(size / 2);
        }
        return (sorted.get(size / 2 - 1) + sorted.get(size / 2)) / 2.0;
    }

    /** Nearest-rank percentile; callers only pass non-empty lists. */
    static double percentile(List<Double> values, double percentile) {
        List<Double> sorted = new ArrayList<>(values);
        java.util.Collections.sort(sorted);
        int rank = (int) Math.ceil(percentile * sorted.size());
        int index = Math.min(Math.max(rank - 1, 0), sorted.size() - 1);
        return sorted.get(index);
    }

    private static String confidence(int sampleCount, int restSampleCount) {
        if (sampleCount >= 100 && restSampleCount >= 30) {
            return "HIGH";
        }
        if (sampleCount >= 50 && restSampleCount >= 15) {
            return "MEDIUM";
        }
        return "LOW";
    }
}
