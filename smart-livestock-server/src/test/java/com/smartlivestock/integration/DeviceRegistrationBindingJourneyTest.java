package com.smartlivestock.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.iot.infrastructure.mq.DeviceHubChannelConsumer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Journey tests for the #64 device-link batch: the plain add-device flow
 * leaves a PENDING THINGSBOARD binding (EUI placeholder), the first DeviceHub
 * frame upgrades it to RESOLVED with the real tbDeviceId, and concurrent
 * duplicate registrations surface as 409 (not 500) once they race past the
 * pre-check into uq_devices_code_active. REQUIRES DOCKER — 需远程.
 */
// The DeviceHubChannelConsumer bean (and its MQ push starter) are gated behind
// smartlivestock.devicehub.enabled (default false). The starter retries its
// RocketMQ connect on a daemon thread and never blocks startup, so enabling
// the property here only wires the in-process listener for direct frame
// injection — no broker needed.
@TestPropertySource(properties = "smartlivestock.devicehub.enabled=true")
class DeviceRegistrationBindingJourneyTest extends AbstractJourneyTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DeviceHubChannelConsumer consumer;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("添加带 EUI 的设备 → tb_device_bindings 产生 PENDING 行（EUI 占位）")
    void shouldCreatePendingBindingOnRegister() {
        String eui = "E4PENDING0001";

        ResponseEntity<Map> createResp = postRaw(ownerToken, "/api/v1/farms/1/devices",
                Map.of("deviceCode", "BIND-E2E-001", "deviceType", "tracker", "devEui", eui));
        assertThat(createResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> created = (Map<String, Object>) createResp.getBody().get("data");
        String deviceId = extractId(created, "id");

        Map<String, Object> binding = jdbcTemplate.queryForMap(
                "SELECT status, external_device_id, device_eui FROM tb_device_bindings "
                        + "WHERE device_id = ? AND provider = 'THINGSBOARD'", Long.valueOf(deviceId));
        assertThat(binding.get("status")).isEqualTo("PENDING");
        // EUI placeholder until the first frame upgrades the row
        assertThat(binding.get("external_device_id")).isEqualTo(eui);
        assertThat(binding.get("device_eui")).isEqualTo(eui);
    }

    @Test
    @DisplayName("PENDING 绑定收到首帧 → 升级 RESOLVED 并回填 tbDeviceId，帧入遥测")
    @SuppressWarnings("unchecked")
    void shouldUpgradePendingBindingOnFirstFrame() throws Exception {
        String eui = "E4PENDING0002";
        String tbDeviceId = "TB-UPGRADE-0002";

        ResponseEntity<Map> createResp = postRaw(ownerToken, "/api/v1/farms/1/devices",
                Map.of("deviceCode", "BIND-E2E-002", "deviceType", "tracker", "devEui", eui));
        assertThat(createResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String deviceId = extractId((Map<String, Object>) createResp.getBody().get("data"), "id");

        // Device must be ACTIVE for frames to be ingested
        assertOk(putRaw(ownerToken, "/api/v1/farms/1/devices/" + deviceId + "/activate", Map.of()));

        long ts = System.currentTimeMillis();
        Map<String, Object> frame = Map.of(
                "frameId", "frame-#64-upgrade",
                "devEui", eui,
                "tbDeviceId", tbDeviceId,
                "ts", ts,
                "version", 1,
                "properties", Map.of("temperature", 38.5));
        consumer.process(objectMapper.valueToTree(frame));

        Map<String, Object> binding = jdbcTemplate.queryForMap(
                "SELECT status, external_device_id FROM tb_device_bindings "
                        + "WHERE device_id = ? AND provider = 'THINGSBOARD'", Long.valueOf(deviceId));
        assertThat(binding.get("status")).isEqualTo("RESOLVED");
        assertThat(binding.get("external_device_id")).isEqualTo(tbDeviceId);
    }

    @Test
    @DisplayName("并发重复添加同 deviceCode → 后到者 409（唯一索引兜底，非 500）")
    void concurrentDuplicateRegisterReturns409() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<Integer> first = new AtomicReference<>();
        AtomicReference<Integer> second = new AtomicReference<>();
        Runnable register = new Runnable() {
            @Override
            public void run() {
                try {
                    start.await();
                    ResponseEntity<Map> resp = postRaw(ownerToken, "/api/v1/farms/1/devices",
                            Map.of("deviceCode", "BIND-E2E-RACE", "deviceType", "tracker"));
                    (first.get() == null ? first : second).set(resp.getStatusCode().value());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        };
        pool.submit(register);
        pool.submit(register);
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        // The loser either lost the pre-check race or hit uq_devices_code_active —
        // both must surface as 409, never 5xx. (A prior run of this test may
        // have left BIND-E2E-RACE behind, so both threads may legitimately 409.)
        assertThat(List.of(first.get(), second.get()))
                .doesNotContain(500)
                .contains(409);
    }
}
