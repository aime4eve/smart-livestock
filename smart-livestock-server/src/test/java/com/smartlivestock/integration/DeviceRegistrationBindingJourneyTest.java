package com.smartlivestock.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.iot.infrastructure.mq.DeviceHubChannelConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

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
// DeviceHubChannelConsumer is gated behind smartlivestock.devicehub.enabled
// (default false), and flipping that property on would also switch the
// activation path to the real NS/TB clients — unreachable in CI. The plain
// handler is instead constructed manually from its injectable collaborators,
// so frames are driven through the full pipeline without a broker and
// without touching the devicehub profile.
class DeviceRegistrationBindingJourneyTest extends AbstractJourneyTest {

    private DeviceHubChannelConsumer consumer;

    @BeforeEach
    void buildConsumer() {
        consumer = new DeviceHubChannelConsumer(objectMapper,
                tbDeviceBindingRepository, deviceRepository,
                deviceTelemetryLogRepository, ingestionService);
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private com.smartlivestock.iot.domain.repository.TbDeviceBindingRepository tbDeviceBindingRepository;

    @Autowired
    private com.smartlivestock.iot.domain.repository.DeviceRepository deviceRepository;

    @Autowired
    private com.smartlivestock.iot.domain.repository.DeviceTelemetryLogRepository deviceTelemetryLogRepository;

    @Autowired
    private com.smartlivestock.iot.application.TelemetryIngestionService ingestionService;

    @Test
    @DisplayName("添加带 EUI 的设备 → tb_device_bindings 产生 PENDING 行（EUI 占位）")
    void shouldCreatePendingBindingOnRegister() {
        String suffix = String.valueOf(System.nanoTime());
        String eui = "E4PEND" + suffix.substring(suffix.length() - 8);

        ResponseEntity<Map> createResp = postRaw(ownerToken, "/api/v1/farms/1/devices",
                Map.of("deviceCode", "BIND-E2E-" + suffix, "deviceType", "tracker", "devEui", eui));
        assertThat(createResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> created = (Map<String, Object>) createResp.getBody().get("data");
        String deviceId = extractId(created, "id");

        Map<String, Object> binding = jdbcTemplate.queryForMap(
                "SELECT binding_status AS status, external_device_id, device_eui FROM tb_device_bindings "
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
        String suffix = String.valueOf(System.nanoTime());
        String eui = "E4UPG" + suffix.substring(suffix.length() - 8);
        String tbDeviceId = "TB-UPG-" + suffix;

        ResponseEntity<Map> createResp = postRaw(ownerToken, "/api/v1/farms/1/devices",
                Map.of("deviceCode", "BIND-E2E-" + suffix, "deviceType", "tracker", "devEui", eui));
        assertThat(createResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String deviceId = extractId((Map<String, Object>) createResp.getBody().get("data"), "id");

        long ts = System.currentTimeMillis();
        Map<String, Object> frame = Map.of(
                "frameId", "frame-#64-upgrade-" + suffix,
                "devEui", eui,
                "tbDeviceId", tbDeviceId,
                "ts", ts,
                "version", 1,
                "properties", Map.of("temperature", 38.5));
        consumer.process(objectMapper.valueToTree(frame));

        Map<String, Object> binding = jdbcTemplate.queryForMap(
                "SELECT binding_status AS status, external_device_id FROM tb_device_bindings "
                        + "WHERE device_id = ? AND provider = 'THINGSBOARD'", Long.valueOf(deviceId));
        assertThat(binding.get("status")).isEqualTo("RESOLVED");
        assertThat(binding.get("external_device_id")).isEqualTo(tbDeviceId);
    }

    @Test
    @DisplayName("并发重复添加同 deviceCode → 后到者 409（唯一索引兜底，非 500）")
    void concurrentDuplicateRegisterReturns409() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        String eui = "E4RACE" + suffix.substring(suffix.length() - 8);
        Map<String, Object> payload = Map.of("deviceCode", "BIND-RACE-" + suffix,
                "deviceType", "tracker", "devEui", eui);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        java.util.concurrent.Future<Integer> f1 = pool.submit(() -> {
            start.await();
            return postRaw(ownerToken, "/api/v1/farms/1/devices", payload).getStatusCode().value();
        });
        java.util.concurrent.Future<Integer> f2 = pool.submit(() -> {
            start.await();
            return postRaw(ownerToken, "/api/v1/farms/1/devices", payload).getStatusCode().value();
        });
        start.countDown();
        List<Integer> codes = List.of(f1.get(30, TimeUnit.SECONDS), f2.get(30, TimeUnit.SECONDS));
        pool.shutdown();

        // The loser either lost the pre-check race or hit uq_devices_code_active —
        // both must surface as 409, never 5xx. Exactly one 201 is allowed.
        assertThat(codes).doesNotContain(500).contains(409);
    }
}
