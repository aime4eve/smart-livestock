package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.identity.domain.model.AuditLog;
import com.smartlivestock.identity.domain.repository.AuditLogRepository;
import com.smartlivestock.identity.infrastructure.persistence.JpaAuditLogRepositoryImpl;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.ranch.infrastructure.persistence.JpaDeviceCalibrationSessionRepositoryImpl;
import com.smartlivestock.ranch.infrastructure.persistence.JpaDeviceGpsQualityRepositoryImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Real-DB proof of the Task 6 admin writers (lifecycle plan 2026-12-19,
 * spec §3.2 A5/A6): the A5 bulk invalidation hits EVERY COMPLETED session
 * including the SECOND-newest (review S2 / acceptance 4② — invalidating
 * only the newest would let it fall back into resolver priority 1), the
 * linked effective_since lands on the quality row and RESETS a pre-existing
 * value (writer-2 semantics, spec §2.1), the resolver falls through to
 * MODEL_DEFAULT, and A6 can set and CLEAR the column (review P2-3 rollback
 * hatch). Audit rows land in the real table (review S7). Test methods run
 * WITHOUT a Spring-managed transaction (NOT_SUPPORTED) so the service
 * transactions commit and their effects are observable on real rows. Local
 * machines without Docker skip this class; the 123 testbed covers it
 * (AGENTS §5b).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Import({
        CalibrationLifecycleAdminService.class,
        JpaDeviceCalibrationSessionRepositoryImpl.class,
        JpaDeviceGpsQualityRepositoryImpl.class,
        JpaAuditLogRepositoryImpl.class,
})
class CalibrationLifecycleAdminIntegrationTest {

    /** V9 seed farm — the session farm FK must resolve. The DEVICE is
     * created per test case: the T2/T3 persistence classes share this
     * testbed DB per run and pin seed device 1's rows, so this class must
     * never write there (a shared fixed id would trip their exact-set
     * assertions on session history and the markTrustStart NULL-only
     * precondition). */
    private static final Long FARM_ID = 1L;
    private static final Long TENANT_ID = 1L;
    private static final Long OPERATOR_USER_ID = 2L;
    private static final Instant LOWER_BOUND = TrustStartPolicy.TRUST_START_LOWER_BOUND;

    @Autowired
    private CalibrationLifecycleAdminService adminService;
    @Autowired
    private DeviceCalibrationSessionRepository sessionRepository;
    @Autowired
    private jakarta.persistence.EntityManager entityManager;
    @Autowired
    private DeviceGpsQualityRepository qualityRepository;
    @Autowired
    private AuditLogRepository auditLogRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockBean
    private DeviceGpsQualityRecomputeService recomputeService;
    @MockBean
    private IoTQueryPort iotQueryPort;
    /** Feeds the resolver's CALIBRATION_POINT source: no rest frames → the
     * source yields nothing, so a resolver fallthrough lands on
     * MODEL_DEFAULT — the observable end of the acceptance-4② chain. */
    @MockBean
    private DeviceSignalPort deviceSignalPort;

    // ── A5 ───────────────────────────────────────────────────────────────

    @Test
    void a5InvalidatesEveryCompletedSessionIncludingSecondNewest_resolverFallsToDefault() {
        Long deviceId = freshDevice();
        // Sibling methods share one committed testbed DB per run (NOT_SUPPORTED),
        // so count the pre-existing live COMPLETED rows instead of assuming
        // the table starts empty; the new pair is asserted by identity.
        long liveBefore = countLiveCompleted(deviceId);
        DeviceCalibrationSession secondNewest =
                tx(() -> sessionRepository.save(completedSession(deviceId,
                        Instant.now().minusSeconds(7200), "8.40")));
        DeviceCalibrationSession newest =
                tx(() -> sessionRepository.save(completedSession(deviceId,
                        Instant.now().minusSeconds(600), "9.90")));

        // Before the event the resolver sits on the newest session (4②
        // precondition: the older one is the resurrect-by-fallthrough bug).
        assertThat(resolver().resolve(deviceId).source()).isEqualTo("CALIBRATION_SESSION");

        var result = adminService.invalidate(
                deviceId, "FIRMWARE_UPGRADE", "ops@platform", OPERATOR_USER_ID);

        // The scope assertion on real rows: the count covers EVERY live
        // COMPLETED row (fixtures + any leftovers) — invalidating only the
        // newest would leave secondNewest out and fail this arithmetic.
        assertThat(result.invalidatedCount()).isEqualTo(liveBefore + 2);
        for (DeviceCalibrationSession session : List.of(secondNewest, newest)) {
            DeviceCalibrationSession reloaded =
                    sessionRepository.findById(session.getId()).orElseThrow();
            assertThat(reloaded.getInvalidatedAt()).isNotNull();
            assertThat(reloaded.getInvalidationReason()).isEqualTo("FIRMWARE_UPGRADE");
        }
        // NOTHING live remains — the second-newest can no longer shadow in.
        assertThat(countLiveCompleted(deviceId)).isZero();
        assertThat(sessionRepository
                .findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                        deviceId, "COMPLETED")).isEmpty();

