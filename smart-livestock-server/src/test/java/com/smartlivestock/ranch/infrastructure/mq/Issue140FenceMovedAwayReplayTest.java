package com.smartlivestock.ranch.infrastructure.mq;

import com.smartlivestock.iot.domain.model.GpsLog;
import com.smartlivestock.iot.domain.model.TelemetrySource;
import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import com.smartlivestock.ranch.application.FenceApplicationService;
import com.smartlivestock.ranch.application.command.CreateFenceCommand;
import com.smartlivestock.ranch.application.command.UpdateFenceCommand;
import com.smartlivestock.ranch.application.dto.FenceDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Issue #140 end-to-end replay on the real database: the 2026-12-17 incident
 * of livestock 666 (device 307) — fence 22 had been moved somewhere else, the
 * animal never entered the moved contour, yet the engine still opened a new
 * zone-exit episode for it on the first credible frame after the drift.
 *
 * <p>Geometry: the STAND_IN contour of {@link Issue140ReplayFixture} stands
 * in for the moved fence 22 — no row of the 7-day export falls inside it or
 * its 50 m buffer (closest row ~175 m out), while the CONTROL contour holds
 * the resting cluster. The fixture CSV is a real device export thinned to a
 * representative cadence and shifted by one fixed offset (lat +0.3, lng
 * +0.4, same convention as the issue #23 replay fixture): containments and
 * distances are preserved, the real paddock is not disclosed.</p>
 *
 * <p>Fixtures are seeded by SQL (devices/sites/livestock/installation), GPS
 * rows go through the real {@link GpsLogRepository#save} upsert and every
 * frame through the real {@link GpsLogEventConsumer#onMessage} — the same
 * write-then-consume order production follows. The fence is created and
 * moved through the real {@link FenceApplicationService}, so the
 * FENCE_CREATE_INIT association and the geometry invalidation behave exactly
 * as on the API path.</p>
 *
 * <p>Lives outside the {@code integration} package on purpose: the
 * CI-equivalent remote test set runs every Testcontainers class outside that
 * package. Machines without Docker skip it. The moved-fence case
 * {@link #fenceMovedAwayNeverOpensAnExitEpisode} is RED until the #140 fix
 * wires {@code FenceEntryEvidenceService} into the engine — it documents the
 * defect, so do not "fix" its assertion to match the current behaviour.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class Issue140FenceMovedAwayReplayTest {

    private static final long FARM_ID = 1L;
    /**
     * Strictly before the evidence window opens: fence-window vs 7-day
     * lookback. Bound as a real timestamp — PostgreSQL does not cast a
     * varchar bind to a timestamp-without-time-zone column.
     */
    private static final Timestamp INSTALLED_AT = Timestamp.valueOf("2026-12-08 00:00:00");

    @Container
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        registry.add("spring.data.redis.password", () -> "");
    }

    @Autowired
    private GpsLogEventConsumer gpsLogEventConsumer;

    @Autowired
    private FenceApplicationService fenceApplicationService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private GpsLogRepository gpsLogRepository;

    /** Commits the GPS row before the event reaches the consumer (production order). */
    @Autowired
    private TransactionTemplate transactionTemplate;

    /** Device/site/livestock ids of one prepared replay ranch. */
    private record RanchContext(long deviceId, long livestockId, long siteId, String tag) {
    }

    @Test
    void fenceMovedAwayNeverOpensAnExitEpisode() {
        RanchContext ranch = prepareRanch("main");
        feedHistory(ranch.deviceId());
        assertCrediblePositionInsideControl(ranch.livestockId());

        long fenceId = createControlFence(ranch);
        Instant initCreatedAt = assertSingleCreateInitAssociation(fenceId, ranch.livestockId());

        // Move the fence away: the animal never enters the new contour.
        fenceApplicationService.updateFence(fenceId, new UpdateFenceCommand(
                "issue140-moved-" + ranch.tag(),
                Issue140ReplayFixture.standInContour(),
                "#FF5722", null, null));

        for (Issue140ReplayFixture.GpsFix fix : Issue140ReplayFixture.incidentFrames()) {
            feed(ranch.deviceId(), fix);
        }

        // RED until the #140 fix lands: the animal stays 175+ m away from the
        // moved contour, so no alert may be created for it on any frame.
        Long alertCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM alerts WHERE livestock_id = ? AND fence_id = ?",
                Long.class, ranch.livestockId(), fenceId);
        assertThat(alertCount)
                .as("no exit episode may open for a contour the animal never entered")
                .isEqualTo(0L);

        // The stale FENCE_CREATE_INIT association is what the current engine
        // keys on — it must survive the move untouched.
        Long associationRows = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM fence_livestock_associations
                WHERE fence_id = ? AND livestock_id = ? AND source = 'FENCE_CREATE_INIT'
                """, Long.class, fenceId, ranch.livestockId());
        assertThat(associationRows).isEqualTo(1L);
        Instant createdAtNow = jdbcTemplate.queryForObject("""
                SELECT created_at FROM fence_livestock_associations
                WHERE fence_id = ? AND livestock_id = ? AND source = 'FENCE_CREATE_INIT'
                """, java.sql.Timestamp.class, fenceId, ranch.livestockId()).toInstant();
        assertThat(createdAtNow).isEqualTo(initCreatedAt);
    }

    @Test
    void unmovedFenceStillAlertsOnTheRealExit() {
        RanchContext ranch = prepareRanch("control");
        feedHistory(ranch.deviceId());
        assertCrediblePositionInsideControl(ranch.livestockId());

        long fenceId = createControlFence(ranch);
        assertSingleCreateInitAssociation(fenceId, ranch.livestockId());

        // Feed up to incident frame 8 (inclusive): the real exit — ~172 m
        // beyond the edge on the first outside frame, graded FAR.
        List<Issue140ReplayFixture.GpsFix> incident = Issue140ReplayFixture.incidentFrames();
        for (int i = 0; i <= 7; i++) {
            feed(ranch.deviceId(), incident.get(i));
        }
        Long activeFar = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM alerts
                WHERE livestock_id = ? AND fence_id = ?
                  AND type IN ('FENCE_APPROACH', 'FENCE_BREACH')
                  AND phase = 'FAR' AND status = 'ACTIVE'
                """, Long.class, ranch.livestockId(), fenceId);
        assertThat(activeFar).as("frame 8 opens exactly one in-progress exit episode")
                .isEqualTo(1L);
        Long totalAfterExit = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM alerts WHERE livestock_id = ? AND fence_id = ?",
                Long.class, ranch.livestockId(), fenceId);
        assertThat(totalAfterExit).isEqualTo(1L);

        // Frames 9-12: drift point + recovery back inside resolves the
        // episode; no second row may appear.
        for (int i = 8; i < incident.size(); i++) {
            feed(ranch.deviceId(), incident.get(i));
        }
        Long activeAfterReturn = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM alerts
                WHERE livestock_id = ? AND fence_id = ?
                  AND type IN ('FENCE_APPROACH', 'FENCE_BREACH')
                  AND phase = 'FAR' AND status = 'ACTIVE'
                """, Long.class, ranch.livestockId(), fenceId);
        assertThat(activeAfterReturn).as("the return inside resolves the episode")
                .isEqualTo(0L);
        Long totalAfterReturn = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM alerts WHERE livestock_id = ? AND fence_id = ?",
                Long.class, ranch.livestockId(), fenceId);
        assertThat(totalAfterReturn).as("no duplicate episode is appended").isEqualTo(1L);
    }

    // ── fixture preparation ──────────────────────────────────────────────

    /** SQL seeding only; never writes association or alert rows. */
    private RanchContext prepareRanch(String scope) {
        // Fence-engine config switch: the three-level engine only runs for
        // farms with alert_mode = THREE_LEVEL (defaults to LEGACY).
        jdbcTemplate.update("UPDATE farms SET alert_mode = 'THREE_LEVEL' WHERE id = ?", FARM_ID);

        String tag = scope + "-" + UUID.randomUUID().toString().substring(0, 8);
        long deviceId = jdbcTemplate.queryForObject("""
                INSERT INTO devices (tenant_id, device_code, device_type, status, battery_level, last_online_at)
                VALUES (?, ?, 'TRACKER', 'ACTIVE', 80, NOW())
                RETURNING id
                """, Long.class, 1L, "DEV-140-" + tag);

        long siteId = jdbcTemplate.queryForObject(
                "INSERT INTO sites (farm_id, name) VALUES (?, ?) RETURNING id",
                Long.class, FARM_ID, "issue140-site-" + tag);

        long livestockId = jdbcTemplate.queryForObject(
                "INSERT INTO livestock (farm_id, livestock_code, breed, gender, site_id) "
                        + "VALUES (?, ?, 'OTHER', 'FEMALE', ?) RETURNING id",
                Long.class, FARM_ID, "L-140-" + tag, siteId);

        // installed_at must predate the 7-day evidence window of the incident
        // frames, otherwise findGpsFixesInBoxForLivestock trims the window to
        // empty (the fix will read history through this segment).
        jdbcTemplate.update(
                "INSERT INTO installations (device_id, livestock_id, installed_at) "
                        + "VALUES (?, ?, ?)",
                deviceId, livestockId, INSTALLED_AT);
        return new RanchContext(deviceId, livestockId, siteId, tag);
    }

    /**
     * Writes the GPS row (real upsert, committed) and then feeds the event to
     * the consumer — the production order ingest-commit → gps-log-updated.
     */
    private void feed(long deviceId, Issue140ReplayFixture.GpsFix fix) {
        transactionTemplate.executeWithoutResult(status -> gpsLogRepository.save(new GpsLog(
                deviceId, fix.latitude(), fix.longitude(),
                fix.accuracy() == null ? null : BigDecimal.valueOf(fix.accuracy()),
                fix.hdop(), fix.satelliteCount(), fix.recordedAt(),
                TelemetrySource.valueOf(fix.source()))));
        gpsLogEventConsumer.onMessage(Issue140ReplayFixture.consumerMessage(deviceId, fix));
    }

    private void feedHistory(long deviceId) {
        for (Issue140ReplayFixture.GpsFix fix : Issue140ReplayFixture.history()) {
            feed(deviceId, fix);
        }
    }

    private long createControlFence(RanchContext ranch) {
        FenceDto created = fenceApplicationService.createFence(new CreateFenceCommand(
                FARM_ID, "issue140-control-" + ranch.tag(),
                Issue140ReplayFixture.controlContour(), "#FF5722",
                "sub", "polygon", null, ranch.siteId(), true));
        return created.id();
    }

    /** The credible position must rest inside the CONTROL contour after history. */
    private void assertCrediblePositionInsideControl(long livestockId) {
        var position = jdbcTemplate.queryForMap(
                "SELECT last_latitude, last_longitude FROM livestock WHERE id = ?", livestockId);
        double lat = ((BigDecimal) position.get("last_latitude")).doubleValue();
        double lng = ((BigDecimal) position.get("last_longitude")).doubleValue();
        assertThat(lat).as("credible latitude inside CONTROL").isBetween(28.5454, 28.54765);
        assertThat(lng).as("credible longitude inside CONTROL").isBetween(113.2501, 113.25265);
    }

    /** One FENCE_CREATE_INIT row, and return its created_at for later comparison. */
    private Instant assertSingleCreateInitAssociation(long fenceId, long livestockId) {
        Long rows = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM fence_livestock_associations
                WHERE fence_id = ? AND livestock_id = ? AND source = 'FENCE_CREATE_INIT'
                """, Long.class, fenceId, livestockId);
        assertThat(rows).as("createFence pre-associates the animal inside the contour")
                .isEqualTo(1L);
        return jdbcTemplate.queryForObject("""
                SELECT created_at FROM fence_livestock_associations
                WHERE fence_id = ? AND livestock_id = ? AND source = 'FENCE_CREATE_INIT'
                """, java.sql.Timestamp.class, fenceId, livestockId).toInstant();
    }
}
