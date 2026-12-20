package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.identity.domain.repository.AuditLogRepository;
import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.ranch.infrastructure.persistence.JpaDeviceCalibrationSessionRepositoryImpl;
import com.smartlivestock.ranch.infrastructure.persistence.JpaDeviceGpsQualityRepositoryImpl;
import com.smartlivestock.ranch.infrastructure.persistence.SpringDataDeviceGpsQualityRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.when;

/**
 * Real-DB proof of the effective_since write-protection contract (lifecycle
 * spec §2.1, review ISS-02, Task 2; threshold_override_m precedent shape of
 * {@code ThresholdOverridePersistenceIntegrationTest}): a full-row save from
 * the REAL recompute chain — single-device {@code recompute} and the nightly
 * batch {@code recomputeAll} alike — must never clobber a targeted trust
 * start, and the targeted carrier must set / clear / minimally insert on a
 * real PostgreSQL.
 *
 * <p>Booting this context runs the whole Flyway chain on a fresh
 * Testcontainers DB (including V20261220110000) plus Hibernate
 * {@code ddl-auto=validate} over the mapped {@code effective_since} column
 * — the migration + validate gate of plan Task 2. Local machines without
 * Docker cannot run it; the remote testbed covers it (AGENTS §5b).</p>
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Import({DeviceGpsQualityRecomputeService.class,
        HistoricalRestQualityProvider.class,
        DefaultQualityProvider.class,
        StaticErrorResolver.class,
        CalibrationPointStaticSource.class,
        ReportedAccuracyStaticSource.class,
        GnssLinkTierService.class,
        CalibrationLifecycleAdminService.class,
        JpaDeviceGpsQualityRepositoryImpl.class,
        JpaDeviceCalibrationSessionRepositoryImpl.class,
        GpsQualityProperties.class,
        CalibrationProperties.class})
class EffectiveSinceWriteProtectionPersistenceIntegrationTest {

    /** V10 seed devices — the FK to devices must resolve off the chain. */
    private static final Long DEVICE_1 = 1L;
    private static final Long DEVICE_2 = 2L;
    private static final Long OPERATOR_USER_ID = 2L;

    private static final Instant TRUST_START = Instant.parse("2026-12-20T03:00:00Z");

    @Autowired
    private DeviceGpsQualityRecomputeService recomputeService;

    @Autowired
    private DeviceGpsQualityRepository qualityRepository;

    @Autowired
    private SpringDataDeviceGpsQualityRepository springDataRepo;

    /** The A6 writer under joint test (plan Task 8: 设值→recompute→窗下界移动). */
    @Autowired
    private CalibrationLifecycleAdminService adminService;

    /** No signals and no rest frames: recompute takes the DEFAULT path. */
    @MockBean
    private DeviceSignalPort deviceSignalPort;

    /** P6's dependency; the source itself stays default-off (p6Enabled=false). */
    @MockBean
    private GpsLogRepository gpsLogRepository;

    /** The A6 existence check + the audit sink; neither is under test here. */
    @MockBean
    private IoTQueryPort iotQueryPort;

    @MockBean
    private AuditLogRepository auditLogRepository;

    private void stubFleet(List<Long> installedDeviceIds) {
        // findRestFrames stays unstubbed: Mockito answers List-returning
        // methods with empty lists, which is exactly the no-data path.
        when(deviceSignalPort.findInstalledDeviceSignals()).thenReturn(
                installedDeviceIds.stream()
                        .map(id -> new DeviceSignalPort.DeviceSignal(
                                id, 1L, null, "DEV-TEST-" + id, "ACTIVE", null))
                        .toList());
    }

    @Test
    void absentRow_targetedWriteCreatesMinimalRowCarryingTheInstant() {
        assertThat(qualityRepository.findById(DEVICE_2)).isEmpty();

        qualityRepository.updateEffectiveSince(DEVICE_2, TRUST_START);

        DeviceGpsQuality row = qualityRepository.findById(DEVICE_2).orElseThrow();
        assertThat(row.getEffectiveSince()).isEqualTo(TRUST_START);
        // Minimal row fills the NOT NULL columns with their legal defaults
        // (e_static_source/updated_at come from the DB column defaults —
        // chk_dgq_* CHECKs accept nothing else).
        assertThat(row.getConfidence()).isEqualTo("UNCALIBRATED");
        assertThat(row.getSource()).isEqualTo("DEFAULT");
        assertThat(row.getEStaticSource()).isEqualTo("MODEL_DEFAULT");
        assertThat(row.getSampleCount()).isZero();
        assertThat(row.getRestSampleCount()).isZero();
    }

    @Test
    void existingRow_targetedWriteSetsAndClearsTheInstant() {
        qualityRepository.updateEffectiveSince(DEVICE_1, TRUST_START);
        assertThat(qualityRepository.findById(DEVICE_1).orElseThrow()
                .getEffectiveSince()).isEqualTo(TRUST_START);

        // A null clears the column (A6 escape hatch, threshold_override_m
        // "a null clears the column" precedent) without deleting the row.
        qualityRepository.updateEffectiveSince(DEVICE_1, null);
        assertThat(qualityRepository.findById(DEVICE_1).orElseThrow()
                .getEffectiveSince()).isNull();
    }

    @Test
    void recompute_preservesTargetedEffectiveSince() {
        qualityRepository.updateEffectiveSince(DEVICE_1, TRUST_START);

        recomputeService.recompute(DEVICE_1);

        DeviceGpsQuality row = qualityRepository.findById(DEVICE_1).orElseThrow();
        assertThat(row.getEffectiveSince()).isEqualTo(TRUST_START);
        // The recompute did write its own layers (protection is selective,
        // not a no-op save).
        assertThat(row.getSource()).isEqualTo("DEFAULT");
        assertThat(row.getConfidence()).isEqualTo("UNCALIBRATED");
    }

    @Test
    void recomputeAll_preservesTargetedEffectiveSinceOnEveryRow() {
        qualityRepository.updateEffectiveSince(DEVICE_1, TRUST_START);
        qualityRepository.updateEffectiveSince(DEVICE_2, TRUST_START.plusSeconds(120));
        stubFleet(List.of(DEVICE_1, DEVICE_2));

        recomputeService.recomputeAll();

        assertThat(qualityRepository.findById(DEVICE_1).orElseThrow()
                .getEffectiveSince()).isEqualTo(TRUST_START);
        assertThat(qualityRepository.findById(DEVICE_2).orElseThrow()
                .getEffectiveSince()).isEqualTo(TRUST_START.plusSeconds(120));
    }

    /**
     * Review P3-1: a caller that lost the race against the recomputeAll
     * batch (row appeared between its SELECT and its INSERT) must land in
     * the ON CONFLICT DO NOTHING branch — no unique-violation rollback, and
     * the winner's row stays intact.
     */
    @Test
    void lostRace_minimalInsertOnExistingRowIsANoOp() {
        qualityRepository.updateEffectiveSince(DEVICE_1, TRUST_START);

        springDataRepo.insertMinimalRowWithEffectiveSince(
                DEVICE_1, TRUST_START.plusSeconds(999));

        DeviceGpsQuality row = qualityRepository.findById(DEVICE_1).orElseThrow();
        assertThat(row.getEffectiveSince()).isEqualTo(TRUST_START);
        assertThat(row.getConfidence()).isEqualTo("UNCALIBRATED");
    }

    // ── Task 8 joint test (T6 leftover): A6 → recompute → window moves ──

    /**
     * Plan Task 8 joint test (T6 leftover "A6 设值后下界变化联测"): the A6
     * writer sets the trust start, one recompute later window_start records
     * the REAL estimation-window cut instead of the decorative now−30d, and
     * the trust start itself survives the full-row save (write protection,
     * now wired into the estimate chain).
     */
    @Test
    void a6TrustStartMovesTheRecomputeWindowLowerBound() {
        when(iotQueryPort.findDeviceLifecycleStatus(DEVICE_1))
                .thenReturn(Optional.of("ACTIVE"));
        // Inside [hdop floor, now] → the clamp is a no-op, the stored value
        // is exactly the requested one.
        Instant requested = Instant.now().minusSeconds(3600);

        adminService.setTrustStart(DEVICE_1, requested, "ops@platform", OPERATOR_USER_ID);

        recomputeService.recompute(DEVICE_1);

        DeviceGpsQuality row = qualityRepository.findById(DEVICE_1).orElseThrow();
        assertThat(row.getEffectiveSince())
                .isCloseTo(requested, within(1, ChronoUnit.MILLIS));
        assertThat(row.getWindowStart())
                .isCloseTo(requested, within(1, ChronoUnit.MILLIS));
        // Decisively off the decorative 30-day calendar stamp.
        assertThat(row.getWindowStart())
                .isAfter(Instant.now().minus(Duration.ofDays(29)));
    }

    /** Degraded state: no trust start → window_start stays on the calendar window. */
    @Test
    void recomputeWindowStartStaysOnTheCalendarWindowWithoutATrustStart() {
        recomputeService.recompute(DEVICE_1);

        DeviceGpsQuality row = qualityRepository.findById(DEVICE_1).orElseThrow();
        assertThat(row.getEffectiveSince()).isNull();
        assertThat(row.getWindowStart()).isCloseTo(
                Instant.now().minus(Duration.ofDays(30)), within(60, ChronoUnit.SECONDS));
    }
}
