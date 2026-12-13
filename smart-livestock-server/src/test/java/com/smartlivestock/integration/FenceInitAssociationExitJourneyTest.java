package com.smartlivestock.integration;

import com.smartlivestock.ranch.infrastructure.mq.GpsLogEventConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Issue #53 end-to-end: a fence created around an animal whose credible fix
 * is already inside it must (1) pre-associate the animal via a
 * FENCE_CREATE_INIT row in fence_livestock_associations, so that (2) a later
 * NORMAL frame walking the animal out of the fence raises a FENCE_BREACH
 * alert through the real GPS consumption chain
 * ({@link GpsLogEventConsumer#onMessage(String)} → ThreeLevelFenceAlertEngine).
 *
 * <p>Fixes are injected by calling the RocketMQ listener entry point directly
 * — the same code the broker invokes — so no SQL shortcut bypasses the
 * consumption path. Fixture SQL only seeds devices/livestock/site rows and
 * flips farm 1 to THREE_LEVEL alert mode (the fence-engine config switch),
 * never writes association or alert rows.</p>
 *
 * <p>Geometry: a 4-vertex ring around (28.2312, 112.9412) with a half-size of
 * 0.002° (~200 m). The animal starts at the center (SAFE: well inside the
 * 50 m default buffer band) and exits to (28.2312, 112.9452) (~394 m east,
 * ~197 m beyond the edge → beyond bufferDistance → FAR). The implied speed
 * (394 m / 120 s ≈ 3.3 m/s) is below the CATTLE ceiling (5 m/s), so the exit
 * fix is trusted and continuous.</p>
 */
class FenceInitAssociationExitJourneyTest extends AbstractJourneyTest {

    private static final double CENTER_LAT = 28.2312;
    private static final double CENTER_LNG = 112.9412;

    @Autowired
    private GpsLogEventConsumer gpsLogEventConsumer;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long deviceId;
    private long livestockId;
    private long siteId;
    private Instant firstFixAt;

    @BeforeEach
    void setUp() {
        // Fence-engine config switch: the three-level engine only runs for
        // farms with alert_mode = THREE_LEVEL (defaults to LEGACY).
        jdbcTemplate.update("UPDATE farms SET alert_mode = 'THREE_LEVEL' WHERE id = 1");

        String tag = UUID.randomUUID().toString().substring(0, 8);
        deviceId = jdbcTemplate.queryForObject("""
                INSERT INTO devices (tenant_id, device_code, device_type, status, battery_level, last_online_at)
                VALUES (1, ?, 'TRACKER', 'ACTIVE', 80, NOW())
                RETURNING id
                """, Long.class, "DEV-53-" + tag);

        siteId = jdbcTemplate.queryForObject(
                "INSERT INTO sites (farm_id, name) VALUES (1, ?) RETURNING id",
                Long.class, "e2e-site-53-" + tag);

        livestockId = jdbcTemplate.queryForObject(
                "INSERT INTO livestock (farm_id, livestock_code, breed, gender, site_id) "
                        + "VALUES (1, ?, 'OTHER', 'FEMALE', ?) RETURNING id",
                Long.class, "L-53-" + tag, siteId);
        jdbcTemplate.update(
                "INSERT INTO installations (device_id, livestock_id, installed_at) VALUES (?, ?, NOW())",
                deviceId, livestockId);

        firstFixAt = Instant.now().minusSeconds(150);
    }

    private String gpsJson(double lat, double lng, Instant recordedAt) {
        // Mirrors the gps-log-updated payload the platform publishes.
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("deviceId", deviceId);
        payload.put("latitude", String.valueOf(lat));
        payload.put("longitude", String.valueOf(lng));
        payload.put("recordedAt", DateTimeFormatter.ISO_INSTANT.format(recordedAt));
        payload.put("source", "AGENTIC_PLATFORM");
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private List<Map<String, Double>> ring() {
        return List.of(
                Map.of("lat", CENTER_LAT - 0.002, "lng", CENTER_LNG - 0.002),
                Map.of("lat", CENTER_LAT + 0.002, "lng", CENTER_LNG - 0.002),
                Map.of("lat", CENTER_LAT + 0.002, "lng", CENTER_LNG + 0.002),
                Map.of("lat", CENTER_LAT - 0.002, "lng", CENTER_LNG + 0.002));
    }

    @Test
    void fenceCreatedAroundAnimalPreAssociatesItAndItsExitRaisesFenceBreach() {
        // ① First NORMAL fix parks the animal at the fence's future center.
        //    No previous fix → re-baseline (no alert), but the credible
        //    position (livestock_location_snapshots) is projected.
        gpsLogEventConsumer.onMessage(gpsJson(CENTER_LAT, CENTER_LNG, firstFixAt));

        Long snapshots = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM livestock_location_snapshots WHERE livestock_id = ?",
                Long.class, livestockId);
        assertThat(snapshots).isEqualTo(1L);

        // ② Create the fence via the API around the animal's current position.
        //    Role "boundary" (alertOnExit must be false on the create path —
        //    boundary exits surface through the aggregate decision, which is
        //    what raises FENCE_BREACH).
        Map<String, Object> body = Map.of(
                "name", "e2e-fence-53-" + UUID.randomUUID().toString().substring(0, 8),
                "vertices", ring(),
                "color", "#FF5722",
                "fenceType", "boundary",
                "shape", "polygon",
                "siteId", siteId,
                "alertOnExit", false);
        var created = postRaw(ownerToken, "/api/v1/farms/1/fences", body);
        assertThat(created.getStatusCode().value()).isEqualTo(201);
        @SuppressWarnings("unchecked")
        Map<String, Object> fenceDto = (Map<String, Object>) created.getBody().get("data");
        long fenceId = Long.parseLong(String.valueOf(fenceDto.get("id")));

        // The create path must pre-associate the animal already inside.
        Long initRows = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM fence_livestock_associations
                WHERE fence_id = ? AND livestock_id = ? AND source = 'FENCE_CREATE_INIT'
                """, Long.class, fenceId, livestockId);
        assertThat(initRows).isEqualTo(1L);

        // ③ Second NORMAL fix: the animal walks out, beyond the buffer band
        //    (FAR). Trusted (≈3.3 m/s < 5 m/s) and continuous (120 s gap), so
        //    the three-level engine evaluates and must raise FENCE_BREACH —
        //    possible only because of the FENCE_CREATE_INIT association (the
        //    exit fix alone is outside and would never self-associate).
        Instant exitAt = firstFixAt.plusSeconds(120);
        gpsLogEventConsumer.onMessage(gpsJson(CENTER_LAT, CENTER_LNG + 0.004, exitAt));

        Long breaches = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM alerts
                WHERE livestock_id = ? AND fence_id = ?
                  AND type = 'FENCE_BREACH' AND status = 'ACTIVE'
                """, Long.class, livestockId, fenceId);
        assertThat(breaches).isEqualTo(1L);
    }
}
