package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.port.dto.TrackDraftPoint;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WindowedMotionClassifierTest {

    private static final Instant NOW = Instant.parse("2026-12-15T06:00:00Z");
    private static final double BASE_LAT = 28.2467;
    private static final double BASE_LNG = 112.8510;

    private static TrackDraftPoint point(Instant at, double lat, double lng) {
        return new TrackDraftPoint(BigDecimal.valueOf(lat), BigDecimal.valueOf(lng), null, at);
    }

    private static List<TrackDraftPoint> staticSeries(int hours, Duration step) {
        List<TrackDraftPoint> points = new ArrayList<>();
        Instant start = NOW.minus(Duration.ofHours(hours));
        int i = 0;
        for (Instant at = start; at.isBefore(NOW); at = at.plus(step)) {
            double jitter = Math.sin(i++ / 3.0) * 0.0001;
            points.add(point(at, BASE_LAT + jitter, BASE_LNG - jitter));
        }
        return points;
    }

    @Test
    void stationaryJitter_isStationary() {
        List<TrackDraftPoint> points = staticSeries(24, Duration.ofMinutes(10));

        WindowedMotionClassifier.Result result =
                WindowedMotionClassifier.classify(points, NOW);

        assertEquals(WindowedMotionClassifier.State.STATIONARY, result.state());
    }

    @Test
    void oneHundredMetreSingleSpike_isUnknownNotMoving() {
        List<TrackDraftPoint> points = staticSeries(24, Duration.ofMinutes(10));
        points.add(point(NOW, BASE_LAT + 0.0010, BASE_LNG)); // +111 m single frame

        WindowedMotionClassifier.Result result =
                WindowedMotionClassifier.classify(points, NOW);

        // The median stays put, but the current fix did not: this is noise /
        // unresolved, never a confirmed movement.
        assertEquals(WindowedMotionClassifier.State.UNKNOWN, result.state());
    }

    @Test
    void sustainedTwoHundredMetreShift_isMoving() {
        List<TrackDraftPoint> points = new ArrayList<>();
        Instant start = NOW.minus(Duration.ofHours(24));
        for (Instant at = start; at.isBefore(NOW); at = at.plus(Duration.ofMinutes(10))) {
            double lat = at.isBefore(NOW.minus(Duration.ofHours(2)))
                    ? BASE_LAT
                    : BASE_LAT + 0.0020; // ~222 m north
            points.add(point(at, lat, BASE_LNG));
        }

        WindowedMotionClassifier.Result result =
                WindowedMotionClassifier.classify(points, NOW);

        assertEquals(WindowedMotionClassifier.State.MOVING, result.state());
    }

    @Test
    void shortBurstShorterThanPersistence_isNotYetMoving() {
        List<TrackDraftPoint> points = new ArrayList<>();
        Instant start = NOW.minus(Duration.ofHours(24));
        for (Instant at = start; at.isBefore(NOW); at = at.plus(Duration.ofMinutes(10))) {
            double lat = at.isBefore(NOW.minus(Duration.ofMinutes(10)))
                    ? BASE_LAT
                    : BASE_LAT + 0.0020;
            points.add(point(at, lat, BASE_LNG));
        }

        WindowedMotionClassifier.Result result =
                WindowedMotionClassifier.classify(points, NOW);

        assertEquals(WindowedMotionClassifier.State.UNKNOWN, result.state());
    }

    @Test
    void insufficientLongWindow_isUnknown() {
        List<TrackDraftPoint> points = List.of(
                point(NOW.minus(Duration.ofMinutes(30)), BASE_LAT, BASE_LNG),
                point(NOW.minus(Duration.ofMinutes(20)), BASE_LAT, BASE_LNG),
                point(NOW.minus(Duration.ofMinutes(10)), BASE_LAT, BASE_LNG),
                point(NOW, BASE_LAT, BASE_LNG));

        WindowedMotionClassifier.Result result =
                WindowedMotionClassifier.classify(points, NOW);

        assertEquals(WindowedMotionClassifier.State.UNKNOWN, result.state());
    }

    @Test
    void emptyOrNull_isUnknown() {
        assertEquals(WindowedMotionClassifier.State.UNKNOWN,
                WindowedMotionClassifier.classify(null, NOW).state());
        assertEquals(WindowedMotionClassifier.State.UNKNOWN,
                WindowedMotionClassifier.classify(List.of(), NOW).state());
    }
}