        // Resolver fallthrough observable (acceptance 4②): priority 1 empty,
        // static sources empty → MODEL_DEFAULT.
        assertThat(resolver().resolve(deviceId).source()).isEqualTo("MODEL_DEFAULT");

        // Linked trust-start reset (spec §2.1 writer 2): written to the row.
        DeviceGpsQuality quality = qualityRepository.findById(deviceId).orElseThrow();
        assertThat(quality.getEffectiveSince()).isNotNull();
        assertThat(quality.getEffectiveSince()).isAfterOrEqualTo(LOWER_BOUND);
        assertThat(quality.getEffectiveSince()).isBeforeOrEqualTo(Instant.now());
        // TIMESTAMPTZ stores microseconds; the in-memory Instant carries
        // nanoseconds — compare with a tolerance, not equality.
        assertThat(result.effectiveSince()).isCloseTo(
                quality.getEffectiveSince(), within(1, ChronoUnit.MILLIS));

        // The Task-8 prerequisite: recompute triggered for this device.
        verify(recomputeService).recompute(deviceId);
    }

    /** Live (COMPLETED, not invalidated) session count for the test device. */
    private long countLiveCompleted(Long deviceId) {
        return sessionRepository.findByDeviceIdOrderByStartedAtDesc(deviceId, 100).stream()
                .filter(s -> "COMPLETED".equals(s.getStatus()) && s.getInvalidatedAt() == null)
                .count();
    }

    @Test
    void a5ResetsAnExistingTrustStart_writer2Unconditional() {
        Long deviceId = freshDevice();
        // Pre-existing manual trust start (an A6 correction made earlier)…
        adminService.setTrustStart(deviceId,
                Instant.parse("2026-12-19T08:00:00Z"), "ops@platform", OPERATOR_USER_ID);
        assertThat(qualityRepository.findById(deviceId).orElseThrow()
                .getEffectiveSince())
                .isEqualTo(Instant.parse("2026-12-19T08:00:00Z"));

        // …must be RESET (not kept) by an invalidation event — writer 2 has
        // no "NULL-only" restriction, unlike the bind-time writer 1.
        adminService.invalidate(deviceId, "HARDWARE_SWAP", "ops@platform", OPERATOR_USER_ID);

        Instant after = qualityRepository.findById(deviceId).orElseThrow().getEffectiveSince();
        assertThat(after).isNotEqualTo(Instant.parse("2026-12-19T08:00:00Z"));
        assertThat(after).isAfter(Instant.now().minusSeconds(60));
    }

    @Test
    void a5AuditRowsLandInRealTable() {
        Long deviceId = freshDevice();
        tx(() -> sessionRepository.save(completedSession(deviceId,
                Instant.now().minusSeconds(600), "9.90")));
        // Audit rows from a sibling method's earlier invalidation share the
        // table — assert the DELTA, not an absolute size.
        long auditsBefore = auditLogRepository.findAll(
                1, 1000, null, null, "CALIBRATION_INVALIDATED", null, null).size();

        adminService.invalidate(deviceId, "MANUAL", "ops@platform", OPERATOR_USER_ID);

        List<AuditLog> audits = auditLogRepository.findAll(
                1, 1000, null, null, "CALIBRATION_INVALIDATED", null, null);
        assertThat(audits).hasSize((int) auditsBefore + 1);
        // The newest row is this event's (findAll sorts newest first).
        assertThat(audits.get(0).getDetails().get("operator")).isEqualTo("ops@platform");
        assertThat(audits.get(0).getOperatorRole()).isEqualTo("PLATFORM_ADMIN");
        assertThat(audits.get(0).getDetails().get("invalidatedSessionCount")).isEqualTo(1);
    }

    // ── A6 ───────────────────────────────────────────────────────────────

    @Test
    void a6SetThenClear_roundTripLeavesColumnNull_p2_3() {
        Long deviceId = freshDevice();

        // Set: the value lands on the real row (clamped floor respected).
        var setResult = adminService.setTrustStart(deviceId,
                Instant.parse("2026-12-19T08:00:00Z"), "ops@platform", OPERATOR_USER_ID);
        assertThat(setResult.effectiveSince()).isEqualTo(Instant.parse("2026-12-19T08:00:00Z"));
        assertThat(qualityRepository.findById(deviceId).orElseThrow().getEffectiveSince())
                .isEqualTo(Instant.parse("2026-12-19T08:00:00Z"));

        // Clear (P2-3 rollback hatch): the column returns to NULL — the
        // §4.3 escape hatch after an over-eager start.
        var clearResult = adminService.setTrustStart(deviceId, null,
                "ops@platform", OPERATOR_USER_ID);
        assertThat(clearResult.effectiveSince()).isNull();
        assertThat(qualityRepository.findById(deviceId).orElseThrow().getEffectiveSince())
                .isNull();
    }

    @Test
    void a6PreFloorValueClampedToHdopMomentOnRealRow() {
        Long deviceId = freshDevice();

        adminService.setTrustStart(deviceId, Instant.parse("2026-12-01T00:00:00Z"),
                "ops@platform", OPERATOR_USER_ID);

        assertThat(qualityRepository.findById(deviceId).orElseThrow().getEffectiveSince())
                .isEqualTo(LOWER_BOUND);
    }

    // ── helpers ──────────────────────────────────────────────────────────

    /**
     * A fresh ACTIVE TRACKER row per case via native INSERT with an explicit
     * high id: the testbed DB persists across runs (so a fixed or short EUI
     * would collide on the unique/varchar(16) constraints), the devices
     * sequence is nowhere near this range, and each case gets its own device
     * so committed rows never leak between cases or into the T2/T3 classes
     * that pin seed device 1.
     */
    private Long freshDevice() {
        long suffix = System.nanoTime() % 90_000_000L;
        Long deviceId = 910_000_000L + suffix;
        String eui = String.format("aa5a01ff%08x", suffix);
        tx(() -> {
            entityManager.createNativeQuery(
                    "INSERT INTO devices (id, tenant_id, device_code, device_type, "
                            + "dev_eui, status, created_at, updated_at) "
                            + "VALUES (:id, :tenantId, :code, 'TRACKER', :eui, 'ACTIVE', NOW(), NOW())")
                    .setParameter("id", deviceId)
                    .setParameter("tenantId", TENANT_ID)
                    .setParameter("code", "LC-LIFECYCLE-" + suffix)
                    .setParameter("eui", eui)
                    .executeUpdate();
            return null;
        });
        when(iotQueryPort.findDeviceLifecycleStatus(deviceId)).thenReturn(Optional.of("ACTIVE"));
        return deviceId;
    }

    /** A real resolver over the real session rows; both passive static
     * sources yield nothing (no rest frames, P6 off by default). */
    private StaticErrorResolver resolver() {
        GpsQualityProperties properties = new GpsQualityProperties();
        when(deviceSignalPort.findRestFrames(any(), any(), any(), any())).thenReturn(List.of());
        return new StaticErrorResolver(sessionRepository,
                new CalibrationPointStaticSource(deviceSignalPort, properties, qualityRepository,
                        // Tier verdict false (LEGACY) — filter never fires here.
                        org.mockito.Mockito.mock(GnssLinkTierService.class)),
                // P6 is off by default → the resolver never reaches its repo.
                new ReportedAccuracyStaticSource(null, qualityRepository, null),
                properties, new CalibrationProperties());
    }

    private DeviceCalibrationSession completedSession(Long deviceId, Instant endedAt, String eP90) {
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setDeviceId(deviceId);
        session.setFarmId(FARM_ID);
        session.setAnchorLat(new BigDecimal("30.1234567"));
        session.setAnchorLng(new BigDecimal("120.7654321"));
        session.setBasisLat(new BigDecimal("30.1235000"));
        session.setBasisLng(new BigDecimal("120.7654000"));
        session.setStartedAt(endedAt.minusSeconds(3600));
        session.setEndedAt(endedAt);
        session.setStatus("COMPLETED");
        session.setFrameCount(52);
        session.setEP90M(new BigDecimal(eP90));
        session.setSource("RANCHER_SESSION");
        return session;
    }

    private <T> T tx(Supplier<T> work) {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return template.execute(status -> work.get());
    }
}
