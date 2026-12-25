package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.AlertSuppression;
import com.smartlivestock.ranch.domain.model.AlertSuppressionScope;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.repository.AlertSuppressionRepository;
import com.smartlivestock.ranch.infrastructure.persistence.entity.AlertSuppressionJpaEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Real-DB proof for the alert_suppressions write path: the native
 * upsert's ON CONFLICT target must match the partial unique index
 * predicate, the CHECK constraints and all five declared indexes must
 * exist after the full Flyway chain, and Hibernate {@code ddl-auto=validate}
 * must accept the entity mapping. Constraint-violation assertions are kept
 * as the last statement of their test method — after a failed statement
 * PostgreSQL aborts the surrounding transaction.
 * Local machines without Docker cannot run it; the remote testbed covers
 * it (AGENTS §5b).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Import(JpaAlertSuppressionRepositoryImpl.class)
class AlertSuppressionPersistenceIntegrationTest {

    // farm_id has no FK — any positive id works; unique per test method
    // purely for readability.
    private static final long FARM = 990101L;
    private static final Instant T1 = Instant.parse("2026-12-25T01:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-25T02:00:00Z");
    private static final Instant T_CLEAR = Instant.parse("2026-12-25T03:00:00Z");

    @Autowired
    private AlertSuppressionRepository repository;

    @Autowired
    private SpringDataAlertSuppressionRepository springDataRepo;

    @Autowired
    private JdbcTemplate jdbc;

    /** Fixture walking the real scope-construction path. */
    private AlertSuppression suppression(long farmId, AlertSuppressionScope scope, AlertType type,
                                         Long livestockId, Long fenceId, Long deviceId,
                                         int rank, Severity severity, Long alertId, long by) {
        AlertSuppression s = new AlertSuppression();
        s.setFarmId(farmId);
        s.setAlertType(type);
        s.setLivestockId(livestockId);
        s.setFenceId(fenceId);
        s.setDeviceId(deviceId);
        s.setScene(scope.getScene());
        s.setScopeKey(scope.getScopeKey());
        s.setSuppressedPhaseRank(rank);
        s.setSuppressedSeverity(severity);
        s.setSuppressedAlertId(alertId);
        s.setSuppressedBy(by);
        s.setSuppressedAt(T1);
        return s;
    }

    @Test
    void upsertSameScopeTwiceUpdatesTheActiveRowInsteadOfInserting() {
        AlertSuppressionScope scope = AlertSuppressionScope.device(101L, AlertType.DEVICE_LOW_BATTERY);
        repository.upsert(suppression(FARM, scope, AlertType.DEVICE_LOW_BATTERY,
                null, null, 101L, 1, Severity.WARNING, null, 10L));

        repository.upsert(suppression(FARM, scope, AlertType.DEVICE_LOW_BATTERY,
                null, null, 101L, 2, Severity.CRITICAL, 505L, 11L));

        // Still exactly one row, carrying the second call's values.
        assertThat(springDataRepo.count()).isEqualTo(1);
        assertThat(repository.findActive(FARM, scope.getScopeKey()))
                .hasValueSatisfying(s -> {
                    assertThat(s.getSuppressedPhaseRank()).isEqualTo(2);
                    assertThat(s.getSuppressedSeverity()).isEqualTo(Severity.CRITICAL);
                    assertThat(s.getSuppressedAlertId()).isEqualTo(505L);
                    assertThat(s.getSuppressedBy()).isEqualTo(11L);
                    assertThat(s.getSuppressedAt()).isEqualTo(T1);
                    assertThat(s.getClearedAt()).isNull();
                });
    }

    @Test
    void reUpsertAfterClearCreatesNewActiveRowAndKeepsClearedHistory() {
        AlertSuppressionScope scope = AlertSuppressionScope.device(102L, AlertType.LINK_QUALITY);
        AlertSuppression first = suppression(FARM, scope, AlertType.LINK_QUALITY,
                null, null, 102L, 1, Severity.WARNING, null, 10L);
        repository.upsert(first);

        int cleared = repository.clearByDeviceAndType(102L, AlertType.LINK_QUALITY, "LINK_STABLE", T_CLEAR);
        assertThat(cleared).isEqualTo(1);

        repository.upsert(suppression(FARM, scope, AlertType.LINK_QUALITY,
                null, null, 102L, 1, Severity.WARNING, null, 12L));

        // Two rows for the scope: one cleared, one active.
        assertThat(springDataRepo.count()).isEqualTo(2);
        assertThat(repository.findActive(FARM, scope.getScopeKey()))
                .hasValueSatisfying(s -> {
                    assertThat(s.getSuppressedBy()).isEqualTo(12L);
                    assertThat(s.getClearedAt()).isNull();
                });

        List<AlertSuppressionJpaEntity> rows = springDataRepo.findByFarmIdAndScopeKey(FARM, scope.getScopeKey());
        assertThat(rows).extracting(AlertSuppressionJpaEntity::getClearedAt)
                .containsExactlyInAnyOrder(T_CLEAR, null);
        assertThat(rows).extracting(AlertSuppressionJpaEntity::getClearedReason)
                .containsExactlyInAnyOrder("LINK_STABLE", null);
    }

