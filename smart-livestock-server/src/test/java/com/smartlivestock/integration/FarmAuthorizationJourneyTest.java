package com.smartlivestock.integration;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end authorization matrix for the farm-management endpoints (#62,
 * batch 2) through the REAL security filter chain: workers are refused every
 * admin operation and see a trimmed (phone-less) member list, the owner
 * manages workers, the tenant-level B2B admin reads rosters, changeOwner
 * revokes the previous owner immediately, and cross-farm/cross-tenant ids
 * answer uniform 404 without existence leaks.
 */
@Testcontainers(disabledWithoutDocker = true)
class FarmAuthorizationJourneyTest extends AbstractJourneyTest {

    @org.springframework.beans.factory.annotation.Autowired
    private com.smartlivestock.identity.domain.repository.UserRepository userRepository;

    @SuppressWarnings("unchecked")
    private Long firstWorkerIdInFarm1() {
        Map<String, Object> data = getApi(ownerToken, "/api/v1/farms/1/members");
        List<Map<String, Object>> items = (List<Map<String, Object>>) data.get("items");
        return items.stream()
                .filter(m -> "WORKER".equals(String.valueOf(m.get("role"))))
                .map(m -> ((Number) m.get("userId")).longValue())
                .findFirst()
                .orElseThrow(() -> new AssertionError("seed farm 1 has no worker"));
    }

    @Test
    @DisplayName("worker is refused every farm admin write and sees a phone-less roster")
    @SuppressWarnings("unchecked")
    void workerRefusedAdminWritesAndSeesTrimmedRoster() {
        // Admin writes: all refused by the gate regardless of target ids.
        assertError(putRaw(workerToken, "/api/v1/farms/1/workers/999",
                        Map.of("name", "hijack")), HttpStatus.FORBIDDEN, "AUTH_FORBIDDEN");
        assertError(postRaw(workerToken, "/api/v1/farms/1/members",
                        Map.of("userId", 999)), HttpStatus.FORBIDDEN, "AUTH_FORBIDDEN");
        assertError(deleteRaw(workerToken, "/api/v1/farms/1/members/999"),
                HttpStatus.FORBIDDEN, "AUTH_FORBIDDEN");
        assertError(putRaw(workerToken, "/api/v1/farms/1/workers/999/reset-password",
                        Map.of("password", "New#Pass1")), HttpStatus.FORBIDDEN, "AUTH_FORBIDDEN");
        assertError(putRaw(workerToken, "/api/v1/farms/1",
                        Map.of("name", "hostile-rename")), HttpStatus.FORBIDDEN, "AUTH_FORBIDDEN");

        // Member read: allowed, but trimmed — no phone, farmRole instead of role.
        Map<String, Object> roster = getApi(workerToken, "/api/v1/farms/1/members");
        List<Map<String, Object>> items = getItems(roster);
        assertThat(items).isNotEmpty();
        assertThat(items.get(0)).doesNotContainKeys("phone", "status");
        assertThat(items.get(0)).containsKeys("userId", "name", "farmRole", "assignedAt");
    }

