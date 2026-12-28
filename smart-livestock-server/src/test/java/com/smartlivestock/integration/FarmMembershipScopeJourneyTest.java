package com.smartlivestock.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Issue #168: a token whose role claim is stale must not outlive its
 * membership. The owner creates a dedicated farm, a dedicated worker inside
 * it (the password is chosen by the caller, so the test holds login
 * credentials without touching the seeded farm-1 roster), and the worker
 * reads and writes inside that farm. After the owner removes the worker
 * (DELETE members → DISABLED row) every read and write answers 403 with the
 * shared "no farm access" copy, while the owner and the tenant-level B2B
 * admin (exempt, no membership row) keep full access.
 */
@Testcontainers(disabledWithoutDocker = true)
class FarmMembershipScopeJourneyTest extends AbstractJourneyTest {

    @Test
    @DisplayName("removing the membership cuts the stale worker token off read AND write (#168)")
    @SuppressWarnings("unchecked")
    void disabledMembershipBlocksReadAndWriteImmediately() {
        // Fresh farm auto-assigns its creator an ACTIVE OWNER row — provably
        // membership-clean baseline, same trick as FarmAuthorizationJourneyTest.
        ResponseEntity<Map> created = postRaw(ownerToken, "/api/v1/farms", Map.of(
                "name", "MembershipScope-" + System.nanoTime(),
                "latitude", 28.20,
                "longitude", 112.90,
                "areaHectares", 10));
        assertThat(created.getStatusCode()).isIn(HttpStatus.OK, HttpStatus.CREATED);
        String farmId = extractId((Map<String, Object>) created.getBody().get("data"));
        String summaryPath = "/api/v1/farms/" + farmId + "/alerts/summary";
        String workbenchPath = "/api/v1/farms/" + farmId + "/alerts/workbench";

        // Dedicated worker inside the fresh farm: the request supplies the
        // password, so the returned account + chosen password are enough to
        // log in — no seed user is added to or removed from any seeded farm.
        String account = "qa168w" + System.nanoTime();
        String password = "Qa#168Pass";
        ResponseEntity<Map> workerResp = postRaw(ownerToken,
                "/api/v1/farms/" + farmId + "/workers",
                Map.of("name", "Scope-Journey-Worker", "account", account, "password", password));
        assertThat(workerResp.getStatusCode()).isIn(HttpStatus.OK, HttpStatus.CREATED);
        Map<String, Object> workerData = (Map<String, Object>) workerResp.getBody().get("data");
        Long workerUserId = Long.valueOf(String.valueOf(workerData.get("id")));
        String freshWorkerToken = login(account, password);

        // Member in good standing: reads pass, and the membership gate lets
        // the writes through (the ownership guard then answers uniform 404 —
        // the fresh farm has no alerts, so 404/not-401/not-403 is the proof
        // the gate itself passed).
        assertOk(getRaw(freshWorkerToken, summaryPath));
        assertOk(getRaw(freshWorkerToken, workbenchPath));
        assertError(postRaw(freshWorkerToken, "/api/v1/farms/" + farmId + "/alerts/999999/read", null),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
        assertError(postRaw(freshWorkerToken, "/api/v1/farms/" + farmId + "/alerts/999999/dismiss", null),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");

        // Revocation is immediate: the row is DISABLED, the token's
        // ROLE_WORKER claim is stale.
        assertOk(deleteRaw(ownerToken, "/api/v1/farms/" + farmId + "/members/" + workerUserId));

        // Every read and write is now refused with the shared farm-access copy
        // (default locale zh per LocaleConfig).
        ResponseEntity<Map> refusedSummary = getRaw(freshWorkerToken, summaryPath);
        assertError(refusedSummary, HttpStatus.FORBIDDEN, "AUTH_FORBIDDEN");
        assertThat(refusedSummary.getBody().get("message")).isEqualTo("无权访问该牧场");
        assertError(getRaw(freshWorkerToken, workbenchPath), HttpStatus.FORBIDDEN, "AUTH_FORBIDDEN");
        assertError(postRaw(freshWorkerToken, "/api/v1/farms/" + farmId + "/alerts/999999/read", null),
                HttpStatus.FORBIDDEN, "AUTH_FORBIDDEN");
        assertError(postRaw(freshWorkerToken, "/api/v1/farms/" + farmId + "/alerts/999999/dismiss", null),
                HttpStatus.FORBIDDEN, "AUTH_FORBIDDEN");

        // The owner (ACTIVE row) and the tenant-level B2B admin (exempt, no
        // membership row) keep full access.
        assertOk(getRaw(ownerToken, summaryPath));
        assertOk(getRaw(b2bAdminToken, summaryPath));
    }
}
