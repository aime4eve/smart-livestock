package com.smartlivestock.integration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Snapshot migration check (issue #78 P1-T3c). Restores the relevant tables
 * from a real dev/test database, then runs the site backfill on that data.
 *
 * <p>Opt-in: set {@code -Dsnapshot.sql=/path/to/dump.sql}. Without the
 * property the test is skipped, so the normal CI suite is unaffected.</p>
 */
@Testcontainers(disabledWithoutDocker = true)
class FenceSiteMigrationSnapshotIT {

    private static final String SNAPSHOT =
            System.getProperty("snapshot.sql", System.getenv("SNAPSHOT_SQL"));

    @Container
    static PostgreSQLContainer<?> postgres = configure();

    private static PostgreSQLContainer<?> configure() {
        PostgreSQLContainer<?> container = new PostgreSQLContainer<>("postgres:16-alpine")
                .withDatabaseName("smart_livestock_snapshot")
                // V20260923100000 needs the postgres role.
                .withUsername("postgres")
                .withPassword("postgres");
        if (SNAPSHOT != null && !SNAPSHOT.isBlank()) {
            container.withCopyFileToContainer(
                    MountableFile.forHostPath(SNAPSHOT), "/tmp/snapshot.sql");
        }
        return container;
    }

    @Test
    void backfillHandlesRealSnapshotRows() throws Exception {
        assumeTrue(SNAPSHOT != null && !SNAPSHOT.isBlank(),
                "set -Dsnapshot.sql=<pg_dump --data-only --inserts file> to run");

        migrate("20261207100100");

        // Replace the Flyway seed rows with the snapshot's rows. CASCADE clears
        // the dependent seed tables too; the dump restores the six tables the
        // backfill needs.
        postgres.execInContainer("psql", "-U", "postgres", "-d",
                "smart_livestock_snapshot", "-v", "ON_ERROR_STOP=1",
                "-c", "TRUNCATE tenants, farms, fences, livestock, devices, installations CASCADE");
        var restore = postgres.execInContainer("psql", "-U", "postgres", "-d",
                "smart_livestock_snapshot", "-v", "ON_ERROR_STOP=1",
                "-f", "/tmp/snapshot.sql");
        assertThat(restore.getExitCode())
                .withFailMessage("snapshot restore failed: %s", restore.getStderr())
                .isZero();

        migrate("latest");

        try (Connection c = connect()) {
            long farms = count(c, "SELECT COUNT(*) FROM farms");
            long fences = count(c, "SELECT COUNT(*) FROM fences");
            long livestock = count(c, "SELECT COUNT(*) FROM livestock");
            long sites = count(c, "SELECT COUNT(*) FROM sites");

            assertThat(fences).isGreaterThan(0);
            assertThat(livestock).isGreaterThan(0);
            assertThat(sites).isGreaterThanOrEqualTo(farms);
            assertThat(count(c, "SELECT COUNT(*) FROM fences WHERE site_id IS NULL")).isZero();
            assertThat(count(c, "SELECT COUNT(*) FROM livestock WHERE site_id IS NULL")).isZero();
            assertThat(count(c, "SELECT COUNT(*) FROM farms f "
                    + "WHERE NOT EXISTS (SELECT 1 FROM sites s WHERE s.farm_id = f.id)")).isZero();
        }
    }

    private static void migrate(String target) {
        var config = Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration");
        if (!"latest".equals(target)) {
            config = config.target(MigrationVersion.fromVersion(target));
        }
        config.load().migrate();
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    }

    private static long count(Connection c, String sql) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }
}