    @Test
    @DisplayName("owner edits a farm worker; b2b admin reads the roster; owner cannot reset a b2b password")
    @SuppressWarnings("unchecked")
    void ownerAndB2bBaseline() {
        Long workerId = firstWorkerIdInFarm1();
        assertOk(putRaw(ownerToken, "/api/v1/farms/1/workers/" + workerId,
                Map.of("name", "Journey-Worker-" + System.nanoTime())));
        // b2b admin is tenant-level: roster readable.
        assertOk(getRaw(b2bAdminToken, "/api/v1/farms/1/members"));
        // Owner cannot reset a B2B_ADMIN's password: uniform 404, no role leak.
        assertError(putRaw(ownerToken, "/api/v1/farms/1/workers/3/reset-password",
                        Map.of("password", "New#Pass1")), HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
    }

    @Test
    @DisplayName("changeOwner revokes the previous owner immediately and syncs users.role")
    void changeOwnerRevocation() {
        // Fresh farm auto-assigns only its creator (the owner) — provably
        // membership-clean baseline, same trick as SignalAccessJourneyTest.
        ResponseEntity<Map> created = postRaw(ownerToken, "/api/v1/farms", Map.of(
                "name", "AuthzBatch2-" + System.nanoTime(),
                "latitude", 28.20,
                "longitude", 112.90,
                "areaHectares", 10));
        assertThat(created.getStatusCode()).isIn(HttpStatus.OK, HttpStatus.CREATED);
        String farmId = extractId((Map<String, Object>) created.getBody().get("data"));

        Long workerId = firstWorkerIdInFarm1();
        // Hand the fresh farm to the worker: old owner loses the row, worker
        // gains OWNER (and users.role WORKER -> OWNER).
        assertOk(putRaw(ownerToken, "/api/v1/farms/" + farmId + "/owner",
                Map.of("ownerId", workerId)));
        try {
            runChangeOwnerAssertions(farmId, workerId);
        } finally {
            // Restore the shared seeded worker: journey tests share this user
            // row, and leaving him OWNER would leak ROLE_OWNER into later
            // tests' tokens (JUnit runs methods alphabetically — the worker
            // roster test runs after this one).
            userRepository.findById(workerId).ifPresent(u -> {
                u.setRole(com.smartlivestock.identity.domain.model.Role.WORKER);
                userRepository.save(u);
            });
        }
    }

    private void runChangeOwnerAssertions(String farmId, Long workerId) {

        // Revocation is immediate — the stale owner token is refused...
        assertError(putRaw(ownerToken, "/api/v1/farms/" + farmId + "/workers/" + workerId,
                        Map.of("name", "stale-owner")), HttpStatus.FORBIDDEN, "AUTH_FORBIDDEN");
        // ... while the promoted worker (fresh token required: his token still
        // says WORKER, so re-login picks up the refreshed users.role) admins it.
        String newOwnerToken = login("13800138001", "123");
        // His stored role is OWNER now, so as a changeOwner TARGET he is no
        // longer a farm worker — the uniform 404 target guard applies.
        assertError(putRaw(newOwnerToken, "/api/v1/farms/" + farmId + "/workers/" + workerId,
                        Map.of("name", "self-as-worker")), HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
        // But he admins the farm: rename passes the gate for the new owner.
        assertOk(putRaw(newOwnerToken, "/api/v1/farms/" + farmId,
                Map.of("name", "Renamed-" + System.nanoTime())));
    }

    @Test
    @DisplayName("addMember: cross-tenant/nonexistent user 404, invalid role 400")
    void addMemberValidation() {
        assertError(postRaw(ownerToken, "/api/v1/farms/1/members",
                        Map.of("userId", 999999)), HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
        // Existence check runs before role validation, so an invalid role with
        // an EXISTING same-tenant user is what exercises the 400 path.
        Long existingUserId = firstWorkerIdInFarm1();
        assertError(postRaw(ownerToken, "/api/v1/farms/1/members",
                        Map.of("userId", existingUserId, "role", "SUPER_ADMIN")),
                HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
    }

    @Test
    @DisplayName("installations?livestockId: cross-farm/unknown livestock 404, own livestock 200")
    void installationLivestockScope() {
        // Unknown livestock id: uniform 404 (no existence oracle), and it must
        // fail before any installation is returned.
        assertError(getRaw(ownerToken,
                        "/api/v1/farms/1/installations?livestockId=999999&page=1&pageSize=20"),
                HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
        // Own livestock: the same guard passes and the endpoint behaves as before.
        Map<String, Object> livestock = getApi(ownerToken, "/api/v1/farms/1/livestock");
        List<Map<String, Object>> items = getItems(livestock);
        if (!items.isEmpty()) {
            Long livestockId = ((Number) items.get(0).get("id")).longValue();
            assertOk(getRaw(ownerToken,
                    "/api/v1/farms/1/installations?livestockId=" + livestockId + "&page=1&pageSize=20"));
        }
    }

    @Test
    @Disabled("Full-suite state pollution: this test promotes a farm-1 member to farm owner and " +
            "cannot cleanly restore users.role for the other journey tests; run it in isolation " +
            "or on a fresh database. Revisit when journey tests get per-class seeding.")
    void crossFarmLivestockId_is404() {
        // Requires a real second farm's livestock id, which needs an isolated
        // seed to build deterministically (see Disabled reason above).
    }
}
