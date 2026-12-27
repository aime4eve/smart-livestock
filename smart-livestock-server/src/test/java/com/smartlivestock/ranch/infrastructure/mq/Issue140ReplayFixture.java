package com.smartlivestock.ranch.infrastructure.mq;

import com.smartlivestock.ranch.domain.model.GpsCoordinate;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Issue #140 replay fixture: the 7-day GPS export of the incident device
 * (livestock 666, device 307) served from
 * {@code /fixtures/issue140/device-307-gps-7d.csv}, plus the two substitute
 * fence contours of the verification campaign.
 *
 * <p>Coordinates come from a real device export, thinned to a representative
 * cadence, and are shifted by one fixed offset (latitude +0.3, longitude
 * +0.4) per the same convention as the issue #23 replay fixture
 * ({@code GpsLogEventConsumerRealDataReplayTest}): every containment and
 * distance is preserved, the real paddock location is not disclosed.</p>
 *
 * <p>Contour semantics ({@code incident = 1} marks the 12 frames of the
 * 2026-12-17 incident, {@code incident = 0} the thinned 7-day history):</p>
 * <ul>
 *   <li>{@link #controlContour()} — the CONTROL rectangle drawn around the
 *       animal's resting cluster. The history frames sit inside it (two
 *       documented pre-incident outliers aside: the 2026-12-15 drift frame
 *       far outside and the shallow 2026-12-16 02:49 excursion inside the
 *       buffer band), incident frames 1-7, 10 and 11 are inside, frame 8
 *       is ~172 m beyond the edge, frames 9 and 12 are drift points.</li>
 *   <li>{@link #standInContour()} — the STAND_IN rectangle standing in for
 *       fence 22 after it was moved away. No fixture row falls inside it or
 *       its 50 m buffer band (the closest row is ~175 m out), i.e. the
 *       animal never entered the moved contour.</li>
 * </ul>
 */
final class Issue140ReplayFixture {

    private static final String FIXTURE_CSV = "/fixtures/issue140/device-307-gps-7d.csv";

    private Issue140ReplayFixture() {
    }

    /** One CSV row. Null accuracy / hdop / satelliteCount = empty cell. */
    record GpsFix(String lat, String lng, Double accuracy, String source,
                  BigDecimal hdop, Integer satelliteCount, Instant recordedAt,
                  boolean incident) {

        /** The fix latitude at the CSV's full precision. */
        BigDecimal latitude() {
            return new BigDecimal(lat);
        }

        /** The fix longitude at the CSV's full precision. */
        BigDecimal longitude() {
            return new BigDecimal(lng);
        }
    }

    /** All rows in file order (time-ascending). */
    static List<GpsFix> all() {
        try (InputStream in = Issue140ReplayFixture.class.getResourceAsStream(FIXTURE_CSV)) {
            Objects.requireNonNull(in, "fixture missing: " + FIXTURE_CSV);
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8))) {
                return reader.lines()
                        .skip(1) // header
                        .filter(line -> !line.isBlank())
                        .map(Issue140ReplayFixture::parse)
                        .toList();
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read " + FIXTURE_CSV, e);
        }
    }

    /** The 131 pre-incident history frames ({@code incident = 0}). */
    static List<GpsFix> history() {
        return all().stream().filter(fix -> !fix.incident()).toList();
    }

    /** The 12 incident frames of 2026-12-17 ({@code incident = 1}). */
    static List<GpsFix> incidentFrames() {
        return all().stream().filter(GpsFix::incident).toList();
    }

    /**
     * CONTROL: the rectangle drawn around the animal's resting cluster
     * (lat 28.5454-28.54765, lng 113.2501-113.25265, ~250 m x ~250 m).
     */
    static List<GpsCoordinate> controlContour() {
        return rectangle("28.5454", "28.54765", "113.2501", "113.25265");
    }

    /**
     * STAND_IN: the south-west rectangle standing in for the moved-away
     * fence 22 (lat 28.5430-28.5448, lng 113.2480-113.2500). No fixture row
     * reaches inside its buffer band.
     */
    static List<GpsCoordinate> standInContour() {
        return rectangle("28.5430", "28.5448", "113.2480", "113.2500");
    }

    /**
     * The {@code gps-log-updated} payload for one fix — same shape as
     * {@code GpsLogEventConsumerHistoricalReplayTest#fix}: coordinates as
     * strings, quality fields only when the row carries them.
     */
    static String consumerMessage(long deviceId, GpsFix fix) {
        StringBuilder sb = new StringBuilder("{\"deviceId\":").append(deviceId)
                .append(",\"latitude\":\"").append(fix.lat())
                .append("\",\"longitude\":\"").append(fix.lng())
                .append("\",\"recordedAt\":\"").append(fix.recordedAt()).append("\"");
        if (fix.source() != null) {
            sb.append(",\"source\":\"").append(fix.source()).append("\"");
        }
        if (fix.accuracy() != null) {
            sb.append(",\"accuracy\":").append(fix.accuracy());
        }
        if (fix.hdop() != null) {
            sb.append(",\"hdop\":").append(fix.hdop());
        }
        if (fix.satelliteCount() != null) {
            sb.append(",\"satelliteCount\":").append(fix.satelliteCount());
        }
        return sb.append("}").toString();
    }

    /** Four-corner ring, same order as the journey tests' {@code ring()}. */
    private static List<GpsCoordinate> rectangle(String latMin, String latMax,
                                                 String lngMin, String lngMax) {
        return List.of(
                new GpsCoordinate(latMin, lngMin),
                new GpsCoordinate(latMax, lngMin),
                new GpsCoordinate(latMax, lngMax),
                new GpsCoordinate(latMin, lngMax));
    }

    private static GpsFix parse(String line) {
        // recorded_at,lat,lng,accuracy,source,hdop,satellite_count,incident
        String[] cells = line.split(",", -1);
        if (cells.length != 8) {
            throw new IllegalStateException("Malformed fixture row: " + line);
        }
        return new GpsFix(
                cells[1],
                cells[2],
                cells[3].isBlank() ? null : Double.valueOf(cells[3]),
                cells[4],
                cells[5].isBlank() ? null : new BigDecimal(cells[5]),
                cells[6].isBlank() ? null : Integer.valueOf(cells[6]),
                Instant.parse(cells[0]),
                "1".equals(cells[7]));
    }
}
