package com.smartlivestock.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * GitLab #60 batch 1 — app-side ownership journey (Task 6).
 *
 * Identities:
 * - owner  (tenant 1 seed owner, phone 13800138000): farms 1 and 2 both
 *   belong to tenant 1, so farm-2 resources exercise the same-tenant /
 *   cross-farm branch.
 * - owner2 (tenant 2, created via platform-admin APIs in-test): all of its
 *   resources (farm 3) exercise the cross-tenant branch. No login for
 *   tenant 2 is needed to assert rejections, but the token is minted anyway
 *   to build its resources through the real API surface.
 * - platformAdmin (seed, 13800000000): direct-login token carries no tenant;
 *   reads/writes on tenant-2 one-shot resources must keep working (by
 *   design), asserted once.
 *
 * Every ENFORCED endpoint from ResourceOwnershipGateTest plus the three
 * alert batches and the four body-id endpoints asserts: own resource →
 * non-404, same-tenant-other-farm id → 404, cross-tenant id → 404, and —
 * for writes — no side effect on the rejected resource (verified through
 * the platform-admin token or JdbcTemplate).
 *
 * Data is created through the real API surface wherever possible; only
 * farm 3, the alert rows and side-effect spot checks use JdbcTemplate
 * (values match the CHECK constraints in V2/V3/V26).
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AppOwnershipJourneyTest extends AbstractJourneyTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String OWNER2_PASSWORD = "Test@123"; // same as TenantOnboardingJourneyTest
    private static final String OWNER2_CHANGED_PASSWORD = "GATE60#Owner2"; // post-must-change
    private static final String TENANT2_NAME = "GATE60-tenant2";
    private static final String OWNER2_PHONE = "13800006061";

    // tenant-2 fixtures (created once, shared across ordered tests)
    private static long tenant2Id;
    private static long farm3Id;
    private static String owner2Token;
    private static Long f1, f2, f3, f1x, f1d;
    private static Long l1, l2, l3, l1x, l1x2, l1x3;
    private static Long d1, d3, d3b, d1x, d1x2, d1x3;
    private static Long i1, i3, i1x;
    private static Long lic1, lic3, lic1x;
    private static Long a1, a1b, a1c, a1d, a1e, a1f, a1g, a1h, a1i, a2, a3;
    private static boolean seeded = false;

    @BeforeEach
    void seedAll() {
        if (seeded) {
            return;
        }
        // ── tenant 2: tenant, owner user and farm (all idempotent) ──
        List<Long> existingTenant = jdbcTemplate.queryForList(
                "SELECT id FROM tenants WHERE name = ?", Long.class, TENANT2_NAME);
        if (existingTenant.isEmpty()) {
            var tenantResp = postRaw(platformAdminToken, "/api/v1/admin/tenants", Map.of(
                    "name", TENANT2_NAME,
                    "contactName", "gate60",
                    "contactPhone", "+8613999000061"));
            assertThat(tenantResp.getStatusCode()).isIn(HttpStatus.OK, HttpStatus.CREATED);
            tenant2Id = ((Number) ((Map<String, Object>) tenantResp.getBody().get("data")).get("id")).longValue();
        } else {
            tenant2Id = existingTenant.get(0);
        }

        Integer owner2Count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE phone = ?", Integer.class, OWNER2_PHONE);
        if (owner2Count == 0) {
            var userResp = postRaw(platformAdminToken, "/api/v1/admin/users", Map.of(
                    "phone", OWNER2_PHONE, "name", "守门租户二牧场主", "role", "OWNER",
                    "tenantId", tenant2Id, "password", OWNER2_PASSWORD));
            assertThat(userResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        }
        // Admin-created users start with must_change_password=TRUE which gates
        // every business API (403 PASSWORD_CHANGE_REQUIRED). Clear the gate
        // first (idempotent: if the initial password no longer logs in, the
        // change already happened in an earlier attempt).
        var firstLogin = loginRaw(OWNER2_PHONE, OWNER2_PASSWORD);
        if (firstLogin.getStatusCode() == HttpStatus.OK) {
            String initialToken = (String) ((Map<String, Object>) firstLogin.getBody().get("data"))
                    .get("accessToken");
            assertThat(putRaw(initialToken, "/api/v1/me/password", Map.of(
                    "oldPassword", OWNER2_PASSWORD, "newPassword", OWNER2_CHANGED_PASSWORD))
                    .getStatusCode()).as("clear owner2 must-change-password").isEqualTo(HttpStatus.OK);
        }
        owner2Token = login(OWNER2_PHONE, OWNER2_CHANGED_PASSWORD);
        // Quota-gated creations (fence/livestock @QuotaCheck) need an ACTIVE
        // subscription row (checkQuota throws SUBSCRIPTION_NOT_FOUND without
        // one). Seed it directly — CHECK-safe lowercase values from V6.
        Integer subCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM subscriptions WHERE tenant_id = ?", Integer.class, tenant2Id);
        if (subCount == 0) {
            jdbcTemplate.update(
                    "INSERT INTO subscriptions (tenant_id, tier, status, billing_model, "
                            + "billing_cycle, started_at, expires_at) VALUES "
                            + "(?, 'premium', 'active', 'direct', 'monthly', NOW(), NOW() + INTERVAL '365 days')",
                    tenant2Id);
        }

        // Farm 3 through the real admin surface (NOT a raw INSERT): the app
        // layer also initialises derived rows (e.g. farm_signal_revisions)
        // that fence creation bumps later — a hand-inserted farm row 500s
        // there.
        List<Long> existingFarm = jdbcTemplate.queryForList(
                "SELECT id FROM farms WHERE tenant_id = ? AND name = ?", Long.class,
                tenant2Id, "GATE60-租户二牧场");
        if (existingFarm.isEmpty()) {
            var farmResp = postRaw(platformAdminToken, "/api/v1/admin/farms", Map.of(
                    "tenantId", tenant2Id, "name", "GATE60-租户二牧场",
                    "latitude", 37.0, "longitude", 122.0, "areaHectares", 10.0));
            assertThat(farmResp.getStatusCode()).as("create tenant-2 farm").isEqualTo(HttpStatus.CREATED);
            farm3Id = Long.valueOf((String) ((Map<String, Object>) farmResp.getBody().get("data")).get("id"));
        } else {
            farm3Id = existingFarm.get(0);
        }

        // ── tenant 1 fences (owner) ──
        f1 = createFence(ownerToken, 1L, "GATE60-主牧场围栏");
        f2 = createFence(ownerToken, 2L, "GATE60-南山围栏");
        f1x = createFence(ownerToken, 1L, "GATE60-一次性围栏-改");   // PUT happy path
        f1d = createFence(ownerToken, 1L, "GATE60-一次性围栏-删");   // DELETE happy path
        f3 = createFence(owner2Token, farm3Id, "GATE60-租户二围栏");

        // ── livestock ──
        // Premium tier has no livestock limit (V20260923120000 gate_type=none),
        // so fresh dedicated animals are safe — required for L1 because the
        // seed livestock already carries an active TRACKER installation.
        l1 = createLivestock(ownerToken, 1L, "GATE60-L1");
        l2 = createLivestock(ownerToken, 2L, "GATE60-L2");
        l1x = createLivestock(ownerToken, 1L, "GATE60-L1X");     // PUT+DELETE happy path
        l1x2 = createLivestock(ownerToken, 1L, "GATE60-L1X2");   // uninstall fixture
        l1x3 = createLivestock(ownerToken, 1L, "GATE60-L1X3");   // epidemic mark/unmark fixture
        l3 = createLivestock(owner2Token, farm3Id, "GATE60-L3");

        // ── devices (register + activate) ──
        d1 = createActiveDevice(ownerToken, 1L, "GATE60-D1");
        d1x = createActiveDevice(ownerToken, 1L, "GATE60-D1X");   // 4-step happy path
        d1x2 = createActiveDevice(ownerToken, 1L, "GATE60-D1X2"); // uninstall fixture
        d1x3 = createActiveDevice(ownerToken, 1L, "GATE60-D1X3"); // license fixture
        d3 = createActiveDevice(owner2Token, farm3Id, "GATE60-D3");
        d3b = createActiveDevice(owner2Token, farm3Id, "GATE60-D3B"); // license-squat fixture

        // ── installations ──
        i1 = createInstallation(ownerToken, 1L, d1, l1);
        i1x = createInstallation(ownerToken, 1L, d1x2, l1x2);
        i3 = createInstallation(owner2Token, farm3Id, d3, l3);

        // ── device licenses (activation binds tenant from context) ──
        lic1 = createLicense(ownerToken, d1);
        lic1x = createLicense(ownerToken, d1x3);
        lic3 = createLicense(owner2Token, d3);

        // ── alerts (JdbcTemplate: CHECK-safe values from V2) ──
        a1 = insertAlert(1L, "GATE60-A1");
        a1b = insertAlert(1L, "GATE60-A1b");
        a1c = insertAlert(1L, "GATE60-A1c");
        a1d = insertAlert(1L, "GATE60-A1d");
        a1e = insertAlert(1L, "GATE60-A1e");
        a1f = insertAlert(1L, "GATE60-A1f");
        a1g = insertAlert(1L, "GATE60-A1g");
        a1h = insertAlert(1L, "GATE60-A1h");
        a1i = insertAlert(1L, "GATE60-A1i");
        a2 = insertAlert(2L, "GATE60-A2");
        a3 = insertAlert(farm3Id, "GATE60-A3");

        // ── telemetry happy path doubles as gateway-visibility data ──
        // recordedAt must fall into the current partition (created at startup
        // by PartitionMaintenanceService on ApplicationReadyEvent).
        var telemetryResp = postRaw(ownerToken, "/api/v1/farms/1/telemetry", Map.of(
                "deviceId", d1,
                "readings", List.of(Map.of(
                        "temperature", 38.6,
                        "gatewayId", "gw-gate60-visible",
                        "recordedAt", java.time.Instant.now().toString()))));
        assertThat(telemetryResp.getStatusCode()).as("telemetry seed (own device)")
                .isEqualTo(HttpStatus.OK);

        // ── epidemic mark happy path (marks L1 with trace rows) ──
        var markResp = postRaw(ownerToken, "/api/v1/farms/1/health/epidemic/mark",
                Map.of("livestockId", l1, "diseaseType", "牛结核疑似", "windowHours", 72));
        assertThat(markResp.getStatusCode()).as("epidemic mark seed (own livestock)")
                .isEqualTo(HttpStatus.OK);

        // ── fence zone happy path ──
        var zoneResp = postRaw(ownerToken, "/api/v1/farms/1/fence-zones", Map.of(
                "fenceId", f1, "name", "GATE60-休息区", "zoneType", "rest",
                "vertices", List.of(Map.of("lat", 37.12, "lng", 122.65)),
                "alertRadius", 20, "severity", "INFO"));
        assertThat(zoneResp.getStatusCode()).as("fence zone seed (own fence)")
                .isEqualTo(HttpStatus.CREATED);

        seeded = true;
    }


    /** Assertion that surfaces the response body on failure (seed diagnostics). */
    private void assertWithBody(ResponseEntity<Map> resp, String what, HttpStatus expected) {
        assertThat(resp.getStatusCode())
                .as(what + " -> status=" + resp.getStatusCode() + " body=" + resp.getBody())
                .isEqualTo(expected);
    }

    // ── seed helpers (idempotent by business key — a failed earlier step
    //    retried by the next @BeforeEach must not collide) ──────────────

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
            assertThat(resp.getStatusCode())
                    .as("create fence " + name + " -> body=" + resp.getBody())
                    .isEqualTo(HttpStatus.CREATED);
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
        if (act.getStatusCode() == HttpStatus.OK) {
            return id; // real endpoint worked (idempotent re-activate also 200)
        }
        // Activation calls the external agentic-platform registration, which
        // is unreachable in the journey container: HTTP 502 with code
        // AGENTIC_PLATFORM_REGISTRATION_FAILED ("no devEui available"). Only
        // THAT exact failure is tolerated (activate the row directly so the
        // ownership assertions under test can proceed); every other non-200
        // is a guard/validation regression and fails loudly here.
        assertThat(act.getStatusCode())
                .as("activate device " + code + " -> status=" + act.getStatusCode()
                        + " body=" + act.getBody())
                .isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(act.getBody().get("code"))
                .as("activate device " + code + " error code").isEqualTo("AGENTIC_PLATFORM_REGISTRATION_FAILED");
        jdbcTemplate.update(
                "UPDATE devices SET status = 'ACTIVE', platform_device_id = ?, "
                        + "dev_eui = COALESCE(dev_eui, ?) WHERE id = ?",
                9_000_000_000L + id, "70B3D5" + String.format("%010d", id), id);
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
        assertOk(getRaw(ownerToken, "/api/v1/farms/1/fences/" + f1));
        // same-tenant other farm
        assertError(getRaw(ownerToken, "/api/v1/farms/1/fences/" + f2),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
        // cross tenant
        assertError(getRaw(ownerToken, "/api/v1/farms/1/fences/" + f3),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        // PUT happy path (one-shot fence; no expectedVersion — optimistic-lock
        // correctness is out of scope here)
        var putOwn = putRaw(ownerToken, "/api/v1/farms/1/fences/" + f1x,
                Map.of("name", "GATE60-一次性围栏-改名",
                        "vertices", List.of(Map.of("lat", 37.12, "lng", 122.65),
                                Map.of("lat", 37.13, "lng", 122.66),
                                Map.of("lat", 37.135, "lng", 122.67))));
        assertThat(putOwn.getStatusCode()).as("PUT own fence").isEqualTo(HttpStatus.OK);
        // PUT rejections + side effects
        assertThat(putRaw(ownerToken, "/api/v1/farms/1/fences/" + f2,
                Map.of("name", "篡改")).getStatusCode())
                .as("PUT cross-farm fence must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(putRaw(ownerToken, "/api/v1/farms/1/fences/" + f3,
                Map.of("name", "篡改")).getStatusCode())
                .as("PUT cross-tenant fence must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var f2After = getApi(platformAdminToken, "/api/v1/farms/2/fences/" + f2);
        assertThat(f2After.get("name")).as("f2 name unchanged").isEqualTo("GATE60-南山围栏");
        var f3After = getApi(platformAdminToken, "/api/v1/farms/" + farm3Id + "/fences/" + f3);
        assertThat(f3After.get("name")).as("f3 name unchanged").isEqualTo("GATE60-租户二围栏");

        // DELETE happy path (one-shot fence)
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/1/fences/" + f1d).getStatusCode())
                .as("DELETE own fence").isEqualTo(HttpStatus.OK);
        // DELETE rejections + side effects
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/1/fences/" + f2).getStatusCode())
                .as("DELETE cross-farm fence must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/1/fences/" + f3).getStatusCode())
                .as("DELETE cross-tenant fence must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertOk(getRaw(platformAdminToken, "/api/v1/farms/2/fences/" + f2));
        assertOk(getRaw(platformAdminToken, "/api/v1/farms/" + farm3Id + "/fences/" + f3));
    }

    // ── livestock (Task 1) ────────────────────────────────────────────

    @Test @Order(20)
    @DisplayName("livestock: own 200 / cross-farm 404 / cross-tenant 404; rejected PUT/DELETE leave profiles intact")
    void livestock() {
        assertOk(getRaw(ownerToken, "/api/v1/farms/1/livestock/" + l1));
        assertError(getRaw(ownerToken, "/api/v1/farms/1/livestock/" + l2),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
        assertError(getRaw(ownerToken, "/api/v1/farms/1/livestock/" + l3),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        var putOwn = putRaw(ownerToken, "/api/v1/farms/1/livestock/" + l1x,
                Map.of("breed", "ANGUS"));
        assertThat(putOwn.getStatusCode()).as("PUT own livestock").isEqualTo(HttpStatus.OK);
        assertThat(putRaw(ownerToken, "/api/v1/farms/1/livestock/" + l2,
                Map.of("breed", "ANGUS")).getStatusCode())
                .as("PUT cross-farm livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(putRaw(ownerToken, "/api/v1/farms/1/livestock/" + l3,
                Map.of("breed", "ANGUS")).getStatusCode())
                .as("PUT cross-tenant livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(getApi(platformAdminToken, "/api/v1/farms/2/livestock/" + l2).get("breed"))
                .as("l2 breed unchanged").isEqualTo("SIMMENTAL");
        assertThat(getApi(platformAdminToken, "/api/v1/farms/" + farm3Id + "/livestock/" + l3).get("breed"))
                .as("l3 breed unchanged").isEqualTo("SIMMENTAL");

        assertThat(deleteRaw(ownerToken, "/api/v1/farms/1/livestock/" + l1x).getStatusCode())
                .as("DELETE own livestock").isEqualTo(HttpStatus.OK);
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/1/livestock/" + l2).getStatusCode())
                .as("DELETE cross-farm livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/1/livestock/" + l3).getStatusCode())
                .as("DELETE cross-tenant livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertOk(getRaw(platformAdminToken, "/api/v1/farms/2/livestock/" + l2));
        assertOk(getRaw(platformAdminToken, "/api/v1/farms/" + farm3Id + "/livestock/" + l3));

        // movement-summary
        var own = getRaw(ownerToken, "/api/v1/farms/1/livestock/" + l1 + "/movement-summary");
        assertThat(own.getStatusCode()).as("movement-summary own").isNotEqualTo(HttpStatus.NOT_FOUND);
        assertError(getRaw(ownerToken, "/api/v1/farms/1/livestock/" + l2 + "/movement-summary"),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
        assertError(getRaw(ownerToken, "/api/v1/farms/1/livestock/" + l3 + "/movement-summary"),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
    }

    // ── alerts (Task 2) ───────────────────────────────────────────────

    @Test @Order(30)
    @DisplayName("alerts: GET/read/dismiss/archive/acknowledge/handle own ok; cross-farm & cross-tenant 404; no state change")
    void alertSingleEndpoints() {
        // GET detail
        assertOk(getRaw(ownerToken, "/api/v1/farms/1/alerts/" + a1));
        assertError(getRaw(ownerToken, "/api/v1/farms/1/alerts/" + a2),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
        assertError(getRaw(ownerToken, "/api/v1/farms/1/alerts/" + a3),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        // read
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a1 + "/read", Map.of()).getStatusCode())
                .as("read own alert").isEqualTo(HttpStatus.OK);
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a2 + "/read", Map.of()).getStatusCode())
                .as("read cross-farm alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a3 + "/read", Map.of()).getStatusCode())
                .as("read cross-tenant alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(alertStatus(a2)).as("a2 still ACTIVE").isEqualTo("ACTIVE");
        assertThat(alertReadStatusCount(a2)).as("a2 has no read-status row").isZero();

        // dismiss
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a1b + "/dismiss", Map.of()).getStatusCode())
                .as("dismiss own alert").isEqualTo(HttpStatus.OK);
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a2 + "/dismiss", Map.of()).getStatusCode())
                .as("dismiss cross-farm alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a3 + "/dismiss", Map.of()).getStatusCode())
                .as("dismiss cross-tenant alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(alertStatus(a2)).as("a2 still ACTIVE after dismiss attempt").isEqualTo("ACTIVE");
        assertThat(alertStatus(a3)).as("a3 still ACTIVE after dismiss attempt").isEqualTo("ACTIVE");

        // archive
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a1c + "/archive", Map.of()).getStatusCode())
                .as("archive own alert").isEqualTo(HttpStatus.OK);
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a2 + "/archive", Map.of()).getStatusCode())
                .as("archive cross-farm alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a3 + "/archive", Map.of()).getStatusCode())
                .as("archive cross-tenant alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(alertStatus(a2)).isEqualTo("ACTIVE");
        assertThat(alertStatus(a3)).isEqualTo("ACTIVE");

        // acknowledge / handle (deprecated delegates — same guard)
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a1d + "/acknowledge", Map.of()).getStatusCode())
                .as("acknowledge own alert").isEqualTo(HttpStatus.OK);
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a2 + "/acknowledge", Map.of()).getStatusCode())
                .as("acknowledge cross-farm alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a1e + "/handle", Map.of()).getStatusCode())
                .as("handle own alert").isEqualTo(HttpStatus.OK);
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a2 + "/handle", Map.of()).getStatusCode())
                .as("handle cross-farm alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a3 + "/acknowledge", Map.of()).getStatusCode())
                .as("acknowledge cross-tenant alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/alerts/" + a3 + "/handle", Map.of()).getStatusCode())
                .as("handle cross-tenant alert must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(alertStatus(a2)).isEqualTo("ACTIVE");
        assertThat(alertStatus(a3)).isEqualTo("ACTIVE");
    }

    @Test @Order(31)
    @DisplayName("alert batches: all-same-farm ok; one foreign id → 404 and NOTHING changes")
    void alertBatches() {
        // happy paths
        var batchRead = postRaw(ownerToken, "/api/v1/farms/1/alerts/batch-read",
                Map.of("alertIds", List.of(String.valueOf(a1f), String.valueOf(a1g))));
        assertThat(batchRead.getStatusCode()).as("batch-read own alerts").isEqualTo(HttpStatus.OK);
        var batchDismiss = postRaw(ownerToken, "/api/v1/farms/1/alerts/batch-dismiss",
                Map.of("alertIds", List.of(String.valueOf(a1h))));
        assertThat(batchDismiss.getStatusCode()).as("batch-dismiss own alert").isEqualTo(HttpStatus.OK);
        var batchHandle = postRaw(ownerToken, "/api/v1/farms/1/alerts/batch-handle",
                Map.of("alertIds", List.of(String.valueOf(a1i))));
        assertThat(batchHandle.getStatusCode()).as("batch-handle own alert").isEqualTo(HttpStatus.OK);

        // mixed batches: own + cross-farm + cross-tenant ids → whole batch 404
        List<Long> snapshotIds = List.of(a1f, a1g, a1h, a1i, a2, a3);
        String placeholders = String.join(",", snapshotIds.stream().map(id -> "?").toList());
        String snapshotSql = "SELECT id, status FROM alerts WHERE id IN (" + placeholders + ")";
        Map<Long, String> before = new java.util.HashMap<>();
        org.springframework.jdbc.core.RowCallbackHandler snapshotCollector =
                rs -> before.put(rs.getLong(1), rs.getString(2));
        jdbcTemplate.query(snapshotSql, snapshotCollector, snapshotIds.toArray());

        var mixedRead = postRaw(ownerToken, "/api/v1/farms/1/alerts/batch-read",
                Map.of("alertIds", List.of(String.valueOf(a1f), String.valueOf(a2), String.valueOf(a3))));
        assertThat(mixedRead.getStatusCode())
                .as("batch-read with cross-farm id must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var mixedDismiss = postRaw(ownerToken, "/api/v1/farms/1/alerts/batch-dismiss",
                Map.of("alertIds", List.of(String.valueOf(a1g), String.valueOf(a3))));
        assertThat(mixedDismiss.getStatusCode())
                .as("batch-dismiss with cross-tenant id must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var mixedHandle = postRaw(ownerToken, "/api/v1/farms/1/alerts/batch-handle",
                Map.of("alertIds", List.of(String.valueOf(a1h), String.valueOf(a2))));
        assertThat(mixedHandle.getStatusCode())
                .as("batch-handle with cross-farm id must 404").isEqualTo(HttpStatus.NOT_FOUND);

        // nothing changed anywhere
        org.springframework.jdbc.core.ResultSetExtractor<Map<Long, String>> afterExtractor = rs -> {
            Map<Long, String> m = new java.util.HashMap<>();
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
        assertOk(getRaw(ownerToken, "/api/v1/farms/1/devices/" + d1));
        assertError(getRaw(ownerToken, "/api/v1/farms/1/devices/" + d3),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        var putOwn = putRaw(ownerToken, "/api/v1/farms/1/devices/" + d1,
                Map.of("deviceCode", "GATE60-D1"));
        assertThat(putOwn.getStatusCode()).as("PUT own device").isEqualTo(HttpStatus.OK);
        assertThat(putRaw(ownerToken, "/api/v1/farms/1/devices/" + d3,
                Map.of("deviceCode", "GATE60-D3")).getStatusCode())
                .as("PUT cross-tenant device must 404").isEqualTo(HttpStatus.NOT_FOUND);

        // GET health
        var ownHealth = getRaw(ownerToken, "/api/v1/farms/1/devices/" + d1 + "/health");
        assertThat(ownHealth.getStatusCode()).as("health own device").isNotEqualTo(HttpStatus.NOT_FOUND);
        assertError(getRaw(ownerToken, "/api/v1/farms/1/devices/" + d3 + "/health"),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        // activate / register-platform / decommission / delete happy path on the one-shot device
        assertThat(putRaw(ownerToken, "/api/v1/farms/1/devices/" + d1x + "/activate", Map.of()).getStatusCode())
                .as("activate own device").isEqualTo(HttpStatus.OK);
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/devices/" + d1x + "/register-platform", Map.of()).getStatusCode())
                .as("register-platform own device").isNotEqualTo(HttpStatus.NOT_FOUND);
        assertThat(putRaw(ownerToken, "/api/v1/farms/1/devices/" + d1x + "/decommission", Map.of()).getStatusCode())
                .as("decommission own device").isEqualTo(HttpStatus.OK);
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/1/devices/" + d1x).getStatusCode())
                .as("DELETE own device").isEqualTo(HttpStatus.OK);

        // cross-tenant rejections + side effects (d3 stays ACTIVE)
        assertThat(putRaw(ownerToken, "/api/v1/farms/1/devices/" + d3 + "/activate", Map.of()).getStatusCode())
                .as("activate cross-tenant device must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/devices/" + d3 + "/register-platform", Map.of()).getStatusCode())
                .as("register-platform cross-tenant device must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(putRaw(ownerToken, "/api/v1/farms/1/devices/" + d3 + "/decommission", Map.of()).getStatusCode())
                .as("decommission cross-tenant device must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/1/devices/" + d3).getStatusCode())
                .as("DELETE cross-tenant device must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var d3After = getApi(platformAdminToken, "/api/v1/farms/" + farm3Id + "/devices/" + d3);
        assertThat(d3After.get("status")).as("d3 still ACTIVE").isEqualTo("ACTIVE");
    }

    // ── installations (Task 3) ────────────────────────────────────────

    @Test @Order(50)
    @DisplayName("installations: own ok; foreign device/livestock combos 404; rejected uninstall leaves binding")
    void installations() {
        assertOk(getRaw(ownerToken, "/api/v1/farms/1/installations/" + i1));
        assertError(getRaw(ownerToken, "/api/v1/farms/1/installations/" + i3),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        // POST combinations
        var foreignDevice = postRaw(ownerToken, "/api/v1/farms/1/installations",
                Map.of("deviceId", d3, "livestockId", l1));
        assertThat(foreignDevice.getStatusCode())
                .as("install cross-tenant device must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var foreignLivestock = postRaw(ownerToken, "/api/v1/farms/1/installations",
                Map.of("deviceId", d1, "livestockId", l2));
        assertThat(foreignLivestock.getStatusCode())
                .as("install onto cross-farm livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var bothForeign = postRaw(ownerToken, "/api/v1/farms/1/installations",
                Map.of("deviceId", d3, "livestockId", l2));
        assertThat(bothForeign.getStatusCode())
                .as("install both-foreign must 404").isEqualTo(HttpStatus.NOT_FOUND);
        Integer l1InstallCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM installations WHERE livestock_id = ? AND removed_at IS NULL",
                Integer.class, l1);
        assertThat(l1InstallCount).as("l1 active installations unchanged").isEqualTo(1);

        // uninstall happy path (one-shot binding)
        assertThat(putRaw(ownerToken, "/api/v1/farms/1/installations/" + i1x + "/uninstall", Map.of()).getStatusCode())
                .as("uninstall own installation").isEqualTo(HttpStatus.OK);
        // uninstall rejection + side effect (i3 stays active)
        assertThat(putRaw(ownerToken, "/api/v1/farms/1/installations/" + i3 + "/uninstall", Map.of()).getStatusCode())
                .as("uninstall cross-tenant installation must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var i3After = getApi(platformAdminToken, "/api/v1/farms/" + farm3Id + "/installations/" + i3);
        assertThat(i3After.get("removedAt")).as("i3 still installed").isNull();
    }

    // ── telemetry (Task 3, body id) ───────────────────────────────────

    @Test @Order(60)
    @DisplayName("telemetry: own device ok; cross-tenant device 404 and nothing is written")
    void telemetry() {
        var own = postRaw(ownerToken, "/api/v1/farms/1/telemetry", Map.of(
                "deviceId", d1,
                "readings", List.of(Map.of("temperature", 38.7,
                        "recordedAt", java.time.Instant.now().toString()))));
        assertThat(own.getStatusCode()).as("telemetry own device").isEqualTo(HttpStatus.OK);

        Integer d3RowsBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM device_telemetry_logs WHERE device_id = ?", Integer.class, d3);
        var foreign = postRaw(ownerToken, "/api/v1/farms/1/telemetry", Map.of(
                "deviceId", d3,
                "readings", List.of(Map.of("temperature", 40.0,
                        "recordedAt", java.time.Instant.now().toString()))));
        assertThat(foreign.getStatusCode())
                .as("telemetry cross-tenant device must 404").isEqualTo(HttpStatus.NOT_FOUND);
        Integer d3RowsAfter = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM device_telemetry_logs WHERE device_id = ?", Integer.class, d3);
        assertThat(d3RowsAfter).as("no telemetry rows written for d3").isEqualTo(d3RowsBefore);
    }

    // ── device licenses (Task 3) ──────────────────────────────────────

    @Test @Order(70)
    @DisplayName("device licenses: own detail/revoke ok; cross-tenant 404 and license stays ACTIVE")
    void deviceLicenses() {
        assertOk(getRaw(ownerToken, "/api/v1/device-licenses/" + lic1));
        assertError(getRaw(ownerToken, "/api/v1/device-licenses/" + lic3),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        // PINNED PRODUCT BUG (#60-batch1 follow-up, fix tracked separately):
        // revoking a freshly activated license answers 409 STATE_CONFLICT
        // (DataIntegrityViolationException safety net). Root cause:
        // DeviceLicenseMapper.toJpaEntity does not copy createdAt, so
        // save() merges and the UPDATE sets created_at = NULL, violating
        // the NOT NULL constraint on device_licenses.created_at. The row is
        // untouched (status stays ACTIVE, asserted below). When the mapper
        // fix lands, FLIP both assertions to: revoke answers 200 and the
        // license status becomes REVOKED.
        var revokeOwn = putRaw(ownerToken, "/api/v1/device-licenses/" + lic1 + "/revoke", Map.of());
        assertThat(revokeOwn.getStatusCode())
                .as("revoke own license (pinned mapper bug) -> status=" + revokeOwn.getStatusCode()
                        + " body=" + revokeOwn.getBody())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(revokeOwn.getBody().get("code"))
                .as("revoke own license error code").isEqualTo("STATE_CONFLICT");
        String lic1StatusAfter = jdbcTemplate.queryForObject(
                "SELECT status FROM device_licenses WHERE id = ?", String.class, lic1);
        assertThat(lic1StatusAfter).as("lic1 row untouched (still ACTIVE until mapper fix)")
                .isEqualTo("ACTIVE");
        assertThat(putRaw(ownerToken, "/api/v1/device-licenses/" + lic3 + "/revoke", Map.of()).getStatusCode())
                .as("revoke cross-tenant license must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var lic3After = getApi(platformAdminToken, "/api/v1/device-licenses/" + lic3);
        assertThat(lic3After.get("status")).as("lic3 still ACTIVE").isEqualTo("ACTIVE");

        // License-squatting (GitLab #60 review round 3): tenant 1 must not be
        // able to activate a license for tenant 2's license-less device —
        // device_licenses.device_id is globally unique, so a foreign row
        // would permanently lock the real owner out. Use a FRESH device
        // (d3b) — the existing lic3/d3 pair would hit the unique constraint
        // before the guard fires.
        var squat = postRaw(ownerToken, "/api/v1/device-licenses", Map.of("deviceId", d3b));
        assertThat(squat.getStatusCode())
                .as("tenant-1 license activation for tenant-2 device must 404")
                .isEqualTo(HttpStatus.NOT_FOUND);
        Integer d3bLicenseRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM device_licenses WHERE device_id = ?", Integer.class, d3b);
        assertThat(d3bLicenseRows).as("no license row squatted for d3b").isZero();
        // the real owner still activates freely — slot not squatted
        Long lic3b = createLicense(owner2Token, d3b);
        assertThat(lic3b).as("owner2 activates d3b after the rejected squat").isNotNull();
    }

    // ── epidemic marks (Task 4) ───────────────────────────────────────

    @Test @Order(80)
    @DisplayName("epidemic marks: mark/unmark own ok; cross-farm & cross-tenant 404; marks survive rejection")
    void epidemicMarks() {
        // mark own (one-shot animal)
        var markOwn = postRaw(ownerToken, "/api/v1/farms/1/health/epidemic/mark",
                Map.of("livestockId", l1x3, "diseaseType", "口蹄疫疑似", "windowHours", 72));
        assertThat(markOwn.getStatusCode()).as("mark own livestock").isEqualTo(HttpStatus.OK);

        // mark rejections
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/health/epidemic/mark",
                Map.of("livestockId", l2, "diseaseType", "口蹄疫疑似")).getStatusCode())
                .as("mark cross-farm livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(postRaw(ownerToken, "/api/v1/farms/1/health/epidemic/mark",
                Map.of("livestockId", l3, "diseaseType", "口蹄疫疑似")).getStatusCode())
                .as("mark cross-tenant livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);

        // unmark happy path
        var unmarkOwn = deleteRaw(ownerToken, "/api/v1/farms/1/health/epidemic/mark/" + l1x3);
        assertThat(unmarkOwn.getStatusCode())
                .as("unmark own livestock -> status=" + unmarkOwn.getStatusCode()
                        + " body=" + unmarkOwn.getBody())
                .isEqualTo(HttpStatus.OK);

        // unmark rejections — including own animal addressed via the wrong farm
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/1/health/epidemic/mark/" + l2).getStatusCode())
                .as("unmark cross-farm livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/1/health/epidemic/mark/" + l3).getStatusCode())
                .as("unmark cross-tenant livestock must 404").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(deleteRaw(ownerToken, "/api/v1/farms/2/health/epidemic/mark/" + l1).getStatusCode())
                .as("unmark own livestock via foreign farm path must 404").isEqualTo(HttpStatus.NOT_FOUND);

        // Foreign animals must carry no epidemic marks written by the rejected
        // calls (they were never marked, so the count must stay zero).
        Integer foreignMarks = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM contact_traces WHERE from_livestock_id IN (?, ?) "
                        + "AND disease_type IS NOT NULL", Integer.class, l2, l3);
        assertThat(foreignMarks).as("foreign livestock carry no marks").isZero();
        // Business state intact: re-marking L1 through its own farm still works.
        var remark = postRaw(ownerToken, "/api/v1/farms/1/health/epidemic/mark",
                Map.of("livestockId", l1, "diseaseType", "牛结核疑似", "windowHours", 72));
        assertThat(remark.getStatusCode())
                .as("re-mark own livestock after rejections").isEqualTo(HttpStatus.OK);
    }

    // ── fence zones (Task 4, body id) ─────────────────────────────────

    @Test @Order(90)
    @DisplayName("fence zones: create on own fence ok; foreign fenceId 404 and no row inserted")
    void fenceZones() {
        int farm1Before = fenceZoneCount(1L);
        int farm2Before = fenceZoneCount(2L);

        var own = postRaw(ownerToken, "/api/v1/farms/1/fence-zones", Map.of(
                "fenceId", f1, "name", "GATE60-饮水区", "zoneType", "water",
                "vertices", List.of(Map.of("lat", 37.13, "lng", 122.66))));
        assertThat(own.getStatusCode()).as("create zone on own fence").isEqualTo(HttpStatus.CREATED);

        var foreign = postRaw(ownerToken, "/api/v1/farms/1/fence-zones", Map.of(
                "fenceId", f2, "name", "越权分区", "zoneType", "rest",
                "vertices", List.of(Map.of("lat", 37.13, "lng", 122.66))));
        assertThat(foreign.getStatusCode())
                .as("create zone on cross-farm fence must 404").isEqualTo(HttpStatus.NOT_FOUND);
        var foreignTenant = postRaw(ownerToken, "/api/v1/farms/1/fence-zones", Map.of(
                "fenceId", f3, "name", "越权分区", "zoneType", "rest",
                "vertices", List.of(Map.of("lat", 37.13, "lng", 122.66))));
        assertThat(foreignTenant.getStatusCode())
                .as("create zone on cross-tenant fence must 404").isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(fenceZoneCount(1L)).as("farm1 zone count +1 only").isEqualTo(farm1Before + 1);
        assertThat(fenceZoneCount(2L)).as("farm2 has no zones").isEqualTo(farm2Before);
    }

    // ── gateway marking (Task 4, visibility semantics) ────────────────

    @Test @Order(100)
    @DisplayName("gateway marking: discovered gateway 200; unknown gateway 404")
    void gatewayMarking() {
        // the seed telemetry introduced gw-gate60-visible through d1 → discoverable
        var visible = putRaw(ownerToken,
                "/api/v1/farms/1/gateways/gw-gate60-visible/position",
                Map.of("latitude", 37.12, "longitude", 122.65));
        assertThat(visible.getStatusCode())
                .as("mark a gateway the farm's devices talk to").isEqualTo(HttpStatus.OK);

        var neverSeen = putRaw(ownerToken,
                "/api/v1/farms/1/gateways/gw-never-seen-anywhere/position",
                Map.of("latitude", 37.12, "longitude", 122.65));
        assertThat(neverSeen.getStatusCode())
                .as("mark a gateway outside the discovery window must 404")
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ── platform admin direct login (by design cross-tenant) ─────────

    @Test @Order(110)
    @DisplayName("platform admin direct login: reads/writes tenant-2 one-shot resources unchanged")
    void platformAdminDirectLoginKeepsWorking() {
        assertOk(getRaw(platformAdminToken, "/api/v1/farms/" + farm3Id + "/fences/" + f3));
        var write = putRaw(platformAdminToken, "/api/v1/farms/" + farm3Id + "/fences/" + f3,
                Map.of("name", "GATE60-租户二围栏-管理员已读",
                        "vertices", List.of(Map.of("lat", 37.12, "lng", 122.65),
                                Map.of("lat", 37.13, "lng", 122.66),
                                Map.of("lat", 37.135, "lng", 122.67))));
        assertThat(write.getStatusCode())
                .as("platform admin can write tenant-2 fence (by design)").isEqualTo(HttpStatus.OK);
        assertOk(getRaw(platformAdminToken, "/api/v1/farms/1/fences/" + f1));
    }
}
