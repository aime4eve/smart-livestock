package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Real-DB proof for the current-alert caliber queries (alert-count-unification
 * plan Task 5): {@code countCurrentGrouped} / {@code countNeedsOnSiteUnreadGroupedByType}
 * must exclude NEEDS_ON_SITE rows pointed at by an ACTIVE suppression row
 * (dismiss = silence until the condition clears) while a CLEARED suppression
 * stops hiding its row, and the paged farm listing must hide the suppressed
 * on-site to-do in both the items and the total. Fixture values follow the
 * alerts CHECK constraints (chk_alerts_type/status/severity/source/phase)
 * after the full Flyway chain; Hibernate {@code ddl-auto=validate} validates
 * the entity mappings at context startup. Local machines without Docker
 * cannot run it; the remote testbed covers it (AGENTS §5b).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Import(JpaAlertRepositoryImpl.class)
class AlertSummaryQueryPersistenceIntegrationTest {

    // Dedicated fresh farm (tenant 1 comes from V4) — the seeded farms carry
    // alert rows of their own, so a private farm id keeps every count exact.
    private static final long FARM = 990777L;
    // V4 seed users: 1 = platform admin, 2 = demo owner — a real users.id for
    // the alert_read_status FK.
    private static final long READER = 2L;

    private static final long A_APPROACH = 990001L;       // ACTIVE fence, phase APPROACHING
    private static final long A_SUPPRESSED = 990002L;     // NEEDS_ON_SITE, ACTIVE suppression → hidden
    private static final long A_CLEARED = 990003L;        // NEEDS_ON_SITE, CLEARED suppression → visible, read
    private static final long A_READ_ACTIVE = 990004L;    // ACTIVE, read by READER
    private static final long A_UNREAD_ONSITE = 990005L;  // NEEDS_ON_SITE, unread
    private static final long A_FAR = 990006L;            // ACTIVE fence, phase FAR
    private static final long A_LEGACY_BREACH = 990007L;  // ACTIVE fence, phase NULL (legacy engine)

    @Autowired
    private AlertRepository repository;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void seedFarmAlertsSuppressionsAndReads() {
        jdbc.update("INSERT INTO farms (id, tenant_id, name, latitude, longitude, area_hectares) "
                + "VALUES (?, 1, 'alert-summary-query-it', 28.0, 112.8, 1.00)", FARM);
        insertAlert(A_APPROACH, "FENCE_APPROACH", "ACTIVE", "WARNING", "APPROACHING");
        insertAlert(A_SUPPRESSED, "DEVICE_OFFLINE", "NEEDS_ON_SITE", "WARNING", null);
        insertAlert(A_CLEARED, "DEVICE_OFFLINE", "NEEDS_ON_SITE", "WARNING", null);
        insertAlert(A_READ_ACTIVE, "TEMPERATURE_ABNORMAL", "ACTIVE", "INFO", null);
        insertAlert(A_UNREAD_ONSITE, "DEVICE_OFFLINE", "NEEDS_ON_SITE", "WARNING", null);
        insertAlert(A_FAR, "FENCE_APPROACH", "ACTIVE", "WARNING", "FAR");
        insertAlert(A_LEGACY_BREACH, "FENCE_BREACH", "ACTIVE", "CRITICAL", null);
        suppression(990201L, A_SUPPRESSED, "DEVICE_OFFLINE|d990002", null, null);
        suppression(990202L, A_CLEARED, "DEVICE_OFFLINE|d990003",
                Timestamp.from(Instant.parse("2026-12-25T03:00:00Z")), "DEVICE_ONLINE");
        jdbc.update("INSERT INTO alert_read_status (alert_id, user_id) VALUES (?, ?)", A_CLEARED, READER);
        jdbc.update("INSERT INTO alert_read_status (alert_id, user_id) VALUES (?, ?)", A_READ_ACTIVE, READER);
    }

    private void insertAlert(long id, String type, String status, String severity, String phase) {
        jdbc.update("INSERT INTO alerts (id, farm_id, type, status, severity, source, phase, message) "
                + "VALUES (?, ?, ?, ?, ?, 'RULE', ?, 'alert-summary-query-it')",
                id, FARM, type, status, severity, phase);
    }

