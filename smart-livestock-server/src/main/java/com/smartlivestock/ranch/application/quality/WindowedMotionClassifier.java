package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.port.dto.TrackDraftPoint;
import com.smartlivestock.shared.domain.MovementPhysics;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Online window-median motion classifier (GPS drift research v2).
 *
 * <p>A single fix cannot tell movement from drift: a stationary device's
 * radial P95 is 10–60 m across the three validated devices. Comparing the
 * median of the last 2 h with the median of the preceding 24 h suppresses
 * that jitter, while a real move shifts the short-window median. MOVING
 * requires the displacement to persist for 20 minutes; STATIONARY is the
 * default when the window medians are within 40 m.</p>
 *
 * <p>This class is pure and side-effect free so it can be replayed against
 * exported frames. It never mutates raw GPS rows.</p>
 */
public final class WindowedMotionClassifier {

    static final Duration SHORT_WINDOW = Duration.ofHours(2);
    static final Duration LONG_WINDOW_START = Duration.ofHours(26);
    static final Duration LONG_WINDOW_END = Duration.ofHours(2);
    static final Duration PERSISTENCE = Duration.ofMinutes(20);
    static final double MOVING_THRESHOLD_METERS = 40.0;
    static final int MIN_SAMPLES = 3;

    private WindowedMotionClassifier() {}

    public enum State {
        UNKNOWN,
        STATIONARY,
        MOVING
    }

    public record Result(
            State state,
            double shortToLongMeters,
            double currentToShortMeters,
            int shortSamples,
            int longSamples
    ) {
        boolean hasEnoughSamples(int minSamples) {
            return shortSamples >= minSamples && longSamples >= minSamples;
        }
    }

    public static Result classify(List<TrackDraftPoint> points, Instant now) {
        return classify(points, now, MOVING_THRESHOLD_METERS, MIN_SAMPLES);
    }

    public static Result classify(List<TrackDraftPoint> points, Instant now,
                                  double thresholdMeters, int minSamples) {
        if (points == null || points.isEmpty() || now == null) {
            return new Result(State.UNKNOWN, Double.NaN, Double.NaN, 0, 0);
        }
        Result current = windowDistance(points, now, minSamples);
        if (!current.hasEnoughSamples(minSamples)) {
            return current;
        }
        if (current.shortToLongMeters() <= thresholdMeters) {
            // A short burst can leave the 2 h median near the baseline while
            // the current fix already left it. Never call that stationary.
            if (current.currentToShortMeters() > thresholdMeters) {
                return new Result(State.UNKNOWN, current.shortToLongMeters(),
                        current.currentToShortMeters(),
                        current.shortSamples(), current.longSamples());
            }
            return new Result(State.STATIONARY, current.shortToLongMeters(),
                    current.currentToShortMeters(),
                    current.shortSamples(), current.longSamples());
        }
        // A displacement above the threshold is only MOVING after 20 min.
        Result earlier = windowDistance(points, now.minus(PERSISTENCE), minSamples);
        if (earlier.hasEnoughSamples(minSamples)
                && earlier.shortToLongMeters() > thresholdMeters) {
            return new Result(State.MOVING, current.shortToLongMeters(),
                    current.currentToShortMeters(),
                    current.shortSamples(), current.longSamples());
        }
        return new Result(State.UNKNOWN, current.shortToLongMeters(),
                current.currentToShortMeters(),
                current.shortSamples(), current.longSamples());
    }

    private static Result windowDistance(List<TrackDraftPoint> points, Instant now,
                                         int minSamples) {
        Instant shortStart = now.minus(SHORT_WINDOW);
        Instant longStart = now.minus(LONG_WINDOW_START);
        Instant longEnd = now.minus(LONG_WINDOW_END);

        List<TrackDraftPoint> shortWindow = new ArrayList<>();
        List<TrackDraftPoint> longWindow = new ArrayList<>();
        TrackDraftPoint current = null;
        for (TrackDraftPoint point : points) {
            if (!isValid(point)) continue;
            Instant at = point.recordedAt();
            if (!at.isAfter(now)) {
                if (!at.isBefore(shortStart)) {
                    shortWindow.add(point);
                    if (current == null || at.isAfter(current.recordedAt())) {
                        current = point;
                    }
                } else if (!at.isBefore(longStart) && at.isBefore(longEnd)) {
                    longWindow.add(point);
                }
            }
        }
        if (shortWindow.size() < minSamples || longWindow.size() < minSamples
                || current == null) {
            return new Result(State.UNKNOWN, Double.NaN, Double.NaN,
                    shortWindow.size(), longWindow.size());
        }

        double[] shortMedian = median(shortWindow);
        double[] longMedian = median(longWindow);
        double distance = MovementPhysics.haversineMeters(
                longMedian[0], longMedian[1], shortMedian[0], shortMedian[1]);
        double currentToShort = MovementPhysics.haversineMeters(
                shortMedian[0], shortMedian[1],
                current.lat().doubleValue(), current.lng().doubleValue());
        return new Result(State.UNKNOWN, distance, currentToShort,
                shortWindow.size(), longWindow.size());
    }

    private static boolean isValid(TrackDraftPoint point) {
        return point != null
                && point.lat() != null && point.lng() != null
                && point.recordedAt() != null
                && point.lat().abs().compareTo(java.math.BigDecimal.valueOf(90)) <= 0
                && point.lng().abs().compareTo(java.math.BigDecimal.valueOf(180)) <= 0
                && !(point.lat().signum() == 0 && point.lng().signum() == 0);
    }

    private static double[] median(List<TrackDraftPoint> points) {
        List<Double> lats = new ArrayList<>(points.size());
        List<Double> lngs = new ArrayList<>(points.size());
        for (TrackDraftPoint point : points) {
            lats.add(point.lat().doubleValue());
            lngs.add(point.lng().doubleValue());
        }
        lats.sort(Comparator.naturalOrder());
        lngs.sort(Comparator.naturalOrder());
        return new double[]{medianValue(lats), medianValue(lngs)};
    }

    private static double medianValue(List<Double> sorted) {
        int size = sorted.size();
        int middle = size / 2;
        return size % 2 == 1
                ? sorted.get(middle)
                : (sorted.get(middle - 1) + sorted.get(middle)) / 2.0;
    }
}
