package db.migration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.PrecisionModel;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Java part of the site backfill (issue #78, 2026-12-07).
 *
 * <p>The SQL migration V20261207100200 creates one fallback site per farm and
 * one site per ACTIVE boundary fence, then seeds every fence with the fallback
 * site. This pass uses JTS to move each {@code sub} fence into the smallest
 * ACTIVE boundary site that contains it, and assigns {@code livestock.site_id}
 * from the latest credible GPS fix (or the fallback site when unknown).</p>
 *
 * <p>Idempotent: a sub fence is moved only when it still sits on the fallback
 * site, and livestock are updated only when {@code site_id IS NULL}.</p>
 */
public class V20261207100201__FenceSiteBackfill extends BaseJavaMigration {

    private static final double METERS_PER_DEGREE = 111_320.0;

    private final ObjectMapper mapper = new ObjectMapper();
    private final GeometryFactory factory = new GeometryFactory(new PrecisionModel(), 0);

    @Override
    public void migrate(Context context) throws Exception {
        Connection conn = context.getConnection();
        Map<Long, Long> fallbackSiteByFarm = loadFallbackSites(conn);
        Map<Long, List<Boundary>> boundariesByFarm = loadBoundaries(conn);
        assignSubFences(conn, fallbackSiteByFarm, boundariesByFarm);
        assignLivestock(conn, fallbackSiteByFarm, boundariesByFarm);
    }

    // ── load ─────────────────────────────────────────────────────────────

    private Map<Long, Long> loadFallbackSites(Connection conn) throws Exception {
        Map<Long, Long> out = new HashMap<>();
        // The SQL backfill inserts the fallback site first for each farm.
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT farm_id, MIN(id) AS site_id FROM sites GROUP BY farm_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.put(rs.getLong("farm_id"), rs.getLong("site_id"));
            }
        }
        return out;
    }

    private Map<Long, List<Boundary>> loadBoundaries(Connection conn) throws Exception {
        Map<Long, List<Boundary>> out = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, farm_id, site_id, vertices FROM fences "
                        + "WHERE fence_type = 'boundary' AND status = 'ACTIVE' AND site_id IS NOT NULL");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Polygon polygon = parsePolygon(rs.getString("vertices"));
                if (polygon == null) {
                    continue;
                }
                out.computeIfAbsent(rs.getLong("farm_id"), k -> new ArrayList<>())
                        .add(new Boundary(rs.getLong("site_id"), polygon, polygon.getArea()));
            }
        }
        out.values().forEach(list -> list.sort(Comparator.comparingDouble(Boundary::area)));
        return out;
    }

    // ── sub fences ───────────────────────────────────────────────────────

    private void assignSubFences(Connection conn,
                                 Map<Long, Long> fallbackSiteByFarm,
                                 Map<Long, List<Boundary>> boundariesByFarm) throws Exception {
        List<SubFence> fences = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, farm_id, site_id, vertices FROM fences WHERE fence_type = 'sub'");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Polygon polygon = parsePolygon(rs.getString("vertices"));
                if (polygon == null) {
                    continue;
                }
                fences.add(new SubFence(
                        rs.getLong("id"), rs.getLong("farm_id"),
                        rs.getLong("site_id"), polygon));
            }
        }

        try (PreparedStatement update = conn.prepareStatement(
                "UPDATE fences SET site_id = ? WHERE id = ? AND site_id IS DISTINCT FROM ?")) {
            for (SubFence fence : fences) {
                long fallback = fallbackSiteByFarm.getOrDefault(fence.farmId(), -1L);
                if (fence.currentSiteId() != fallback) {
                    continue; // already moved (or user-assigned): never overwrite
                }
                List<Boundary> candidates = boundariesByFarm.getOrDefault(fence.farmId(), List.of());
                Optional<Boundary> containing = candidates.stream()
                        .filter(b -> contains(b.polygon(), fence.polygon()))
                        .findFirst();
                if (containing.isPresent()) {
                    update.setLong(1, containing.get().siteId());
                    update.setLong(2, fence.id());
                    update.setLong(3, containing.get().siteId());
                    update.addBatch();
                }
            }
            update.executeBatch();
        }
    }

    private static boolean contains(Polygon outer, Polygon inner) {
        return outer.contains(inner.getInteriorPoint()) || outer.contains(inner);
    }

    // ── livestock ────────────────────────────────────────────────────────

    // One latestFix query per animal without a fresh position (N+1). The
    // migration runs once; dev/test volumes are small. On 86/223, measure the
    // upgrade time during the release (P1-T9).
    private void assignLivestock(Connection conn,
                                 Map<Long, Long> fallbackSiteByFarm,
                                 Map<Long, List<Boundary>> boundariesByFarm) throws Exception {
        record Animal(long id, long farmId, BigDecimal lat, BigDecimal lng) {}

        List<Animal> animals = new ArrayList<>();
        Instant sevenDaysAgo = Instant.now().minus(7, ChronoUnit.DAYS);
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, farm_id, last_latitude, last_longitude, last_position_at "
                        + "FROM livestock WHERE site_id IS NULL");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                BigDecimal lat = rs.getBigDecimal("last_latitude");
                BigDecimal lng = rs.getBigDecimal("last_longitude");
                Timestamp at = rs.getTimestamp("last_position_at");
                boolean fresh = at != null && at.toInstant().isAfter(sevenDaysAgo);
                animals.add(new Animal(
                        rs.getLong("id"), rs.getLong("farm_id"),
                        fresh ? lat : null, fresh ? lng : null));
            }
        }

        try (PreparedStatement update = conn.prepareStatement(
                "UPDATE livestock SET site_id = ? WHERE id = ? AND site_id IS NULL")) {
            for (Animal animal : animals) {
                BigDecimal lat = animal.lat();
                BigDecimal lng = animal.lng();
                if (!isValid(lat, lng)) {
                    LatestFix fix = latestFix(conn, animal.id());
                    if (fix != null && fix.at() != null
                            && fix.at().isAfter(Instant.now().minus(30, ChronoUnit.DAYS))) {
                        lat = fix.lat();
                        lng = fix.lng();
                    }
                }
                Long siteId = containingSite(animal.farmId(), lat, lng, boundariesByFarm);
                if (siteId == null) {
                    siteId = fallbackSiteByFarm.get(animal.farmId());
                }
                if (siteId != null) {
                    update.setLong(1, siteId);
                    update.setLong(2, animal.id());
                    update.addBatch();
                }
            }
            update.executeBatch();
        }
    }

    private Long containingSite(long farmId, BigDecimal lat, BigDecimal lng,
                                Map<Long, List<Boundary>> boundariesByFarm) {
        if (!isValid(lat, lng)) {
            return null;
        }
        Point point = projectPoint(lat, lng);
        return boundariesByFarm.getOrDefault(farmId, List.of()).stream()
                .filter(b -> b.polygon().contains(point))
                .findFirst()
                .map(Boundary::siteId)
                .orElse(null);
    }

    private LatestFix latestFix(Connection conn, long livestockId) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT gl.latitude, gl.longitude, gl.recorded_at "
                        + "FROM installations i JOIN gps_logs gl ON gl.device_id = i.device_id "
                        + "WHERE i.livestock_id = ? AND i.removed_at IS NULL "
                        + "AND gl.source <> 'MANUAL_IMPORT' "
                        + "AND gl.latitude <> 0 AND gl.longitude <> 0 "
                        + "ORDER BY gl.recorded_at DESC LIMIT 1")) {
            ps.setLong(1, livestockId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new LatestFix(
                            rs.getBigDecimal("latitude"),
                            rs.getBigDecimal("longitude"),
                            rs.getTimestamp("recorded_at").toInstant());
                }
            }
        }
        return null;
    }

    // ── geometry ─────────────────────────────────────────────────────────

    /**
     * Parses a WGS-84 vertex array into a local metric polygon. A single
     * constant equirectangular scale is used for every fence and point, so
     * containment and relative area ordering are preserved (absolute areas are
     * not used).
     */
    private Polygon parsePolygon(String json) {
        try {
            JsonNode root = mapper.readTree(json);
            if (!root.isArray() || root.size() < 3) {
                return null;
            }
            List<Coordinate> coords = new ArrayList<>(root.size() + 1);
            for (JsonNode node : root) {
                coords.add(toCoordinate(
                        node.path("latitude").asDouble(),
                        node.path("longitude").asDouble()));
            }
            coords.add(coords.get(0));
            LinearRing ring = factory.createLinearRing(coords.toArray(new Coordinate[0]));
            Polygon polygon = factory.createPolygon(ring);
            return polygon.isValid() && polygon.getArea() > 0 ? polygon : null;
        } catch (Exception e) {
            return null;
        }
    }

    private Point projectPoint(BigDecimal lat, BigDecimal lng) {
        return factory.createPoint(toCoordinate(lat.doubleValue(), lng.doubleValue()));
    }

    private static Coordinate toCoordinate(double lat, double lng) {
        return new Coordinate(lng * METERS_PER_DEGREE, lat * METERS_PER_DEGREE);
    }

    private static boolean isValid(BigDecimal lat, BigDecimal lng) {
        return lat != null && lng != null
                && lat.abs().compareTo(BigDecimal.valueOf(90)) <= 0
                && lng.abs().compareTo(BigDecimal.valueOf(180)) <= 0
                && !(lat.signum() == 0 && lng.signum() == 0);
    }

    private record Boundary(long siteId, Polygon polygon, double area) {}

    private record SubFence(long id, long farmId, long currentSiteId, Polygon polygon) {}

    private record LatestFix(BigDecimal lat, BigDecimal lng, Instant at) {}
}
