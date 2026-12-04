package com.smartlivestock.integration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * GitLab #60 batch 1 — app-side ownership journey (Task 6).
 *
 * WHY EVERYTHING IS SYNTHETIC: journey classes share one database and run in
 * alphabetical order — this class sorts first, and several later journey
 * tests (DashboardMeJourneyTest, FarmRanchJourneyTest, JourneyIntegrationTest,
 * OwnerLivestockDeviceJourneyTest, RanchOverviewIntegrationTest) assert EXACT
 * seed counts for tenant 1's farms (fences = 2 on farm 2, livestock = 50/10,
 * seed fence coordinates). Writing anything to tenant 1's seeded farms breaks
 * them. Therefore this test never touches tenant 1: all three identities are
 * synthetic tenants created through the platform-admin API.
 *
 * Identities (see {@link #createSyntheticTenant}):
 * - owner  (tenant 2): farms A (all happy-path data + writes) and B (only
 *   one-shot fixtures + cross-farm targets — its resources addressed via
 *   farm A's path must 404 and vice versa).
 * - foreign (tenant 3): single farm C carrying every cross-tenant target.
 * - platformAdmin (seed account, direct login): only creates tenants/users/
 *   farms and asserts the by-design cross-tenant passthrough on one-shot
 *   tenant-3 data.
 *
 * RESIDUE: the two synthetic tenants and their primary resources are kept
 * after the run (same convention as TenantOnboardingJourneyTest). One-shot
 * fixtures are deleted through the real endpoints and GATE60-prefixed rows
 * (alerts, contact_traces, fence_zones, device_licenses, installations,
 * device_telemetry_logs) are removed via JDBC in {@link #cleanupGate60Data()};
 * cleanup failures are printed, never fatal.
 *
 * Coverage: every ENFORCED mapping from ResourceOwnershipGateTest plus the
 * three alert batches and the four body-id endpoints — own resource
 * non-404, same-tenant-other-farm 404, cross-tenant 404, and rejected
 * writes leave the foreign resource untouched (verified through the
 * platform-admin token or JdbcTemplate). Batches are all-or-nothing with a
 * status snapshot comparison. Gateway marking uses telemetry seeded through
 * the real POST /telemetry (reading gatewayId).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AppOwnershipJourneyTest extends AbstractJourneyTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String TENANT2_NAME = "GATE60-tenant2";
    private static final String TENANT3_NAME = "GATE60-tenant3";
    private static final String OWNER2_PHONE = "13800006061";
    private static final String OWNER3_PHONE = "13800006062";
    private static final String OWNER_INITIAL_PASSWORD = "Test@123"; // same as TenantOnboardingJourneyTest
    private static final String OWNER_CHANGED_PASSWORD = "GATE60#Owner2";

    // tenants / farms
    private static long tenant2Id;
    private static long farmAId; // tenant 2, all happy-path data
    private static long farmBId; // tenant 2, cross-farm targets + one-shot fixtures
    private static long tenant3Id;
    private static long farmCId; // tenant 3, all cross-tenant targets
    private static String ownerToken;  // tenant 2 owner
    private static String owner3Token; // tenant 3 owner

    // fences: A fixtures / B + C targets / one-shots
    private static Long fA, fB, fC, fAX, fAD, fCX;
    // livestock
    private static Long lA, lB, lC, lAX, lAX2, lAX3;
    // devices
    private static Long dA, dC, dAX, dAX2, dAX3, dCB;
    // installations
    private static Long iA, iC, iAX;
    // licenses
    private static Long licA, licC, licAX;
    // alerts: A 9 (read/dismiss/archive/ack/handle/batch-read×2/batch-dismiss/batch-handle)
    private static Long aA, aA2, aA3, aA4, aA5, aA6, aA7, aA8, aA9, aB, aC;

    private static boolean seeded = false;

    @BeforeEach
    void seedAll() {
        if (seeded) {
            return;
        }
        // ── tenant 2 (owner + farms A/B) ──
        SyntheticTenant tenant2 = createSyntheticTenant(TENANT2_NAME, OWNER2_PHONE,
                OWNER_INITIAL_PASSWORD, OWNER_CHANGED_PASSWORD);
        tenant2Id = tenant2.tenantId();
        ownerToken = tenant2.ownerToken();
        seedSubscription(tenant2Id); // quota-gated creations need an ACTIVE row
        farmAId = createFarm(platformAdminToken, tenant2Id, "GATE60-牧场A");
        farmBId = createFarm(platformAdminToken, tenant2Id, "GATE60-牧场B");

        // ── tenant 3 (foreign) ──
        SyntheticTenant tenant3 = createSyntheticTenant(TENANT3_NAME, OWNER3_PHONE,
                OWNER_INITIAL_PASSWORD, OWNER_CHANGED_PASSWORD);
        tenant3Id = tenant3.tenantId();
        owner3Token = tenant3.ownerToken();
        seedSubscription(tenant3Id);
        farmCId = createFarm(platformAdminToken, tenant3Id, "GATE60-牧场C");

        // ── fences: A fixtures / B + C targets / one-shots ──
        fA = createFence(ownerToken, farmAId, "GATE60-A围栏");
        fB = createFence(ownerToken, farmBId, "GATE60-B围栏");
        fAX = createFence(ownerToken, farmAId, "GATE60-A围栏-改");   // PUT happy path
        fAD = createFence(ownerToken, farmAId, "GATE60-A围栏-删");   // DELETE happy path
        fC = createFence(owner3Token, farmCId, "GATE60-C围栏");
        fCX = createFence(owner3Token, farmCId, "GATE60-C围栏-一次性"); // admin write fixture

        // ── livestock ──
        lA = createLivestock(ownerToken, farmAId, "GATE60-LA");
        lB = createLivestock(ownerToken, farmBId, "GATE60-LB");
        lAX = createLivestock(ownerToken, farmAId, "GATE60-LAX");   // PUT+DELETE happy path
        lAX2 = createLivestock(ownerToken, farmAId, "GATE60-LAX2"); // uninstall fixture
        lAX3 = createLivestock(ownerToken, farmAId, "GATE60-LAX3"); // epidemic mark/unmark fixture
        lC = createLivestock(owner3Token, farmCId, "GATE60-LC");

        // ── devices (register + active) ──
        dA = createActiveDevice(ownerToken, farmAId, "GATE60-DA");
        dAX = createActiveDevice(ownerToken, farmAId, "GATE60-DAX");   // 4-step happy path
        dAX2 = createActiveDevice(ownerToken, farmAId, "GATE60-DAX2"); // uninstall fixture
        dAX3 = createActiveDevice(ownerToken, farmAId, "GATE60-DAX3"); // license fixture
        dC = createActiveDevice(owner3Token, farmCId, "GATE60-DC");
        dCB = createActiveDevice(owner3Token, farmCId, "GATE60-DCB"); // license-squat fixture

        // ── installations ──
        iA = createInstallation(ownerToken, farmAId, dA, lA);
        iAX = createInstallation(ownerToken, farmAId, dAX2, lAX2);
        iC = createInstallation(owner3Token, farmCId, dC, lC);

        // ── device licenses ──
        licA = createLicense(ownerToken, dA);
        licAX = createLicense(ownerToken, dAX3);
        licC = createLicense(owner3Token, dC);

        // ── alerts (JdbcTemplate, V26 CHECK values: ACTIVE/DISMISSED/AUTO_RESOLVED) ──
        aA = insertAlert(farmAId, "GATE60-AA");
        aA2 = insertAlert(farmAId, "GATE60-AA2");
        aA3 = insertAlert(farmAId, "GATE60-AA3");
        aA4 = insertAlert(farmAId, "GATE60-AA4");
        aA5 = insertAlert(farmAId, "GATE60-AA5");
        aA6 = insertAlert(farmAId, "GATE60-AA6");
        aA7 = insertAlert(farmAId, "GATE60-AA7");
        aA8 = insertAlert(farmAId, "GATE60-AA8");
        aA9 = insertAlert(farmAId, "GATE60-AA9");
        aB = insertAlert(farmBId, "GATE60-AB");
        aC = insertAlert(farmCId, "GATE60-AC");

        // ── telemetry happy path doubles as gateway-visibility data ──
        // recordedAt must fall into the current partition (created at startup
        // by PartitionMaintenanceService on ApplicationReadyEvent).
        var telemetryResp = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/telemetry", Map.of(
                "deviceId", dA,
                "readings", List.of(Map.of(
                        "temperature", 38.6,
                        "gatewayId", "gw-gate60-visible",
                        "recordedAt", java.time.Instant.now().toString()))));
        assertThat(telemetryResp.getStatusCode()).as("telemetry seed (own device)")
                .isEqualTo(HttpStatus.OK);

        // ── epidemic mark happy path (marks LA) ──
        var markResp = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/health/epidemic/mark",
                Map.of("livestockId", lA, "diseaseType", "牛结核疑似", "windowHours", 72));
        assertThat(markResp.getStatusCode()).as("epidemic mark seed (own livestock)")
                .isEqualTo(HttpStatus.OK);

        // ── fence zone happy path ──
        var zoneResp = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/fence-zones", Map.of(
                "fenceId", fA, "name", "GATE60-休息区", "zoneType", "rest",
                "vertices", List.of(Map.of("lat", 37.12, "lng", 122.65)),
                "alertRadius", 20, "severity", "INFO"));
        assertThat(zoneResp.getStatusCode()).as("fence zone seed (own fence)")
                .isEqualTo(HttpStatus.CREATED);

        seeded = true;
    }

    // ── synthetic-identity helpers (reusable) ────────────────────────

    /** Tenant id + owner token produced by {@link #createSyntheticTenant}. */
    private record SyntheticTenant(long tenantId, String ownerToken) {}

    /** Creates tenant + OWNER user (clearing must-change-password). */
    private SyntheticTenant createSyntheticTenant(String tenantName, String phone,
                                                  String initialPassword, String changedPassword) {
        List<Long> existingTenant = jdbcTemplate.queryForList(
                "SELECT id FROM tenants WHERE name = ?", Long.class, tenantName);
        if (existingTenant.isEmpty()) {
            // contactPhone derived from the OWNER phone tail so the two
            // synthetic tenants never collide on the unique contact_phone.
            var tenantResp = postRaw(platformAdminToken, "/api/v1/admin/tenants", Map.of(
                    "name", tenantName,
                    "contactName", "gate60",
                    "contactPhone", "+8613999000" + phone.substring(phone.length() - 2)));
            // CONFLICT is fine when a concurrent journey run (same class, same
            // testbed) created the tenant between our lookup and POST — the
            // DB lookup below resolves the id either way.
            assertThat(tenantResp.getStatusCode())
                    .as("create tenant " + tenantName + " -> body=" + tenantResp.getBody())
                    .isIn(HttpStatus.OK, HttpStatus.CREATED, HttpStatus.CONFLICT);
        }
        // Always resolve the id from the DB (robust against 409 retries and
        // response-shape changes).
        long tenantId = jdbcTemplate.queryForObject(
                "SELECT id FROM tenants WHERE name = ?", Long.class, tenantName);

        Integer userCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE phone = ?", Integer.class, phone);
        if (userCount == 0) {
            var userResp = postRaw(platformAdminToken, "/api/v1/admin/users", Map.of(
                    "phone", phone, "name", "守门-" + tenantName, "role", "OWNER",
                    "tenantId", tenantId, "password", initialPassword));
            assertThat(userResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        }
        // Admin-created users start with must_change_password=TRUE which gates
        // every business API — clear it (idempotent: initial password failing
        // to log in means the change already happened).
        var firstLogin = loginRaw(phone, initialPassword);
        if (firstLogin.getStatusCode() == HttpStatus.OK) {
            String initialToken = (String) ((Map<String, Object>) firstLogin.getBody().get("data"))
                    .get("accessToken");
            assertThat(putRaw(initialToken, "/api/v1/me/password", Map.of(
                    "oldPassword", initialPassword, "newPassword", changedPassword))
                    .getStatusCode()).as("clear must-change-password for " + phone).isEqualTo(HttpStatus.OK);
        }
        String ownerToken = login(phone, changedPassword);
        return new SyntheticTenant(tenantId, ownerToken);
    }

    /** ACTIVE premium subscription for a synthetic tenant (idempotent, V6 CHECK values). */
    private void seedSubscription(long tenantId) {
        Integer subCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM subscriptions WHERE tenant_id = ?", Integer.class, tenantId);
        if (subCount == 0) {
            jdbcTemplate.update(
                    "INSERT INTO subscriptions (tenant_id, tier, status, billing_model, "
                            + "billing_cycle, started_at, expires_at) VALUES "
                            + "(?, 'premium', 'active', 'direct', 'monthly', NOW(), NOW() + INTERVAL '365 days')",
                    tenantId);
        }
    }

    /** Farm through the real admin surface (initialises derived rows). */
    private long createFarm(String adminToken, long tenantId, String name) {
        List<Long> existingFarm = jdbcTemplate.queryForList(
                "SELECT id FROM farms WHERE tenant_id = ? AND name = ?", Long.class, tenantId, name);
        if (!existingFarm.isEmpty()) {
            return existingFarm.get(0);
        }
        var farmResp = postRaw(adminToken, "/api/v1/admin/farms", Map.of(
                "tenantId", tenantId, "name", name,
                "latitude", 37.0, "longitude", 122.0, "areaHectares", 10.0));
        assertThat(farmResp.getStatusCode()).as("create farm " + name).isEqualTo(HttpStatus.CREATED);
        return Long.parseLong((String) ((Map<String, Object>) farmResp.getBody().get("data")).get("id"));
    }

    // ── seed helpers (idempotent by business key) ─────────────────────

    /** First id matching the lookup, else the value produced by the creator. */
    private Long idempotent(String lookupSql, java.util.function.Supplier<Long> creator, Object... args) {
        List<Long> ids = jdbcTemplate.queryForList(lookupSql, Long.class, args);
        if (!ids.isEmpty()) {
            return ids.get(0);
        }
        return creator.get();
    }

    private Long createFence(String token, long farmId, String name) {
        return idempotent("SELECT id FROM fences WHERE name = ?", () -> {
            var resp = postRaw(token, "/api/v1/farms/" + farmId + "/fences", Map.of(
                    "name", name,
                    "vertices", List.of(Map.of("lat", 37.12, "lng", 122.65),
                            Map.of("lat", 37.13, "lng", 122.66),
                            Map.of("lat", 37.135, "lng", 122.67)),
                    "color", "#33CC66", "fenceType", "boundary", "shape", "rectangle"));
            assertWithBody(resp, "create fence " + name, HttpStatus.CREATED);
            return ((Number) ((Map<String, Object>) resp.getBody().get("data")).get("id")).longValue();
        }, name);
    }

    private Long createLivestock(String token, long farmId, String code) {
        return idempotent("SELECT id FROM livestock WHERE livestock_code = ?", () -> {
            var resp = postRaw(token, "/api/v1/farms/" + farmId + "/livestock", Map.of(
                    "livestockCode", code, "breed", "SIMMENTAL", "gender", "FEMALE",
                    "healthStatus", "HEALTHY"));
            assertWithBody(resp, "create livestock " + code, HttpStatus.CREATED);
            return ((Number) ((Map<String, Object>) resp.getBody().get("data")).get("id")).longValue();
        }, code);
    }

    private Long createActiveDevice(String token, long farmId, String code) {
        Long id = idempotent("SELECT id FROM devices WHERE device_code = ?", () -> {
            var resp = postRaw(token, "/api/v1/farms/" + farmId + "/devices", Map.of(
                    "deviceCode", code, "deviceType", "device_tracker", "serialNo", code + "-SN"));
            assertWithBody(resp, "register device " + code, HttpStatus.CREATED);
            return ((Number) ((Map<String, Object>) resp.getBody().get("data")).get("id")).longValue();
        }, code);
        var act = putRaw(token, "/api/v1/farms/" + farmId + "/devices/" + id + "/activate", Map.of());
        if (act.getStatusCode() != HttpStatus.OK) {
            // Activation calls the external agentic-platform registration
            // (needs a devEui-registered device), which is unreachable in the
            // journey container (AGENTIC_PLATFORM_REGISTRATION_FAILED → 502).
            // Activate the row directly so the ownership assertions under
            // test can proceed; the activate endpoint's own 200 branch is
            // still exercised separately on the already-ACTIVE one-shot
            // device in the devices test.
            jdbcTemplate.update(
                    "UPDATE devices SET status = 'ACTIVE', platform_device_id = ?, "
                            + "dev_eui = COALESCE(dev_eui, ?) WHERE id = ?",
                    9_000_000_000L + id, "70B3D5" + String.format("%010d", id), id);
        }
        return id;
    }

    private Long createInstallation(String token, long farmId, Long deviceId, Long livestockId) {
        return idempotent("SELECT id FROM installations WHERE device_id = ? AND removed_at IS NULL",
                () -> {
                    var resp = postRaw(token, "/api/v1/farms/" + farmId + "/installations",
                            Map.of("deviceId", deviceId, "livestockId", livestockId));
                    assertWithBody(resp, "install device " + deviceId, HttpStatus.CREATED);
                    return ((Number) ((Map<String, Object>) resp.getBody().get("data")).get("id")).longValue();
                }, deviceId);
    }

    private Long createLicense(String token, Long deviceId) {
        return idempotent("SELECT id FROM device_licenses WHERE device_id = ?", () -> {
            var resp = postRaw(token, "/api/v1/device-licenses", Map.of("deviceId", deviceId));
            assertWithBody(resp, "activate license for device " + deviceId, HttpStatus.CREATED);
            return ((Number) ((Map<String, Object>) resp.getBody().get("data")).get("id")).longValue();
        }, deviceId);
    }

    private Long insertAlert(long farmId, String message) {
        // status CHECK redefined by V26: ACTIVE / DISMISSED / AUTO_RESOLVED
        return idempotent("SELECT id FROM alerts WHERE message = ?", () ->
                jdbcTemplate.queryForObject(
                        "INSERT INTO alerts (farm_id, type, status, severity, message) "
                                + "VALUES (?, 'FENCE_BREACH', 'ACTIVE', 'WARNING', ?) RETURNING id",
                        Long.class, farmId, message), message);
    }

    private void assertWithBody(ResponseEntity<Map> resp, String what, HttpStatus expected) {
        assertThat(resp.getStatusCode())
                .as(what + " -> status=" + resp.getStatusCode() + " body=" + resp.getBody())
                .isEqualTo(expected);
    }

    private int fenceZoneCount(long farmId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM fence_zones WHERE farm_id = ?", Integer.class, farmId);
    }

    private String alertStatus(long alertId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM alerts WHERE id = ?", String.class, alertId);
    }

    private int alertReadStatusCount(long alertId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM alert_read_status WHERE alert_id = ?", Integer.class, alertId);
    }

    // ── fences (Task 1) ───────────────────────────────────────────────

    @Test @Order(10)
    @DisplayName("fences: own 200 / cross-farm 404 / cross-tenant 404; rejected PUT/DELETE leave fences intact")
    void fences() {
        // own
        assertOk(getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/fences/" + fA));
        // same-tenant other farm (B)
        assertError(getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/fences/" + fB),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
        // cross tenant (C)
        assertError(getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/fences/" + fC),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        // PUT happy path (one-shot fence; vertices required by update)
        var putOwn = putRaw(ownerToken, "/api/v1/farms/" + farmAId + "/fences/" + fAX,
                Map.of("name", "GATE60-A围栏-改名",
                        "vertices", List.of(Map.of("lat", 37.12, "lng", 122.65),
                                Map.of("lat", 37.13, "lng", 122.66),
                                Map.of("lat", 37.135, "lng", 122.67))));
        assertThat(putOwn.getStatusCode()).as("PUT own fence").isEqualTo(HttpStatus.OK);
        // PUT rejections + side effects
        assertThat(putRaw(ownerToken, "/api/v1/farms/" + farmAId + "/fences/" + fB,
                Map.of("name", "篡改")).getStatusCode())
                .as("PUT cross-farm fence must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(putRaw(ownerToken, "/api/v1/farms/" + farmAId + "/fences/" + fC,
                Map.of("name", "篡改")).getStatusCode())
                .as("PUT cross-tenant fence must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var fBAfter = getApi(platformAdminToken, "/api/v1/farms/" + farmBId + "/fences/" + fB);
        assertThat(fBAfter.get("name")).as("fB name unchanged").isEqualTo("GATE60-B围栏");
        var fCAfter = getApi(platformAdminToken, "/api/v1/farms/" + farmCId + "/fences/" + fC);
        assertThat(fCAfter.get("name")).as("fC name unchanged").isEqualTo("GATE60-C围栏");

        // DELETE happy path (one-shot fence)
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/" + farmAId + "/fences/" + fAD).getStatusCode())
                .as("DELETE own fence").isEqualTo(HttpStatus.OK);
        // DELETE rejections + side effects
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/" + farmAId + "/fences/" + fB).getStatusCode())
                .as("DELETE cross-farm fence must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/" + farmAId + "/fences/" + fC).getStatusCode())
                .as("DELETE cross-tenant fence must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertOk(getRaw(platformAdminToken, "/api/v1/farms/" + farmBId + "/fences/" + fB));
        assertOk(getRaw(platformAdminToken, "/api/v1/farms/" + farmCId + "/fences/" + fC));
    }

    // ── livestock (Task 1) ────────────────────────────────────────────

    @Test @Order(20)
    @DisplayName("livestock: own 200 / cross-farm 404 / cross-tenant 404; rejected PUT/DELETE leave profiles intact")
    void livestock() {
        assertOk(getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/livestock/" + lA));
        assertError(getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/livestock/" + lB),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
        assertError(getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/livestock/" + lC),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        var putOwn = putRaw(ownerToken, "/api/v1/farms/" + farmAId + "/livestock/" + lAX,
                Map.of("breed", "ANGUS"));
        assertThat(putOwn.getStatusCode()).as("PUT own livestock").isEqualTo(HttpStatus.OK);
        assertThat(putRaw(ownerToken, "/api/v1/farms/" + farmAId + "/livestock/" + lB,
                Map.of("breed", "ANGUS")).getStatusCode())
                .as("PUT cross-farm livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(putRaw(ownerToken, "/api/v1/farms/" + farmAId + "/livestock/" + lC,
                Map.of("breed", "ANGUS")).getStatusCode())
                .as("PUT cross-tenant livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(getApi(platformAdminToken, "/api/v1/farms/" + farmBId + "/livestock/" + lB).get("breed"))
                .as("lB breed unchanged").isEqualTo("SIMMENTAL");
        assertThat(getApi(platformAdminToken, "/api/v1/farms/" + farmCId + "/livestock/" + lC).get("breed"))
                .as("lC breed unchanged").isEqualTo("SIMMENTAL");

        assertThat(deleteRaw(ownerToken, "/api/v1/farms/" + farmAId + "/livestock/" + lAX).getStatusCode())
                .as("DELETE own livestock").isEqualTo(HttpStatus.OK);
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/" + farmAId + "/livestock/" + lB).getStatusCode())
                .as("DELETE cross-farm livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/" + farmAId + "/livestock/" + lC).getStatusCode())
                .as("DELETE cross-tenant livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertOk(getRaw(platformAdminToken, "/api/v1/farms/" + farmBId + "/livestock/" + lB));
        assertOk(getRaw(platformAdminToken, "/api/v1/farms/" + farmCId + "/livestock/" + lC));

        // movement-summary
        var own = getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/livestock/" + lA + "/movement-summary");
        assertThat(own.getStatusCode()).as("movement-summary own").isNotEqualTo(HttpStatus.NOT_FOUND);
        assertError(getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/livestock/" + lB + "/movement-summary"),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
        assertError(getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/livestock/" + lC + "/movement-summary"),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
    }

    // ── alerts (Task 2) ───────────────────────────────────────────────

    @Test @Order(30)
    @DisplayName("alerts: GET/read/dismiss/archive/acknowledge/handle own ok; cross-farm & cross-tenant 404; no state change")
    void alertSingleEndpoints() {
        String base = "/api/v1/farms/" + farmAId + "/alerts";
        // GET detail
        assertOk(getRaw(ownerToken, base + "/" + aA));
        assertError(getRaw(ownerToken, base + "/" + aB),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
        assertError(getRaw(ownerToken, base + "/" + aC),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        // read
        assertThat(postRaw(ownerToken, base + "/" + aA + "/read", Map.of()).getStatusCode())
                .as("read own alert").isEqualTo(HttpStatus.OK);
        assertThat(postRaw(ownerToken, base + "/" + aB + "/read", Map.of()).getStatusCode())
                .as("read cross-farm alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, base + "/" + aC + "/read", Map.of()).getStatusCode())
                .as("read cross-tenant alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(alertStatus(aB)).as("aB still ACTIVE").isEqualTo("ACTIVE");
        assertThat(alertReadStatusCount(aB)).as("aB has no read-status row").isZero();

        // dismiss
        assertThat(postRaw(ownerToken, base + "/" + aA2 + "/dismiss", Map.of()).getStatusCode())
                .as("dismiss own alert").isEqualTo(HttpStatus.OK);
        assertThat(postRaw(ownerToken, base + "/" + aB + "/dismiss", Map.of()).getStatusCode())
                .as("dismiss cross-farm alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, base + "/" + aC + "/dismiss", Map.of()).getStatusCode())
                .as("dismiss cross-tenant alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(alertStatus(aB)).as("aB still ACTIVE after dismiss attempt").isEqualTo("ACTIVE");
        assertThat(alertStatus(aC)).as("aC still ACTIVE after dismiss attempt").isEqualTo("ACTIVE");

        // archive
        assertThat(postRaw(ownerToken, base + "/" + aA3 + "/archive", Map.of()).getStatusCode())
                .as("archive own alert").isEqualTo(HttpStatus.OK);
        assertThat(postRaw(ownerToken, base + "/" + aB + "/archive", Map.of()).getStatusCode())
                .as("archive cross-farm alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, base + "/" + aC + "/archive", Map.of()).getStatusCode())
                .as("archive cross-tenant alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(alertStatus(aB)).isEqualTo("ACTIVE");
        assertThat(alertStatus(aC)).isEqualTo("ACTIVE");

        // acknowledge / handle (deprecated delegates — same guard)
        assertThat(postRaw(ownerToken, base + "/" + aA4 + "/acknowledge", Map.of()).getStatusCode())
                .as("acknowledge own alert").isEqualTo(HttpStatus.OK);
        assertThat(postRaw(ownerToken, base + "/" + aB + "/acknowledge", Map.of()).getStatusCode())
                .as("acknowledge cross-farm alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, base + "/" + aA5 + "/handle", Map.of()).getStatusCode())
                .as("handle own alert").isEqualTo(HttpStatus.OK);
        assertThat(postRaw(ownerToken, base + "/" + aB + "/handle", Map.of()).getStatusCode())
                .as("handle cross-farm alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, base + "/" + aC + "/acknowledge", Map.of()).getStatusCode())
                .as("acknowledge cross-tenant alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, base + "/" + aC + "/handle", Map.of()).getStatusCode())
                .as("handle cross-tenant alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(alertStatus(aC)).isEqualTo("ACTIVE");
    }

    @Test @Order(31)
    @DisplayName("alert batches: all-same-farm ok; one foreign id → 404 and NOTHING changes")
    void alertBatches() {
        String base = "/api/v1/farms/" + farmAId + "/alerts";
        // happy paths
        var batchRead = postRaw(ownerToken, base + "/batch-read",
                Map.of("alertIds", List.of(String.valueOf(aA6), String.valueOf(aA7))));
        assertThat(batchRead.getStatusCode()).as("batch-read own alerts").isEqualTo(HttpStatus.OK);
        var batchDismiss = postRaw(ownerToken, base + "/batch-dismiss",
                Map.of("alertIds", List.of(String.valueOf(aA8))));
        assertThat(batchDismiss.getStatusCode()).as("batch-dismiss own alert").isEqualTo(HttpStatus.OK);
        var batchHandle = postRaw(ownerToken, base + "/batch-handle",
                Map.of("alertIds", List.of(String.valueOf(aA9))));
        assertThat(batchHandle.getStatusCode()).as("batch-handle own alert").isEqualTo(HttpStatus.OK);

        // mixed batches: own + cross-farm + cross-tenant ids → whole batch 404
        List<Long> snapshotIds = List.of(aA6, aA7, aA8, aA9, aB, aC);
        String placeholders = String.join(",", snapshotIds.stream().map(id -> "?").toList());
        String snapshotSql = "SELECT id, status FROM alerts WHERE id IN (" + placeholders + ")";
        Map<Long, String> before = new HashMap<>();
        org.springframework.jdbc.core.RowCallbackHandler snapshotCollector =
                rs -> before.put(rs.getLong(1), rs.getString(2));
        jdbcTemplate.query(snapshotSql, snapshotCollector, snapshotIds.toArray());

        var mixedRead = postRaw(ownerToken, base + "/batch-read",
                Map.of("alertIds", List.of(String.valueOf(aA6), String.valueOf(aB), String.valueOf(aC))));
        assertThat(mixedRead.getStatusCode())
                .as("batch-read with cross-farm id must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var mixedDismiss = postRaw(ownerToken, base + "/batch-dismiss",
                Map.of("alertIds", List.of(String.valueOf(aA7), String.valueOf(aC))));
        assertThat(mixedDismiss.getStatusCode())
                .as("batch-dismiss with cross-tenant id must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var mixedHandle = postRaw(ownerToken, base + "/batch-handle",
                Map.of("alertIds", List.of(String.valueOf(aA8), String.valueOf(aB))));
        assertThat(mixedHandle.getStatusCode())
                .as("batch-handle with cross-farm id must 404").isEqualTo(HttpStatus.NOT_FOUND);

        // nothing changed anywhere
        org.springframework.jdbc.core.ResultSetExtractor<Map<Long, String>> afterExtractor = rs -> {
            Map<Long, String> m = new HashMap<>();
            while (rs.next()) {
                m.put(rs.getLong(1), rs.getString(2));
            }
            return m;
        };
        Map<Long, String> after = jdbcTemplate.query(snapshotSql, afterExtractor, snapshotIds.toArray());
        assertThat(after).as("no alert status changed by rejected batches").isEqualTo(before);
    }

    // ── devices (Task 3) ──────────────────────────────────────────────

    @Test @Order(40)
    @DisplayName("devices: own ok; cross-tenant 404 on all 7; rejected writes leave the foreign device intact")
    void devices() {
        assertOk(getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/devices/" + dA));
        assertError(getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/devices/" + dC),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        var putOwn = putRaw(ownerToken, "/api/v1/farms/" + farmAId + "/devices/" + dA,
                Map.of("deviceCode", "GATE60-DA"));
        assertThat(putOwn.getStatusCode()).as("PUT own device").isEqualTo(HttpStatus.OK);
        assertThat(putRaw(ownerToken, "/api/v1/farms/" + farmAId + "/devices/" + dC,
                Map.of("deviceCode", "GATE60-DC")).getStatusCode())
                .as("PUT cross-tenant device must 404").isEqualTo(HttpStatus.NOT_FOUND);

        // GET health
        var ownHealth = getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/devices/" + dA + "/health");
        assertThat(ownHealth.getStatusCode()).as("health own device").isNotEqualTo(HttpStatus.NOT_FOUND);
        assertError(getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/devices/" + dC + "/health"),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        // activate / register-platform / decommission / delete happy path on the one-shot device
        assertThat(putRaw(ownerToken, "/api/v1/farms/" + farmAId + "/devices/" + dAX + "/activate", Map.of()).getStatusCode())
                .as("activate own device (idempotent already-ACTIVE 200)")
                .isEqualTo(HttpStatus.OK);
        assertThat(postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/devices/" + dAX + "/register-platform", Map.of()).getStatusCode())
                .as("register-platform own device").isNotEqualTo(HttpStatus.NOT_FOUND);
        assertThat(putRaw(ownerToken, "/api/v1/farms/" + farmAId + "/devices/" + dAX + "/decommission", Map.of()).getStatusCode())
                .as("decommission own device").isEqualTo(HttpStatus.OK);
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/" + farmAId + "/devices/" + dAX).getStatusCode())
                .as("DELETE own device").isEqualTo(HttpStatus.OK);

        // cross-tenant rejections + side effects (dC stays ACTIVE)
        assertThat(putRaw(ownerToken, "/api/v1/farms/" + farmAId + "/devices/" + dC + "/activate", Map.of()).getStatusCode())
                .as("activate cross-tenant device must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/devices/" + dC + "/register-platform", Map.of()).getStatusCode())
                .as("register-platform cross-tenant device must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(putRaw(ownerToken, "/api/v1/farms/" + farmAId + "/devices/" + dC + "/decommission", Map.of()).getStatusCode())
                .as("decommission cross-tenant device must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/" + farmAId + "/devices/" + dC).getStatusCode())
                .as("DELETE cross-tenant device must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var dCAfter = getApi(platformAdminToken, "/api/v1/farms/" + farmCId + "/devices/" + dC);
        assertThat(dCAfter.get("status")).as("dC still ACTIVE").isEqualTo("ACTIVE");
    }

    // ── installations (Task 3) ────────────────────────────────────────

    @Test @Order(50)
    @DisplayName("installations: own ok; foreign device/livestock combos 404; rejected uninstall leaves binding")
    void installations() {
        assertOk(getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/installations/" + iA));
        assertError(getRaw(ownerToken, "/api/v1/farms/" + farmAId + "/installations/" + iC),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        // POST combinations
        var foreignDevice = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/installations",
                Map.of("deviceId", dC, "livestockId", lA));
        assertThat(foreignDevice.getStatusCode())
                .as("install cross-tenant device must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var foreignLivestock = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/installations",
                Map.of("deviceId", dA, "livestockId", lB));
        assertThat(foreignLivestock.getStatusCode())
                .as("install onto cross-farm livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var bothForeign = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/installations",
                Map.of("deviceId", dC, "livestockId", lB));
        assertThat(bothForeign.getStatusCode())
                .as("install both-foreign must 404").isEqualTo(HttpStatus.NOT_FOUND);
        Integer lAInstallCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM installations WHERE livestock_id = ? AND removed_at IS NULL",
                Integer.class, lA);
        assertThat(lAInstallCount).as("lA active installations unchanged").isEqualTo(1);

        // missing ids answer 400 before the guards (bad request, not a 500)
        var missingDevice = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/installations",
                Map.of("livestockId", lA));
        assertThat(missingDevice.getStatusCode())
                .as("install without deviceId must 400").isEqualTo(HttpStatus.BAD_REQUEST);
        var missingLivestock = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/installations",
                Map.of("deviceId", dA));
        assertThat(missingLivestock.getStatusCode())
                .as("install without livestockId must 400").isEqualTo(HttpStatus.BAD_REQUEST);

        // uninstall happy path (one-shot binding)
        assertThat(putRaw(ownerToken, "/api/v1/farms/" + farmAId + "/installations/" + iAX + "/uninstall", Map.of()).getStatusCode())
                .as("uninstall own installation").isEqualTo(HttpStatus.OK);
        // uninstall rejection + side effect (iC stays active)
        assertThat(putRaw(ownerToken, "/api/v1/farms/" + farmAId + "/installations/" + iC + "/uninstall", Map.of()).getStatusCode())
                .as("uninstall cross-tenant installation must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var iCAfter = getApi(platformAdminToken, "/api/v1/farms/" + farmCId + "/installations/" + iC);
        assertThat(iCAfter.get("removedAt")).as("iC still installed").isNull();
    }

    // ── telemetry (Task 3, body id) ───────────────────────────────────

    @Test @Order(60)
    @DisplayName("telemetry: own device ok; cross-tenant device 404 and nothing is written")
    void telemetry() {
        var own = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/telemetry", Map.of(
                "deviceId", dA,
                "readings", List.of(Map.of("temperature", 38.7,
                        "recordedAt", java.time.Instant.now().toString()))));
        assertThat(own.getStatusCode()).as("telemetry own device").isEqualTo(HttpStatus.OK);

        Integer dCRowsBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM device_telemetry_logs WHERE device_id = ?", Integer.class, dC);
        var foreign = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/telemetry", Map.of(
                "deviceId", dC,
                "readings", List.of(Map.of("temperature", 40.0,
                        "recordedAt", java.time.Instant.now().toString()))));
        assertThat(foreign.getStatusCode())
                .as("telemetry cross-tenant device must 404").isEqualTo(HttpStatus.NOT_FOUND);
        Integer dCRowsAfter = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM device_telemetry_logs WHERE device_id = ?", Integer.class, dC);
        assertThat(dCRowsAfter).as("no telemetry rows written for dC").isEqualTo(dCRowsBefore);
    }

    // ── device licenses (Task 3) ──────────────────────────────────────

    @Test @Order(70)
    @DisplayName("device licenses: own detail ok; cross-tenant 404 and license stays ACTIVE; no squatting")
    void deviceLicenses() {
        assertOk(getRaw(ownerToken, "/api/v1/device-licenses/" + licA));
        assertError(getRaw(ownerToken, "/api/v1/device-licenses/" + licC),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        // KNOWN ISSUE (pinned, fix tracked separately): PUT
        // /device-licenses/{id}/revoke answers 409 via the
        // DataIntegrityViolationException safety net even though the license
        // row is ACTIVE in the DB. Root cause: DeviceLicenseMapper
        // .toJpaEntity drops createdAt, so the merge UPDATE sets created_at
        // = NULL against the NOT NULL constraint (reported from this very
        // journey's WARN output). The endpoint's own 200 path is covered by
        // DeviceLicenseControllerTest. When the mapper fix lands, flip this
        // to assert 200 + status REVOKED.
        var revokeOwn = putRaw(ownerToken, "/api/v1/device-licenses/" + licA + "/revoke", Map.of());
        assertThat(revokeOwn.getStatusCode())
                .as("revoke own license (pinned mapper bug) -> status=" + revokeOwn.getStatusCode()
                        + " body=" + revokeOwn.getBody())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(revokeOwn.getBody().get("code"))
                .as("revoke own license error code").isEqualTo("STATE_CONFLICT");
        String licAStatusAfter = jdbcTemplate.queryForObject(
                "SELECT status FROM device_licenses WHERE id = ?", String.class, licA);
        assertThat(licAStatusAfter).as("licA row untouched (still ACTIVE until mapper fix)")
                .isEqualTo("ACTIVE");

        // License-squatting: tenant 2 must not activate a license for
        // tenant 3's license-less device (dCB) — the globally unique
        // device_id slot would lock the real owner out. A fresh device is
        // used because an existing lic/dC pair would hit the unique
        // constraint before the guard fires.
        var squat = postRaw(ownerToken, "/api/v1/device-licenses", Map.of("deviceId", dCB));
        assertThat(squat.getStatusCode())
                .as("tenant-2 license activation for tenant-3 device must 404")
                .isEqualTo(HttpStatus.NOT_FOUND);
        Integer dCBLicenseRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM device_licenses WHERE device_id = ?", Integer.class, dCB);
        assertThat(dCBLicenseRows).as("no license row squatted for dCB").isZero();
        // the real owner still activates freely — slot not squatted
        Long licCB = createLicense(owner3Token, dCB);
        assertThat(licCB).as("owner3 activates dCB after the rejected squat").isNotNull();

        var licCAfter = getApi(platformAdminToken, "/api/v1/device-licenses/" + licC);
        assertThat(licCAfter.get("status")).as("licC still ACTIVE").isEqualTo("ACTIVE");
    }

    // ── epidemic marks (Task 4) ───────────────────────────────────────

    @Test @Order(80)
    @DisplayName("epidemic marks: mark/unmark own ok; cross-farm & cross-tenant 404; marks survive rejection")
    void epidemicMarks() {
        // mark own (one-shot animal)
        var markOwn = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/health/epidemic/mark",
                Map.of("livestockId", lAX3, "diseaseType", "口蹄疫疑似", "windowHours", 72));
        assertThat(markOwn.getStatusCode()).as("mark own livestock").isEqualTo(HttpStatus.OK);

        // mark rejections
        assertThat(postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/health/epidemic/mark",
                Map.of("livestockId", lB, "diseaseType", "口蹄疫疑似")).getStatusCode())
                .as("mark cross-farm livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/health/epidemic/mark",
                Map.of("livestockId", lC, "diseaseType", "口蹄疫疑似")).getStatusCode())
                .as("mark cross-tenant livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);

        // unmark happy path
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/" + farmAId + "/health/epidemic/mark/" + lAX3).getStatusCode())
                .as("unmark own livestock").isEqualTo(HttpStatus.OK);

        // unmark rejections — including own animal addressed via farm B's path
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/" + farmAId + "/health/epidemic/mark/" + lB).getStatusCode())
                .as("unmark cross-farm livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/" + farmAId + "/health/epidemic/mark/" + lC).getStatusCode())
                .as("unmark cross-tenant livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/" + farmBId + "/health/epidemic/mark/" + lA).getStatusCode())
                .as("unmark own livestock via foreign farm path must 404").isEqualTo(HttpStatus.NOT_FOUND);

        // Foreign animals must carry no epidemic marks written by the rejected
        // calls (they were never marked, so the count must stay zero).
        Integer foreignMarks = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM contact_traces WHERE from_livestock_id IN (?, ?) "
                        + "AND disease_type IS NOT NULL", Integer.class, lB, lC);
        assertThat(foreignMarks).as("foreign livestock carry no marks").isZero();
        // Business state intact: re-marking LA through its own farm still works.
        var remark = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/health/epidemic/mark",
                Map.of("livestockId", lA, "diseaseType", "牛结核疑似", "windowHours", 72));
        assertThat(remark.getStatusCode())
                .as("re-mark own livestock after rejections").isEqualTo(HttpStatus.OK);
    }

    // ── fence zones (Task 4, body id) ─────────────────────────────────

    @Test @Order(90)
    @DisplayName("fence zones: create on own fence ok; foreign fenceId 404 and no row inserted")
    void fenceZones() {
        int farmABefore = fenceZoneCount(farmAId);
        int farmBBefore = fenceZoneCount(farmBId);

        var own = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/fence-zones", Map.of(
                "fenceId", fA, "name", "GATE60-饮水区", "zoneType", "water",
                "vertices", List.of(Map.of("lat", 37.13, "lng", 122.66))));
        assertThat(own.getStatusCode()).as("create zone on own fence").isEqualTo(HttpStatus.CREATED);

        var foreign = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/fence-zones", Map.of(
                "fenceId", fB, "name", "越权分区", "zoneType", "rest",
                "vertices", List.of(Map.of("lat", 37.13, "lng", 122.66))));
        assertThat(foreign.getStatusCode())
                .as("create zone on cross-farm fence must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var foreignTenant = postRaw(ownerToken, "/api/v1/farms/" + farmAId + "/fence-zones", Map.of(
                "fenceId", fC, "name", "越权分区", "zoneType", "rest",
                "vertices", List.of(Map.of("lat", 37.13, "lng", 122.66))));
        assertThat(foreignTenant.getStatusCode())
                .as("create zone on cross-tenant fence must 404").isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(fenceZoneCount(farmAId)).as("farmA zone count +1 only").isEqualTo(farmABefore + 1);
        assertThat(fenceZoneCount(farmBId)).as("farmB has no zones").isEqualTo(farmBBefore);
    }

    // ── gateway marking (Task 4, visibility semantics) ────────────────

    @Test @Order(100)
    @DisplayName("gateway marking: discovered gateway 200; unknown gateway 404")
    void gatewayMarking() {
        // the seed telemetry introduced gw-gate60-visible through dA → discoverable
        var visible = putRaw(ownerToken,
                "/api/v1/farms/" + farmAId + "/gateways/gw-gate60-visible/position",
                Map.of("latitude", 37.12, "longitude", 122.65));
        assertThat(visible.getStatusCode())
                .as("mark a gateway the farm's devices talk to").isEqualTo(HttpStatus.OK);

        var neverSeen = putRaw(ownerToken,
                "/api/v1/farms/" + farmAId + "/gateways/gw-never-seen-anywhere/position",
                Map.of("latitude", 37.12, "longitude", 122.65));
        assertThat(neverSeen.getStatusCode())
                .as("mark a gateway outside the discovery window must 404")
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ── platform admin direct login (by design cross-tenant) ─────────

    @Test @Order(110)
    @DisplayName("platform admin direct login: reads/writes tenant-3 one-shot resources unchanged")
    void platformAdminDirectLoginKeepsWorking() {
        assertOk(getRaw(platformAdminToken, "/api/v1/farms/" + farmCId + "/fences/" + fCX));
        var write = putRaw(platformAdminToken, "/api/v1/farms/" + farmCId + "/fences/" + fCX,
                Map.of("name", "GATE60-C围栏-一次性-管理员已读",
                        "vertices", List.of(Map.of("lat", 37.12, "lng", 122.65),
                                Map.of("lat", 37.13, "lng", 122.66),
                                Map.of("lat", 37.135, "lng", 122.67))));
        assertThat(write.getStatusCode())
                .as("platform admin can write tenant-3 fence (by design)").isEqualTo(HttpStatus.OK);
        assertOk(getRaw(platformAdminToken, "/api/v1/farms/" + farmAId + "/fences/" + fA));
    }

    // ── cleanup (best-effort, never fatal) ────────────────────────────

    @AfterAll
    void cleanupGate60Data() {
        // one-shot fixtures through the real delete endpoints (already-deleted
        // or never-created ids answer 404 and are skipped)
        try {
            deleteViaApi(owner3Token, farmCId, "/fences/", fCX);
        } catch (Exception e) {
            System.err.println("[GATE60] cleanup skip: " + e);
        }
        try {
            deleteViaApi(owner3Token, farmCId, "/devices/", dCB);
        } catch (Exception e) {
            System.err.println("[GATE60] cleanup skip: " + e);
        }
        try {
            deleteViaApi(ownerToken, farmAId, "/livestock/", lAX2);
            deleteViaApi(ownerToken, farmAId, "/livestock/", lAX3);
        } catch (Exception e) {
            System.err.println("[GATE60] cleanup skip: " + e);
        }
        try {
            deleteViaApi(ownerToken, farmAId, "/devices/", dAX2);
            deleteViaApi(ownerToken, farmAId, "/devices/", dAX3);
        } catch (Exception e) {
            System.err.println("[GATE60] cleanup skip: " + e);
        }

        // GATE60-prefixed rows via JDBC (order matters for FKs)
        try {
            jdbcTemplate.update("DELETE FROM alert_read_status WHERE alert_id IN "
                    + "(SELECT id FROM alerts WHERE message LIKE 'GATE60-%')");
            jdbcTemplate.update("DELETE FROM alerts WHERE message LIKE 'GATE60-%'");
            jdbcTemplate.update("DELETE FROM contact_traces WHERE "
                    + "from_livestock_id IN (SELECT id FROM livestock WHERE livestock_code LIKE 'GATE60-%') "
                    + "OR to_livestock_id IN (SELECT id FROM livestock WHERE livestock_code LIKE 'GATE60-%')");
            jdbcTemplate.update("DELETE FROM fence_zones WHERE name LIKE 'GATE60-%'");
            jdbcTemplate.update("DELETE FROM device_licenses WHERE device_id IN "
                    + "(SELECT id FROM devices WHERE device_code LIKE 'GATE60-%')");
            jdbcTemplate.update("DELETE FROM installations WHERE device_id IN "
                    + "(SELECT id FROM devices WHERE device_code LIKE 'GATE60-%')");
            jdbcTemplate.update("DELETE FROM device_telemetry_logs WHERE device_id IN "
                    + "(SELECT id FROM devices WHERE device_code LIKE 'GATE60-%')");
        } catch (Exception e) {
            System.err.println("[GATE60] JDBC cleanup failed (non-fatal): " + e);
        }
        // The two synthetic tenants and their primary resources stay (same
        // convention as TenantOnboardingJourneyTest); see the class javadoc.
    }

    /** Best-effort DELETE via the API; 404 (already gone) is fine. */
    private void deleteViaApi(String token, long farmId, String resourcePath, Long id) {
        if (id == null) {
            return;
        }
        deleteRaw(token, "/api/v1/farms/" + farmId + resourcePath + id);
    }
}
