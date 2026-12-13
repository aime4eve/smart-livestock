package com.smartlivestock.integration;

import com.smartlivestock.iot.application.TelemetryIngestionService;
import com.smartlivestock.iot.domain.model.TelemetrySource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Issue #121: ingestion-layer future-stamp defense, verified against the real
 * schema (Testcontainers): a frame stamped more than +5min into the future is
 * rejected before any write — no device_telemetry_logs row, no gps_ingestion
 * task, no credible-position projection — and the third rejection inside a
 * 5-minute window raises a DEVICE_CLOCK_ABNORMAL alert. Normal frames on the
 * same device are still ingested and the pre-existing stale-skip semantics
 * (out-of-order frames) are untouched.
 */
class TelemetryFutureStampDefenseJourneyTest extends AbstractJourneyTest {

    @Autowired
    private TelemetryIngestionService ingestionService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Fresh device per test so the in-memory rejection counters and the
     *  one-ACTIVE-alert-per-(device,type) dedupe never leak between methods. */
    private long seedDevice() {
        String code = "DEV-121-" + UUID.randomUUID().toString().substring(0, 8);
        long deviceId = jdbcTemplate.queryForObject("""
                INSERT INTO devices (tenant_id, device_code, device_type, status, battery_level, last_online_at)
                VALUES (1, ?, 'TRACKER', 'ACTIVE', 80, NOW())
                RETURNING id
                """, Long.class, code);

        long livestockId = jdbcTemplate.queryForObject(
                "INSERT INTO livestock (farm_id, livestock_code, breed, gender) VALUES (1, ?, 'OTHER', 'FEMALE') RETURNING id",
                Long.class, "L-121-" + code);
        jdbcTemplate.update(
                "INSERT INTO installations (device_id, livestock_id, installed_at) VALUES (?, ?, NOW())",
                deviceId, livestockId);
        return deviceId;
    }

    private Map<String, Object> gpsReadings() {
        return Map.of(
                "battery", 80,
                "latitude", new BigDecimal("28.2312"),
                "longitude", new BigDecimal("112.9412"));
    }

    private long telemetryRows(long deviceId) {
        Long n = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM device_telemetry_logs WHERE device_id = ?", Long.class, deviceId);
        return n == null ? 0L : n;
    }

    private long gpsTasks(long deviceId) {
        Long n = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM gps_ingestion_tasks WHERE device_id = ?", Long.class, deviceId);
        return n == null ? 0L : n;
    }

    private long clockAlerts(long deviceId) {
        Long n = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM alerts
                WHERE device_id = ? AND type = 'DEVICE_CLOCK_ABNORMAL' AND status = 'ACTIVE'
                """, Long.class, deviceId);
        return n == null ? 0L : n;
    }

    @Test
    void futureStampedFrameIsRejectedWithoutAnyWrite() {
        long deviceId = seedDevice();
        Instant future = Instant.now().plusSeconds(601); // beyond the +5min tolerance

        ingestionService.ingest(deviceId, gpsReadings(), future, TelemetrySource.AGENTIC_PLATFORM);

        assertThat(telemetryRows(deviceId)).isZero();
        assertThat(gpsTasks(deviceId)).isZero();
        assertThat(clockAlerts(deviceId)).isZero();
    }

    @Test
    void threeFutureFramesInWindowRaiseDeviceClockAbnormalAlert() {
        long deviceId = seedDevice();
        Instant future = Instant.now().plusSeconds(700);

        for (int i = 0; i < 3; i++) {
            ingestionService.ingest(deviceId, gpsReadings(), future.plusSeconds(i),
                    TelemetrySource.AGENTIC_PLATFORM);
        }

        assertThat(clockAlerts(deviceId)).isEqualTo(1);
        // Rejected frames still write nothing.
        assertThat(telemetryRows(deviceId)).isZero();
        assertThat(gpsTasks(deviceId)).isZero();
    }

    @Test
    void normalFrameIsStillIngestedAlongsideFutureRejections() {
        long deviceId = seedDevice();
        Instant future = Instant.now().plusSeconds(700);
        Instant normal = Instant.now().minusSeconds(60); // past frame: stale-safe path

        ingestionService.ingest(deviceId, gpsReadings(), future, TelemetrySource.AGENTIC_PLATFORM);
        ingestionService.ingest(deviceId, gpsReadings(), normal, TelemetrySource.AGENTIC_PLATFORM);

        // Only the normal frame landed.
        assertThat(telemetryRows(deviceId)).isEqualTo(1);
        assertThat(gpsTasks(deviceId)).isEqualTo(1);
        assertThat(clockAlerts(deviceId)).isZero();
        // NOTE: the credible-position projection runs asynchronously in
        // GpsIngestionTaskScheduler / gps-log-updated consumer, outside the
        // ingest transaction — it is not asserted here.
    }
}
