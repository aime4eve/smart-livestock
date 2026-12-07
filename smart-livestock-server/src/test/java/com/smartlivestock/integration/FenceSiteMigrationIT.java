package com.smartlivestock.integration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Issue #78 migration test. Runs the Flyway chain on a fresh PostgreSQL,
 * stops before the site backfill, inserts the awkward rows (DISABLED fences,
 * a sub outside every boundary, two same-named boundaries, a farm without
 * any boundary), then runs the rest of the chain and asserts the backfill.
 */
@Testcontainers(disabledWithoutDocker = true)
class FenceSiteMigrationIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("smart_livestock_migration")
            // V20260923100000 does ALTER DEFAULT PRIVILEGES FOR ROLE postgres;
            // the container must run as that role, not Testcontainers' default "test".
            .withUsername("postgres")
            .withPassword("postgres");

    @Test
    void backfillAssignsEveryFenceAndLivestock() throws Exception {
        migrate("20261207100100");

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        long farmA;
        long farmB;
        long boundaryA;
        long boundaryA2;
        long disabledBoundary;
        long insideSub;
        long outsideSub;
        long disabledSub;
        long farmBSub;
        long insideAnimal;
        long outsideAnimal;
        long farmBAnimal;
        long fallbackAnimal;

        try (Connection c = connect()) {
            long tenant = insertTenant(c, "T-" + suffix);
            farmA = insertFarm(c, tenant, "Farm-A-" + suffix);
            farmB = insertFarm(c, tenant, "Farm-B-" + suffix);

            boundaryA = insertFence(c, farmA, "Boundary A", "boundary", "ACTIVE",
                    square(28.240, 112.840, 0.010));
            boundaryA2 = insertFence(c, farmA, "Boundary A", "boundary", "ACTIVE",
                    square(28.260, 112.860, 0.010));
            disabledBoundary = insertFence(c, farmA, "Old boundary", "boundary", "DISABLED",
                    square(28.280, 112.880, 0.010));
            insideSub = insertFence(c, farmA, "Inside", "sub", "ACTIVE",
                    square(28.242, 112.842, 0.002));
            outsideSub = insertFence(c, farmA, "Outside", "sub", "ACTIVE",
                    square(28.400, 112.980, 0.002));
            disabledSub = insertFence(c, farmA, "Disabled sub", "sub", "DISABLED",
                    square(28.241, 112.841, 0.002));
            farmBSub = insertFence(c, farmB, "No boundary sub", "sub", "ACTIVE",
                    square(28.100, 112.700, 0.002));

            insideAnimal = insertLivestock(c, farmA, "A-INSIDE-" + suffix, 28.242, 112.842);
            outsideAnimal = insertLivestock(c, farmA, "A-OUTSIDE-" + suffix, 28.400, 112.980);
            farmBAnimal = insertLivestock(c, farmB, "B-ANIMAL-" + suffix, 28.100, 112.700);

            // M1: no fresh livestock position -> the Java backfill must use the
            // latest non-MANUAL_IMPORT gps_log through the active installation.
            fallbackAnimal = insertLivestockWithoutPosition(c, farmA, "A-FALLBACK-" + suffix);
            long device = insertDevice(c, tenant, "DEV-" + suffix);
            insertInstallation(c, device, fallbackAnimal);
            insertGpsLog(c, device, 28.242, 112.842);
        }

        migrate("latest");

        try (Connection c = connect()) {
            assertThat(count(c, "SELECT COUNT(*) FROM fences WHERE site_id IS NULL")).isZero();
            assertThat(count(c, "SELECT COUNT(*) FROM livestock WHERE site_id IS NULL")).isZero();

            Long boundaryASite = siteOfFence(c, boundaryA);
            Long boundaryA2Site = siteOfFence(c, boundaryA2);
            assertThat(boundaryASite).isNotNull();
            assertThat(boundaryA2Site).isNotNull();
            assertThat(boundaryASite).isNotEqualTo(boundaryA2Site);

            assertThat(siteOfFence(c, insideSub)).isEqualTo(boundaryASite);
            assertThat(siteOfFence(c, outsideSub)).isNotEqualTo(boundaryASite);
            assertThat(siteOfFence(c, disabledBoundary)).isNotNull();
            assertThat(siteOfFence(c, disabledSub)).isNotNull();
            assertThat(siteOfFence(c, farmBSub)).isNotNull();

            assertThat(siteOfLivestock(c, insideAnimal)).isEqualTo(boundaryASite);
            assertThat(siteOfLivestock(c, fallbackAnimal)).isEqualTo(boundaryASite);
            assertThat(siteOfLivestock(c, outsideAnimal)).isNotNull();
            assertThat(siteOfLivestock(c, farmBAnimal)).isNotNull();

            assertThat(count(c, "SELECT COUNT(*) FROM information_schema.columns "
                    + "WHERE table_name='alerts' AND column_name='phase'")).isEqualTo(1);
            assertThat(count(c, "SELECT COUNT(*) FROM information_schema.columns "
                    + "WHERE table_name='alerts' AND column_name='last_pushed_at'")).isEqualTo(1);
            assertThat(count(c, "SELECT COUNT(*) FROM information_schema.tables "
                    + "WHERE table_name IN ('device_gps_quality','alert_feedback','stationary_feedback')"))
                    .isEqualTo(3);
        }
    }

    // ── Flyway ───────────────────────────────────────────────────────────

    private static void migrate(String target) {
        var config = Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration");
        if (!"latest".equals(target)) {
            config = config.target(MigrationVersion.fromVersion(target));
        }
        config.load().migrate();
    }

    // ── fixtures ─────────────────────────────────────────────────────────

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    }

    private static long insertTenant(Connection c, String name) throws SQLException {
        return insertReturningId(c, "INSERT INTO tenants(name) VALUES (?) RETURNING id", name);
    }

    private static long insertFarm(Connection c, long tenantId, String name) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO farms(tenant_id, name) VALUES (?, ?) RETURNING id")) {
            ps.setLong(1, tenantId);
            ps.setString(2, name);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static long insertFence(Connection c, long farmId, String name, String type,
                                    String status, String vertices) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO fences(farm_id, name, vertices, status, fence_type, shape, buffer_distance) "
                        + "VALUES (?, ?, ?::jsonb, ?, ?, 'polygon', 50) RETURNING id")) {
            ps.setLong(1, farmId);
            ps.setString(2, name);
            ps.setString(3, vertices);
            ps.setString(4, status);
            ps.setString(5, type);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static long insertLivestock(Connection c, long farmId, String code,
                                        double lat, double lng) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO livestock(farm_id, livestock_code, health_status, "
                        + "last_latitude, last_longitude, last_position_at) "
                        + "VALUES (?, ?, 'HEALTHY', ?, ?, ?) RETURNING id")) {
            ps.setLong(1, farmId);
            ps.setString(2, code);
            ps.setDouble(3, lat);
            ps.setDouble(4, lng);
            ps.setTimestamp(5, Timestamp.from(Instant.now()));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static long insertLivestockWithoutPosition(Connection c, long farmId, String code)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO livestock(farm_id, livestock_code, health_status) "
                        + "VALUES (?, ?, 'HEALTHY') RETURNING id")) {
            ps.setLong(1, farmId);
            ps.setString(2, code);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static long insertDevice(Connection c, long tenantId, String code) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO devices(tenant_id, device_code, device_type) "
                        + "VALUES (?, ?, 'TRACKER') RETURNING id")) {
            ps.setLong(1, tenantId);
            ps.setString(2, code);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static void insertInstallation(Connection c, long deviceId, long livestockId)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO installations(device_id, livestock_id, installed_at) VALUES (?, ?, ?)")) {
            ps.setLong(1, deviceId);
            ps.setLong(2, livestockId);
            ps.setTimestamp(3, Timestamp.from(Instant.now()));
            ps.executeUpdate();
        }
    }

    private static void insertGpsLog(Connection c, long deviceId, double lat, double lng)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO gps_logs(device_id, latitude, longitude, recorded_at, source) "
                        + "VALUES (?, ?, ?, ?, 'THINGSBOARD')")) {
            ps.setLong(1, deviceId);
            ps.setDouble(2, lat);
            ps.setDouble(3, lng);
            ps.setTimestamp(4, Timestamp.from(Instant.now()));
            ps.executeUpdate();
        }
    }

    private static long insertReturningId(Connection c, String sql, String value) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, value);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static String square(double lat, double lng, double size) {
        return String.format(Locale.ROOT,
                "[{\"latitude\":\"%.6f\",\"longitude\":\"%.6f\"},"
                        + "{\"latitude\":\"%.6f\",\"longitude\":\"%.6f\"},"
                        + "{\"latitude\":\"%.6f\",\"longitude\":\"%.6f\"},"
                        + "{\"latitude\":\"%.6f\",\"longitude\":\"%.6f\"}]",
                lat, lng,
                lat, lng + size,
                lat + size, lng + size,
                lat + size, lng);
    }

    // ── assertions ───────────────────────────────────────────────────────

    private static long count(Connection c, String sql) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static Long siteOfFence(Connection c, long id) throws SQLException {
        return singleLong(c, "SELECT site_id FROM fences WHERE id = ?", id);
    }

    private static Long siteOfLivestock(Connection c, long id) throws SQLException {
        return singleLong(c, "SELECT site_id FROM livestock WHERE id = ?", id);
    }

    private static Long singleLong(Connection c, String sql, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                long value = rs.getLong(1);
                return rs.wasNull() ? null : value;
            }
        }
    }
}