    private void suppression(long id, long alertId, String scopeKey, Timestamp clearedAt, String clearedReason) {
        jdbc.update("INSERT INTO alert_suppressions (id, farm_id, alert_type, scene, scope_key, "
                        + "suppressed_phase_rank, suppressed_severity, suppressed_alert_id, suppressed_by, "
                        + "suppressed_at, cleared_at, cleared_reason) "
                        + "VALUES (?, ?, 'DEVICE_OFFLINE', 'D', ?, 1, 'WARNING', ?, ?, now(), ?, ?)",
                id, FARM, scopeKey, alertId, READER, clearedAt, clearedReason);
    }

    @Test
    @DisplayName("countCurrentGrouped：生效静默的行不计入，已清除静默的行照常计入")
    void countCurrentGrouped_excludesActiveSuppressionAndKeepsCleared() {
        List<AlertRepository.StatusTypePhaseCount> rows = repository.countCurrentGrouped(FARM, List.of());

        assertThat(rows).containsExactlyInAnyOrder(
                new AlertRepository.StatusTypePhaseCount("ACTIVE", "FENCE_APPROACH", "APPROACHING", 1),
                new AlertRepository.StatusTypePhaseCount("ACTIVE", "FENCE_APPROACH", "FAR", 1),
                new AlertRepository.StatusTypePhaseCount("ACTIVE", "FENCE_BREACH", null, 1),
                new AlertRepository.StatusTypePhaseCount("ACTIVE", "TEMPERATURE_ABNORMAL", null, 1),
                // cleared-suppressed + plain on-site rows; the ACTIVE-suppressed one is gone
                new AlertRepository.StatusTypePhaseCount("NEEDS_ON_SITE", "DEVICE_OFFLINE", null, 2));
    }

    @Test
    @DisplayName("countNeedsOnSiteUnreadGroupedByType：只算该用户没读过且未被静默的行")
    void countNeedsOnSiteUnread_onlyUnreadUnsuppressedRowsOfThatUser() {
        // READER has read A_CLEARED; A_SUPPRESSED is suppressed; A_UNREAD_ONSITE remains.
        assertThat(repository.countNeedsOnSiteUnreadGroupedByType(FARM, READER, List.of()))
                .containsExactly(new AlertRepository.TypeCount("DEVICE_OFFLINE", 1L));

        // A user without read rows sees both unsuppressed on-site rows.
        assertThat(repository.countNeedsOnSiteUnreadGroupedByType(FARM, 999999L, List.of()))
                .containsExactly(new AlertRepository.TypeCount("DEVICE_OFFLINE", 2L));
    }

    @Test
    @DisplayName("分页（不传状态 = 四类）：被静默的行不出现在条目里且 total 一致")
    void pageByFilters_hidesSuppressedOnSiteRowInItemsAndTotal() {
        AlertRepository.AlertPage<Alert> page = repository.findPageByFilters(
                FARM,
                List.of(AlertStatus.ACTIVE, AlertStatus.NEEDS_ON_SITE,
                        AlertStatus.DISMISSED, AlertStatus.AUTO_RESOLVED),
                null, List.of(), null, null, null, false, null, 1, 50);

        assertThat(page.total()).isEqualTo(6);
        assertThat(page.items()).extracting(Alert::getId)
                .containsExactlyInAnyOrder(
                        A_APPROACH, A_CLEARED, A_READ_ACTIVE, A_UNREAD_ONSITE, A_FAR, A_LEGACY_BREACH)
                .doesNotContain(A_SUPPRESSED);
    }

    @Test
    @DisplayName("分页（status=NEEDS_ON_SITE）：两条未静默的待现场处理行可见")
    void pageByFilters_needsOnSiteStatusFilterExcludesSuppressedRow() {
        AlertRepository.AlertPage<Alert> page = repository.findPageByFilters(
                FARM, List.of(AlertStatus.NEEDS_ON_SITE),
                null, List.of(), null, null, null, false, null, 1, 50);

        assertThat(page.total()).isEqualTo(2);
        assertThat(page.items()).extracting(Alert::getId)
                .containsExactlyInAnyOrder(A_CLEARED, A_UNREAD_ONSITE)
                .doesNotContain(A_SUPPRESSED);
    }
}