    @Test
    void allFiveDeclaredIndexesExistOnTheTable() {
        List<String> indexNames = jdbc.queryForList(
                "SELECT indexname FROM pg_indexes WHERE tablename = 'alert_suppressions'", String.class);

        // alert_suppressions_pkey (the PK) also exists — assert containment, not equality.
        assertThat(indexNames).contains(
                "uq_alert_suppressions_active",
                "idx_alert_suppressions_alert_id",
                "idx_alert_suppressions_fence_id",
                "idx_alert_suppressions_device_id",
                "idx_alert_suppressions_livestock_id");
    }

    @Test
    void phaseRankBeyondThreeIsRejectedByCheckConstraint() {
        // Last statement of the method: the failed INSERT aborts the transaction.
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO alert_suppressions "
                        + "(farm_id, alert_type, scene, scope_key, suppressed_phase_rank, "
                        + "suppressed_severity, suppressed_at) "
                        + "VALUES (990102, 'DEVICE_OFFLINE', 'D', 'DEVICE_OFFLINE|d1', 5, 'INFO', now())"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void secondActiveRowForSameScopeViolatesThePartialUniqueIndex() {
        jdbc.update("INSERT INTO alert_suppressions "
                + "(farm_id, alert_type, device_id, scene, scope_key, suppressed_phase_rank, "
                + "suppressed_severity, suppressed_at) "
                + "VALUES (990103, 'DEVICE_TAMPER', 103, 'D', 'DEVICE_TAMPER|d103', 1, 'WARNING', now())");

        // Bypassing the upsert: the second ACTIVE row for the same (farm_id, scope_key)
        // must hit uq_alert_suppressions_active. Last statement of the method.
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO alert_suppressions "
                        + "(farm_id, alert_type, device_id, scene, scope_key, suppressed_phase_rank, "
                        + "suppressed_severity, suppressed_at) "
                        + "VALUES (990103, 'DEVICE_TAMPER', 103, 'D', 'DEVICE_TAMPER|d103', 2, 'CRITICAL', now())"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void clearByLivestockAndFenceIsScopedToThePairAndIdempotent() {
        AlertSuppressionScope scopeA = AlertSuppressionScope.fence(201L, 202L, "zone.base");
        AlertSuppressionScope scopeB = AlertSuppressionScope.fence(201L, 203L, "zone.base"); // same livestock, other fence
        AlertSuppressionScope scopeD = AlertSuppressionScope.device(204L, AlertType.LINK_QUALITY); // unrelated device row
        repository.upsert(suppression(FARM, scopeA, AlertType.FENCE_APPROACH, 201L, 202L, null,
                AlertSuppressionScope.phaseRank(FenceState.JUST_LEFT), Severity.WARNING, null, 10L));
        repository.upsert(suppression(FARM, scopeB, AlertType.FENCE_APPROACH, 201L, 203L, null,
                AlertSuppressionScope.phaseRank(FenceState.FAR), Severity.CRITICAL, null, 10L));
        repository.upsert(suppression(FARM, scopeD, AlertType.LINK_QUALITY, null, null, 204L,
                1, Severity.WARNING, null, 10L));

        assertThat(repository.clearByLivestockAndFence(201L, 202L, "BACK_TO_SAFE", T_CLEAR)).isEqualTo(1);
        // Idempotent: nothing left ACTIVE in that scope.
        assertThat(repository.clearByLivestockAndFence(201L, 202L, "BACK_TO_SAFE", T_CLEAR)).isZero();

        // Unrelated rows survive.
        assertThat(repository.findActive(FARM, scopeB.getScopeKey())).isPresent();
        assertThat(repository.findActive(FARM, scopeD.getScopeKey())).isPresent();
        assertThat(repository.findActive(FARM, scopeA.getScopeKey())).isEmpty();
    }

    @Test
    void clearByFenceIsScopedToTheFenceAndIdempotent() {
        AlertSuppressionScope scopeF = AlertSuppressionScope.fence(211L, 212L, "zone.base");
        AlertSuppressionScope scopeF2 = AlertSuppressionScope.fence(213L, 212L, "zone.base"); // same fence, other livestock
        AlertSuppressionScope scopeOtherFence = AlertSuppressionScope.fence(211L, 214L, "zone.base");
        repository.upsert(suppression(FARM, scopeF, AlertType.FENCE_APPROACH, 211L, 212L, null,
                1, Severity.WARNING, null, 10L));
        repository.upsert(suppression(FARM, scopeF2, AlertType.FENCE_APPROACH, 213L, 212L, null,
                2, Severity.WARNING, null, 10L));
        repository.upsert(suppression(FARM, scopeOtherFence, AlertType.FENCE_APPROACH, 211L, 214L, null,
                2, Severity.WARNING, null, 10L));

        assertThat(repository.clearByFence(212L, "GEOMETRY_CHANGED", T_CLEAR)).isEqualTo(2);
        assertThat(repository.clearByFence(212L, "GEOMETRY_CHANGED", T_CLEAR)).isZero();

        assertThat(repository.findActive(FARM, scopeOtherFence.getScopeKey())).isPresent();
        assertThat(repository.findActive(FARM, scopeF.getScopeKey())).isEmpty();
        assertThat(repository.findActive(FARM, scopeF2.getScopeKey())).isEmpty();
    }

    @Test
    void clearByLivestockIsScopedToTheLivestockAndIdempotent() {
        AlertSuppressionScope scopeF1 = AlertSuppressionScope.fence(221L, 222L, "zone.base");
        AlertSuppressionScope scopeF2 = AlertSuppressionScope.fence(221L, 223L, "zone.base"); // same livestock, other fence
        AlertSuppressionScope scopeOtherLivestock = AlertSuppressionScope.fence(224L, 222L, "zone.base");
        repository.upsert(suppression(FARM, scopeF1, AlertType.FENCE_APPROACH, 221L, 222L, null,
                1, Severity.WARNING, null, 10L));
        repository.upsert(suppression(FARM, scopeF2, AlertType.FENCE_APPROACH, 221L, 223L, null,
                2, Severity.WARNING, null, 10L));
        repository.upsert(suppression(FARM, scopeOtherLivestock, AlertType.FENCE_APPROACH, 224L, 222L, null,
                1, Severity.WARNING, null, 10L));

        assertThat(repository.clearByLivestock(221L, "SITE_CHANGED", T_CLEAR)).isEqualTo(2);
        assertThat(repository.clearByLivestock(221L, "SITE_CHANGED", T_CLEAR)).isZero();

        assertThat(repository.findActive(FARM, scopeOtherLivestock.getScopeKey())).isPresent();
        assertThat(repository.findActiveByLivestockAndFence(221L, 222L)).isEmpty();
        assertThat(repository.findActiveByLivestockAndFence(224L, 222L)).hasSize(1);
    }

    @Test
    void clearByDeviceAndTypeIsScopedToTheTypeAndIdempotent() {
        AlertSuppressionScope offline = AlertSuppressionScope.device(231L, AlertType.DEVICE_OFFLINE);
        AlertSuppressionScope link = AlertSuppressionScope.device(231L, AlertType.LINK_QUALITY); // same device, other type
        repository.upsert(suppression(FARM, offline, AlertType.DEVICE_OFFLINE, null, null, 231L,
                1, Severity.CRITICAL, null, 10L));
        repository.upsert(suppression(FARM, link, AlertType.LINK_QUALITY, null, null, 231L,
                1, Severity.WARNING, null, 10L));

        assertThat(repository.clearByDeviceAndType(231L, AlertType.DEVICE_OFFLINE, "DEVICE_ONLINE", T_CLEAR)).isEqualTo(1);
        assertThat(repository.clearByDeviceAndType(231L, AlertType.DEVICE_OFFLINE, "DEVICE_ONLINE", T_CLEAR)).isZero();

        // Same device, other type: untouched. Other farms are out of scope by key shape too.
        assertThat(repository.findActive(FARM, link.getScopeKey())).isPresent();
        assertThat(repository.findActive(FARM, offline.getScopeKey())).isEmpty();
    }

    @Test
    void findActiveSuppressedAlertIdsReturnsOnlyActiveRowsWithAlertId() {
        AlertSuppressionScope online = AlertSuppressionScope.device(241L, AlertType.DEVICE_OFFLINE);
        AlertSuppressionScope link = AlertSuppressionScope.device(242L, AlertType.LINK_QUALITY);
        AlertSuppressionScope cleared = AlertSuppressionScope.device(243L, AlertType.DEVICE_LOW_BATTERY);
        AlertSuppressionScope noAlertId = AlertSuppressionScope.device(244L, AlertType.DEVICE_TAMPER);
        repository.upsert(suppression(FARM, online, AlertType.DEVICE_OFFLINE, null, null, 241L,
                1, Severity.CRITICAL, 301L, 10L));
        repository.upsert(suppression(FARM, link, AlertType.LINK_QUALITY, null, null, 242L,
                1, Severity.WARNING, 302L, 10L));
        repository.upsert(suppression(FARM, cleared, AlertType.DEVICE_LOW_BATTERY, null, null, 243L,
                1, Severity.WARNING, 303L, 10L));
        repository.upsert(suppression(FARM, noAlertId, AlertType.DEVICE_TAMPER, null, null, 244L,
                1, Severity.WARNING, null, 10L));

        // 303 must not appear: its suppression row is cleared (condition recovered).
        repository.clearByDeviceAndType(243L, AlertType.DEVICE_LOW_BATTERY, "BATTERY_OK", T_CLEAR);

        assertThat(repository.findActiveSuppressedAlertIds(FARM))
                .containsExactlyInAnyOrder(301L, 302L);
    }
}
