package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.ReadinessDeviceInfo;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.shared.common.MessageResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Five readiness checks for a fence-validation session (spec §6.2).
 *
 * <p>Three checks are hard gates and block the start: GEOMETRY, AREA and
 * FENCE_INDEPENDENCE. DEVICE_ONLINE and GPS_ACCURACY are soft: a failure
 * keeps the session startable but flags it as forced.</p>
 *
 * <p>All geometric work happens in a local equirectangular metric projection
 * around the fence, matching {@link FenceAreaCalculator} and
 * {@link BufferPolygonCalculator}; the persisted coordinates stay WGS-84.</p>
 *
 * <p>User-facing names and details are resolved through {@link MessageResolver}
 * (AGENTS.md §4.1) in the request locale. The {@code key} and the measured
 * {@code value} summary stay locale-independent so that clients can map them.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FenceValidationReadinessChecker {

    static final double MIN_AREA_HECTARES = 2.0;
    static final double MIN_INDEPENDENCE_METERS = 50.0;
    static final double INDEPENDENCE_BUFFER_FACTOR = 1.5;
    static final int MIN_GPS_SAMPLES = 30;
    static final double GPS_ACCURACY_LIMIT_METERS = 15.0;
    static final Duration DEVICE_ONLINE_FRESHNESS = Duration.ofMinutes(10);
    static final Duration GPS_SAMPLE_WINDOW = Duration.ofHours(24);

    private static final double METERS_PER_DEGREE_LAT = 111320.0;

    private static final String ITEM_NAME_PREFIX = "fenceValidation.readiness.item.";
    private static final String DETAIL_PREFIX = "fenceValidation.readiness.";

    private final FenceRepository fenceRepository;
    private final IoTQueryPort iotQueryPort;
    private final MessageResolver messageResolver;

    public ReadinessCheckResult check(Fence fence, List<Long> participantLivestockIds) {
        return check(fence, participantLivestockIds, Instant.now());
    }

    /** Testable variant with an explicit reference instant. */
    public ReadinessCheckResult check(
            Fence fence, List<Long> participantLivestockIds, Instant now) {
        Objects.requireNonNull(fence, "fence must not be null");
        List<Long> participants = participantLivestockIds == null
                ? List.of() : participantLivestockIds;

        List<ReadinessCheckResult.Item> items = new ArrayList<>();
        items.add(checkGeometry(fence));
        items.add(checkArea(fence));
        items.add(checkIndependence(fence));

        List<ReadinessDeviceInfo> devices =
                iotQueryPort.findReadinessDevicesByLivestockIds(participants);
        items.add(checkDeviceOnline(participants, devices, now));

        List<BigDecimal> accuracies = iotQueryPort.findGpsAccuraciesByLivestockIds(
                participants, now.minus(GPS_SAMPLE_WINDOW), now);
        GpsAccuracy gps = evaluateGpsAccuracy(accuracies);
        items.add(checkGpsAccuracy(gps));

        boolean blocked = items.stream().anyMatch(i -> i.blocking() && !i.passed());
        boolean softFailed = items.stream().anyMatch(i -> !i.blocking() && !i.passed());
        boolean allPassed = items.stream().allMatch(ReadinessCheckResult.Item::passed);
        return new ReadinessCheckResult(
                allPassed, blocked, !blocked && softFailed, now, items, gps.medianMeters());
    }

    // ── GEOMETRY (hard) ──────────────────────────────────────────────────────

    private ReadinessCheckResult.Item checkGeometry(Fence fence) {
        List<GpsCoordinate> raw = fence.getVertices();
        if (raw == null || raw.size() < 3) {
            return item("GEOMETRY", false, true,
                    "vertices=" + (raw == null ? 0 : raw.size()),
                    detail("geometry.tooFewVertices"));
        }
        boolean explicitClosure = raw.size() > 3
                && sameCoordinate(raw.get(0), raw.get(raw.size() - 1));
        List<GpsCoordinate> ring = explicitClosure
                ? raw.subList(0, raw.size() - 1) : raw;
        if (ring.size() < 3) {
            return item("GEOMETRY", false, true,
                    "vertices=" + ring.size(), detail("geometry.tooFewAfterClosure"));
        }

        boolean inWgs84 = ring.stream().allMatch(FenceValidationReadinessChecker::isWgs84);
        if (!inWgs84) {
            return item("GEOMETRY", false, true,
                    "crs=invalid", detail("geometry.outOfWgs84"));
        }

        GeometryFactory gf = new GeometryFactory(new PrecisionModel(), 4326);
        Coordinate[] coords = new Coordinate[ring.size() + 1];
        for (int i = 0; i < ring.size(); i++) {
            coords[i] = new Coordinate(
                    ring.get(i).longitude().doubleValue(),
                    ring.get(i).latitude().doubleValue());
        }
        coords[ring.size()] = coords[0];
        LinearRing jtsRing = gf.createLinearRing(coords);
        Polygon polygon = gf.createPolygon(jtsRing);
        boolean simple = jtsRing.isSimple();
        boolean valid = simple && polygon.isValid() && polygon.getArea() > 0;
        String value = "vertices=" + ring.size()
                + ", areaHectares=" + round(FenceAreaCalculator.areaHectares(ring))
                + ", closed=" + (explicitClosure ? "explicit" : "implicit")
                + ", simple=" + simple
                + ", crs=WGS-84";
        if (!valid) {
            return item("GEOMETRY", false, true, value, detail("geometry.selfIntersecting"));
        }
        return item("GEOMETRY", true, true, value,
                detail(explicitClosure ? "geometry.validExplicit" : "geometry.validImplicit"));
    }

    private static boolean isWgs84(GpsCoordinate p) {
        if (p == null || p.latitude() == null || p.longitude() == null) {
            return false;
        }
        double lat = p.latitude().doubleValue();
        double lng = p.longitude().doubleValue();
        return lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180;
    }

    // ── AREA (hard) ──────────────────────────────────────────────────────────

    private ReadinessCheckResult.Item checkArea(Fence fence) {
        List<GpsCoordinate> ring = fence.getVertices();
        if (ring == null || ring.size() < 3
                || ring.stream().anyMatch(p -> p == null
                        || p.latitude() == null || p.longitude() == null)) {
            return item("AREA", false, true,
                    "0 ha (min " + round(MIN_AREA_HECTARES) + ")",
                    detail("area.invalidGeometry"));
        }
        double hectares = FenceAreaCalculator.areaHectares(ring);
        boolean passed = hectares >= MIN_AREA_HECTARES;
        String value = round(hectares) + " ha (min " + round(MIN_AREA_HECTARES) + ")";
        return item("AREA", passed, true, value,
                passed ? detail("area.passed")
                        : detail("area.tooSmall", threshold(MIN_AREA_HECTARES)));
    }

    // ── FENCE_INDEPENDENCE (hard) ────────────────────────────────────────────

    private ReadinessCheckResult.Item checkIndependence(Fence fence) {
        double threshold = Math.max(
                MIN_INDEPENDENCE_METERS,
                fence.getBufferDistance() * INDEPENDENCE_BUFFER_FACTOR);
        if (fence.getFarmId() == null || fence.getId() == null) {
            return item("FENCE_INDEPENDENCE", true, true,
                    "minDistance=n/a, threshold=" + round(threshold) + "m",
                    detail("independence.unsaved"));
        }
        List<GpsCoordinate> targetRing = fence.getVertices();
        if (targetRing == null || targetRing.size() < 3
                || targetRing.stream().anyMatch(p -> p == null
                        || p.latitude() == null || p.longitude() == null)) {
            return item("FENCE_INDEPENDENCE", false, true,
                    "minDistance=n/a, threshold=" + round(threshold) + "m",
                    detail("independence.invalidGeometry"));
        }

        List<Fence> neighbours = fenceRepository.findByFarmId(fence.getFarmId()).stream()
                .filter(other -> other.isActive())
                .filter(other -> !fence.getId().equals(other.getId()))
                .filter(other -> other.getVertices() != null && other.getVertices().size() >= 3)
                .toList();
        if (neighbours.isEmpty()) {
            return item("FENCE_INDEPENDENCE", true, true,
                    "minDistance=n/a, threshold=" + round(threshold) + "m, compared=0",
                    detail("independence.noNeighbours"));
        }

        Projection projection = new Projection(fence.getVertices());
        Polygon target = projection.polygon(fence.getVertices());
        if (target == null) {
            return item("FENCE_INDEPENDENCE", false, true,
                    "minDistance=n/a", detail("independence.illegalTarget"));
        }
        double minDistance = Double.MAX_VALUE;
        int compared = 0;
        for (Fence other : neighbours) {
            Polygon otherPolygon = projection.polygon(other.getVertices());
            if (otherPolygon == null) {
                continue;
            }
            compared++;
            minDistance = Math.min(minDistance, target.distance(otherPolygon));
        }
        if (compared == 0) {
            return item("FENCE_INDEPENDENCE", true, true,
                    "minDistance=n/a, threshold=" + round(threshold) + "m, compared=0",
                    detail("independence.uncomparable"));
        }
        boolean passed = minDistance >= threshold;
        String value = "minDistance=" + round(minDistance) + "m, threshold="
                + round(threshold) + "m, compared=" + compared;
        return item("FENCE_INDEPENDENCE", passed, true, value,
                passed ? detail("independence.passed")
                        : detail("independence.tooClose"));
    }

    // ── DEVICE_ONLINE (soft) ─────────────────────────────────────────────────

    private ReadinessCheckResult.Item checkDeviceOnline(
            List<Long> participants, List<ReadinessDeviceInfo> devices, Instant now) {
        if (participants.isEmpty()) {
            return item("DEVICE_ONLINE", false, false,
                    "online=0/0", detail("device.noParticipants"));
        }
        Map<Long, List<ReadinessDeviceInfo>> byLivestock = new HashMap<>();
        for (ReadinessDeviceInfo device : devices) {
            byLivestock.computeIfAbsent(device.livestockId(), k -> new ArrayList<>()).add(device);
        }
        Instant freshFrom = now.minus(DEVICE_ONLINE_FRESHNESS);
        List<Long> offline = new ArrayList<>();
        for (Long livestockId : participants) {
            List<ReadinessDeviceInfo> bound =
                    byLivestock.getOrDefault(livestockId, List.of());
            boolean anyOnline = bound.stream().anyMatch(d -> isDeviceOnline(d, freshFrom));
            if (!anyOnline) {
                offline.add(livestockId);
            }
        }
        int online = participants.size() - offline.size();
        boolean passed = offline.isEmpty();
        String value = "online=" + online + "/" + participants.size()
                + (offline.isEmpty() ? "" : ", offlineLivestock=" + offline);
        return item("DEVICE_ONLINE", passed, false, value,
                passed ? detail("device.allOnline")
                        : detail("device.someOffline"));
    }

    private static boolean isDeviceOnline(ReadinessDeviceInfo device, Instant freshFrom) {
        if (!"ACTIVE".equals(device.deviceStatus())) {
            return false;
        }
        if ("online".equalsIgnoreCase(device.runtimeStatus())) {
            return true;
        }
        return device.lastOnlineAt() != null && !device.lastOnlineAt().isBefore(freshFrom);
    }

    // ── GPS_ACCURACY (soft) ──────────────────────────────────────────────────

    private GpsAccuracy evaluateGpsAccuracy(List<BigDecimal> accuracies) {
        if (accuracies == null || accuracies.isEmpty()) {
            return new GpsAccuracy(List.of());
        }
        List<Double> sorted = accuracies.stream()
                .filter(Objects::nonNull)
                .map(BigDecimal::doubleValue)
                .sorted(Comparator.naturalOrder())
                .toList();
        return new GpsAccuracy(sorted);
    }

    private ReadinessCheckResult.Item checkGpsAccuracy(GpsAccuracy gps) {
        List<Double> samples = gps.samples();
        if (samples.size() < MIN_GPS_SAMPLES) {
            return item("GPS_ACCURACY", false, false,
                    "samples=" + samples.size() + ", median=" + formatNullable(gps.medianMeters()),
                    detail("gps.insufficientSamples", MIN_GPS_SAMPLES));
        }
        double median = gps.medianMeters();
        boolean passed = median <= GPS_ACCURACY_LIMIT_METERS;
        String value = "samples=" + samples.size() + ", median=" + round(median) + "m";
        return item("GPS_ACCURACY", passed, false, value,
                passed ? detail("gps.passed")
                        : detail("gps.poor", threshold(GPS_ACCURACY_LIMIT_METERS)));
    }

    private record GpsAccuracy(List<Double> samples) {
        Double medianMeters() {
            if (samples.isEmpty()) {
                return null;
            }
            int n = samples.size();
            if (n % 2 == 1) {
                return samples.get(n / 2);
            }
            return (samples.get(n / 2 - 1) + samples.get(n / 2)) / 2.0;
        }
    }

    // ── Geometry helpers ─────────────────────────────────────────────────────

    /** Local equirectangular projection anchored at the target fence. */
    private static final class Projection {
        private final double originLat;
        private final double originLng;
        private final double metersPerDegreeLng;
        private final GeometryFactory factory = new GeometryFactory(new PrecisionModel(), 0);

        private Projection(List<GpsCoordinate> ring) {
            this.originLat = ring.get(0).latitude().doubleValue();
            this.originLng = ring.get(0).longitude().doubleValue();
            this.metersPerDegreeLng =
                    METERS_PER_DEGREE_LAT * Math.cos(Math.toRadians(originLat));
        }

        /** Null when the ring cannot form a polygon. */
        private Polygon polygon(List<GpsCoordinate> ring) {
            if (ring == null || ring.size() < 3) {
                return null;
            }
            List<GpsCoordinate> effective = ring;
            if (ring.size() > 3 && sameCoordinate(ring.get(0), ring.get(ring.size() - 1))) {
                effective = ring.subList(0, ring.size() - 1);
            }
            if (effective.size() < 3) {
                return null;
            }
            Coordinate[] coords = new Coordinate[effective.size() + 1];
            for (int i = 0; i < effective.size(); i++) {
                GpsCoordinate p = effective.get(i);
                coords[i] = new Coordinate(
                        (p.longitude().doubleValue() - originLng) * metersPerDegreeLng,
                        (p.latitude().doubleValue() - originLat) * METERS_PER_DEGREE_LAT);
            }
            coords[effective.size()] = coords[0];
            try {
                return factory.createPolygon(factory.createLinearRing(coords));
            } catch (RuntimeException e) {
                log.debug("Skipping invalid fence ring: {}", e.getMessage());
                return null;
            }
        }
    }

    private static boolean sameCoordinate(GpsCoordinate a, GpsCoordinate b) {
        if (a == null || b == null || a.latitude() == null || b.latitude() == null
                || a.longitude() == null || b.longitude() == null) {
            return false;
        }
        return a.latitude().compareTo(b.latitude()) == 0
                && a.longitude().compareTo(b.longitude()) == 0;
    }

    private ReadinessCheckResult.Item item(
            String key, boolean passed, boolean blocking, String value, String detail) {
        return new ReadinessCheckResult.Item(
                key, message(ITEM_NAME_PREFIX + key), passed, blocking, value, detail);
    }

    /** Resolve a detail template under {@code fenceValidation.readiness.}. */
    private String detail(String suffix, Object... args) {
        return message(DETAIL_PREFIX + suffix, args);
    }

    private String message(String key, Object... args) {
        return messageResolver.resolve(
                key,
                args == null || args.length == 0 ? null : args,
                LocaleContextHolder.getLocale());
    }

    private static String formatNullable(Double value) {
        return value == null ? "n/a" : round(value) + "m";
    }

    /** Render a threshold without a trailing ".0" for whole numbers. */
    private static String threshold(double value) {
        double rounded = round(value);
        return rounded == Math.rint(rounded)
                ? String.valueOf((long) rounded)
                : String.valueOf(rounded);
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
