package com.smartlivestock.iot.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.identity.infrastructure.persistence.JpaAuditLogRepositoryImpl;
import com.smartlivestock.iot.application.command.InstallDeviceCommand;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceStatus;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.model.TbDeviceBinding;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.iot.domain.port.dto.LivestockInfo;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.iot.domain.repository.TbDeviceBindingRepository;
import com.smartlivestock.iot.infrastructure.client.devicehub.DeviceHubClient;
import com.smartlivestock.iot.infrastructure.client.devicehub.dto.RegisterDeviceResult;
import com.smartlivestock.iot.infrastructure.client.ns.NsClient;
import com.smartlivestock.iot.infrastructure.client.thingsboard.TbClient;
import com.smartlivestock.iot.infrastructure.persistence.JpaDeviceRepositoryImpl;
import com.smartlivestock.iot.infrastructure.persistence.JpaInstallationRepositoryImpl;
import com.smartlivestock.iot.infrastructure.persistence.JpaTbDeviceBindingRepositoryImpl;
import com.smartlivestock.ranch.application.dto.CalibrationSessionDto;
import com.smartlivestock.ranch.application.quality.CalibrationProperties;
import com.smartlivestock.ranch.application.quality.CalibrationSessionService;
import com.smartlivestock.ranch.application.quality.DeviceGpsQualityRecomputeService;
import com.smartlivestock.ranch.application.quality.GpsQualityProperties;
import com.smartlivestock.ranch.application.service.DeviceAlertLifecycleService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.ranch.domain.port.dto.TrackDraftPoint;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.ranch.infrastructure.acl.CalibrationQueryAdapter;
import com.smartlivestock.ranch.infrastructure.persistence.JpaDeviceCalibrationSessionRepositoryImpl;
import com.smartlivestock.ranch.infrastructure.persistence.JpaDeviceGpsQualityRepositoryImpl;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * DB-backed proof that the W1/W2/W3 binding gate actually blocks, that the
 * 409 inside a provisioning transaction rolls the self-created device row
 * back with it, and that the P1-2 escape hatch stays open (lifecycle plan
 * 2026-12-19 Task 5, spec §1.3 + review P1-2): uncalibrated EUI → W2
 * no-livestock provision (device lands) → pre-binding calibration session
 * (Task 4 relaxed guard, real service) → W2 with livestock succeeds. With
 * enforce-before-install ON, whitelist-exempt types and validly calibrated
 * devices still pass through every path. Local machines without Docker skip
 * this class; the 123 testbed covers it (AGENTS §5b). Test methods run
 * WITHOUT a Spring-managed transaction ({@code NOT_SUPPORTED}) so service
 * transactions commit/roll back independently and the rollback effects of a
 * gate 409 are observable on the real rows.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        // Force-register the @ConditionalOnProperty DeviceHub path (W3).
        "smartlivestock.devicehub.enabled=true",
        // The grey-rollout switch under test: gate enforced.
        "smartlivestock.calibration.enforce-before-install=true"
})
@Import({
        InstallationApplicationService.class,
        TbDeviceProvisioningService.class,
        DeviceHubProvisioningService.class,
        CalibrationGateService.class,
        CalibrationQueryAdapter.class,
        CalibrationProperties.class,
        // The P1-2 chain calibrates through the REAL pre-binding session flow
        // (Task 4 relaxed guard + real finish statistics).
        CalibrationSessionService.class,
        GpsQualityProperties.class,
        JpaDeviceRepositoryImpl.class,
        JpaInstallationRepositoryImpl.class,
        JpaTbDeviceBindingRepositoryImpl.class,
        JpaDeviceCalibrationSessionRepositoryImpl.class,
        JpaDeviceGpsQualityRepositoryImpl.class,
        // Hand-written identity repo the provision paths audit through.
        JpaAuditLogRepositoryImpl.class
})
class InstallGateEnforceOnIntegrationTest {

    /** V9 seed: farm 1 (tenant 1). Installing tests each bind their OWN
     * livestock: NOT_SUPPORTED keeps committed install rows across methods AND
     * across the sibling enforce-off class (both slices share one testbed DB
     * per JVM run), so a shared livestock would collide — in the Optional-
     * typed active-install finder (NonUniqueResult) or in the legacy
     * livestockDeviceTypeConflict check that runs BEFORE the gate. Final
     * assignment — off class: tracker on 5/15/25; this class: CAPSULE on 6,
     * tracker on 35 (calibrated), 45 (P1-2 chain), 10 (409 probe, no write). */
    private static final Long FARM_ID = 1L;
    private static final Long TENANT_ID = 1L;
    private static final Long OPERATOR_ID = 2L;
    private static final BigDecimal ANCHOR_LAT = new BigDecimal("30.000000");
    private static final BigDecimal ANCHOR_LNG = new BigDecimal("120.000000");

    @Autowired
    private InstallationApplicationService installationService;
    @Autowired
    private TbDeviceProvisioningService tbProvisioningService;
    @Autowired
    private DeviceHubProvisioningService deviceHubProvisioningService;
    @Autowired
    private CalibrationSessionService calibrationSessionService;
    @Autowired
    private DeviceRepository deviceRepository;
    @Autowired
    private InstallationRepository installationRepository;
    @Autowired
    private TbDeviceBindingRepository bindingRepository;
    @Autowired
    private DeviceCalibrationSessionRepository sessionRepository;
    @Autowired
    private DeviceGpsQualityRepository qualityRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockBean
    private NsClient nsClient;
    @MockBean
    private TbClient tbClient;
    @MockBean
    private DeviceHubClient deviceHubClient;
    @MockBean
    private DeviceProfileRuleService profileRuleService;
    @MockBean
    private FamilyPriorCheckService familyPriorCheckService;
    @MockBean
    private RanchQueryPort ranchQueryPort;
    @MockBean
    private SignalRevisionService signalRevisionService;
    @MockBean
    private DeviceAlertLifecycleService deviceAlertLifecycleService;
    @MockBean
    private IoTQueryPort iotQueryPort;
    @MockBean
    private IdentityQueryPort identityQueryPort;
    // Plan Task 11: GNSS tiering — mocked to the LEGACY verdict (false) so
    // the real session service keeps its unfiltered liveStats read here.
    @MockBean
    private com.smartlivestock.ranch.application.quality.GnssLinkTierService gnssLinkTierService;
    // The chain proves the gate + adapter + session interplay; recomputing E
    // is Task 8+ territory and would drag half the quality pipeline in.
    @MockBean
    private DeviceGpsQualityRecomputeService recomputeService;

    @TestConfiguration
    static class SliceConfig {
        @Bean
        ObjectMapper sliceObjectMapper() {
            return new ObjectMapper();
        }

        @Bean
        TransactionTemplate sliceTransactionTemplate(PlatformTransactionManager transactionManager) {
            return new TransactionTemplate(transactionManager);
        }
    }

    // ── W1: install() blocks / exempts / passes ──────────────────────────

    @Test
    void w1UncalibratedTrackerRejected409WithBilingualMessageAndNoSideEffects() {
        Device device = persistActiveDevice("aa5a0103ff000011", DeviceType.TRACKER);

        assertThatThrownBy(() -> installationService.install(
                // Livestock 10: tracker-free AND unused by the off-path class —
                // the two classes share one testbed DB across a full run, so a
                // shared livestock would trip the legacy livestockDeviceType-
                // Conflict check BEFORE the gate (STATE_CONFLICT, wrong error).
                new InstallDeviceCommand(device.getId(), 10L, OPERATOR_ID)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getCode())
                            .isEqualTo(ErrorCode.DEVICE_CALIBRATION_REQUIRED);
                    assertThat(apiEx.getMessage())
                            .isEqualTo("error.deviceCalibrationRequired");
                    assertThat(apiEx.getMessageArgs()).containsExactly(device.getId());
                });

        // No installation, no trust start — the gate sat before both writes.
        assertThat(installationRepository.findActiveByDeviceId(device.getId())).isEmpty();
        assertThat(qualityRepository.findById(device.getId())).isEmpty();

        // Both shipped locales resolve the key (spec §1.3 rule 3), mirroring
        // the production MessageSource basename + UTF-8 encoding.
        ResourceBundleMessageSource messages = new ResourceBundleMessageSource();
        messages.setBasename("messages");
        messages.setDefaultEncoding("UTF-8");
        String zh = messages.getMessage("error.deviceCalibrationRequired",
                new Object[]{device.getId()}, Locale.SIMPLIFIED_CHINESE);
        String en = messages.getMessage("error.deviceCalibrationRequired",
                new Object[]{device.getId()}, Locale.ENGLISH);
        assertThat(zh).contains("标定").contains(String.valueOf(device.getId()));
        assertThat(en).contains("calibration").contains(String.valueOf(device.getId()));
    }

    @Test
    void w1CapsuleOutsideWhitelistPassesUncalibratedUnderEnforce() {
        // Whitelist exemption (spec §1.3 rule 1): a non-locating CAPSULE must
        // never be blocked — enforcing must not dead-lock non-GPS types.
        Device device = persistActiveDevice("aa5a0103ff000012", DeviceType.CAPSULE);
        Long livestockId = 6L;

        var result = installationService.install(
                new InstallDeviceCommand(device.getId(), livestockId, OPERATOR_ID));

        assertThat(result.deviceId()).isEqualTo(device.getId());
        assertThat(installationRepository.findActiveByDeviceId(device.getId())).isPresent();
        assertThat(qualityRepository.findById(device.getId()).orElseThrow()
                .getEffectiveSince()).isNotNull();
    }

    @Test
    void w1ValidlyCalibratedTrackerPassesUnderEnforce() {
        Device device = persistActiveDevice("aa5a0103ff000013", DeviceType.TRACKER);
        sessionRepository.save(completedSession(device.getId()));
        Long livestockId = 35L;

        var result = installationService.install(
                new InstallDeviceCommand(device.getId(), livestockId, OPERATOR_ID));

        assertThat(result.deviceId()).isEqualTo(device.getId());
        assertThat(installationRepository.findActiveByDeviceId(device.getId())).isPresent();
        assertThat(qualityRepository.findById(device.getId()).orElseThrow()
                .getEffectiveSince()).isNotNull();
    }

    // ── W2/W3: the gate 409 rolls the self-created device row back ───────

    @Test
    void w2UncalibratedTracker409RollsBackSelfCreatedDeviceBindingAndInstall() {
        String eui = "aa5a0103ff000014";
        stubTbPathTo(eui, DeviceType.TRACKER, 5L);

        // provision() is @Transactional: the gate 409 must roll the whole
        // provisioning transaction back — including the device row it created
        // moments earlier (review P1-2 deadlock rationale, proven on rows).
        assertThatThrownBy(() -> requiresNew().execute(status ->
                tbProvisioningService.provision(
                        new TbDeviceProvisioningService.ProvisionCommand(
                                eui, null, DeviceType.TRACKER, 5L),
                        TENANT_ID, FARM_ID, OPERATOR_ID)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.DEVICE_CALIBRATION_REQUIRED));

        assertThat(deviceRepository.findAllByDevEuiIncludeDeleted(eui)).isEmpty();
        // The binding write precedes the install write in the SAME provision
        // transaction: with the device and binding rolled back, no install
        // row can have survived the same rollback.
        assertThat(bindingRepository.findByProviderAndExternalDeviceId(
                TbDeviceBinding.PROVIDER_THINGSBOARD, "tb-" + eui)).isEmpty();
    }

    @Test
    void w3UncalibratedTracker409RollsBackSelfCreatedDeviceBindingAndInstall() {
        String eui = "aa5a0103ff000015";
        stubHubPathTo(eui, DeviceType.TRACKER, 5L);

        assertThatThrownBy(() -> requiresNew().execute(status ->
                deviceHubProvisioningService.provision(
                        new DeviceHubProvisioningService.ProvisionCommand(
                                eui, null, DeviceType.TRACKER, 5L),
                        TENANT_ID, FARM_ID, OPERATOR_ID)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.DEVICE_CALIBRATION_REQUIRED));

        assertThat(deviceRepository.findAllByDevEuiIncludeDeleted(eui)).isEmpty();
        assertThat(bindingRepository.findByProviderAndExternalDeviceId(
                TbDeviceBinding.PROVIDER_THINGSBOARD, "tb-hub-" + eui)).isEmpty();
    }

    // ── P1-2: the no-livestock escape hatch keeps enforce=on deadlock-free ─

    @Test
    void p12FullChainProvisionUncalibratedCalibrateThroughRealSessionReprovision() {
        String eui = "aa5a0103ff000016";
        stubTbPathTo(eui, DeviceType.TRACKER, 45L);

        // 1. Uncalibrated EUI enters through the no-livestock W2 provision —
        //    the gate must not fire there, or every fresh device would deadlock.
        var first = tbProvisioningService.provision(
                new TbDeviceProvisioningService.ProvisionCommand(eui, null, DeviceType.TRACKER, null),
                TENANT_ID, FARM_ID, OPERATOR_ID);
        assertThat(first.localDeviceId()).isNotNull();
        assertThat(first.deviceStatus()).isEqualTo("ACTIVE");
        assertThat(first.installationCreated()).isFalse();
        Long deviceId = first.localDeviceId();
        assertThat(installationRepository.findActiveByDeviceId(deviceId)).isEmpty();
        // No install → no trust start yet; calibration state is MISSING.
        assertThat(qualityRepository.findById(deviceId)).isEmpty();

        // 2. A2 pre-binding session on the unbound ACTIVE device (Task 4
        //    relaxed guard — real service, real finish statistics). The IoT
        //    port stubs MUST precede create(): its guard already reads the
        //    device lifecycle status and tenant through the port.
        stubAnchorClusterFrames(deviceId);
        CalibrationSessionDto created = calibrationSessionService.create(
                FARM_ID, deviceId, ANCHOR_LAT, ANCHOR_LNG, OPERATOR_ID);
        CalibrationSessionDto finished = calibrationSessionService.finish(FARM_ID, created.id());
        assertThat(finished.status()).isEqualTo("COMPLETED");
        assertThat(finished.eP90M()).isNotNull();

        // 3. Re-provision WITH the livestock: the gate reads the fresh valid
        //    calibration through the real adapter and lets the bind through.
        var second = tbProvisioningService.provision(
                new TbDeviceProvisioningService.ProvisionCommand(eui, null, DeviceType.TRACKER, 45L),
                TENANT_ID, FARM_ID, OPERATOR_ID);

        assertThat(second.installationCreated()).isTrue();
        assertThat(second.localDeviceId()).isEqualTo(deviceId);
        assertThat(installationRepository.findActiveByDeviceId(deviceId)).isPresent();
        DeviceGpsQuality quality = qualityRepository.findById(deviceId).orElseThrow();
        assertThat(quality.getEffectiveSince()).isNotNull();
        assertThat(quality.getEffectiveSince())
                .isAfterOrEqualTo(CalibrationQueryAdapter.TRUST_START_LOWER_BOUND);
        assertThat(quality.getEffectiveSince()).isBeforeOrEqualTo(Instant.now());
    }

    // ── helpers ───────────────────────────────────────────────────────────

    /** Template for service calls whose transactional outcome must be
     * observable independently of the (NOT_SUPPORTED) test body. */
    private TransactionTemplate requiresNew() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return template;
    }

    /** Persists an ACTIVE device of the given type in its own transaction. */
    private Device persistActiveDevice(String eui, DeviceType type) {
        return tx(() -> {
            Device device = new Device();
            device.setTenantId(TENANT_ID);
            device.setDeviceCode("IT-" + eui);
            device.setSerialNo(eui);
            device.setDevEui(eui);
            device.setDeviceType(type);
            device.setStatus(DeviceStatus.ACTIVE);
            return deviceRepository.save(device);
        });
    }

    /** External-client stubs so the TB path provisions the EUI as {@code type}.
     * The tbDeviceId derives from the EUI so committed binding rows from other
     * tests never collide on provider+externalDeviceId. */
    private void stubTbPathTo(String eui, DeviceType type, Long livestockId) {
        String profileName = "profile-" + type.name();
        when(nsClient.findDeviceByEui(eui)).thenReturn(Optional.of(
                new NsClient.NsDevice(eui, 89, 18, "ns-" + eui)));
        when(tbClient.fetchDeviceProfiles()).thenReturn(Map.of("profile-1", profileName));
        when(profileRuleService.resolveActiveTypeMap()).thenReturn(Map.of(profileName, type));
        when(tbClient.findDevices(eui)).thenReturn(List.of(
                new TbClient.TbDeviceView("tb-" + eui, eui, "profile-1")));
        when(familyPriorCheckService.check(eui, type)).thenReturn(Optional.empty());
        when(ranchQueryPort.findAllByFarmId(FARM_ID)).thenReturn(List.of(
                new LivestockInfo(livestockId, FARM_ID, "SL-2024-005", "FEMALE", null, null)));
    }

    /** External-client stubs so the DeviceHub path registers the EUI. */
    private void stubHubPathTo(String eui, DeviceType type, Long livestockId) {
        when(deviceHubClient.register(any())).thenReturn(
                new RegisterDeviceResult(7L, eui, "LIVESTOCK", "tb-hub-" + eui, "ACTIVE", "REGISTERED"));
        when(familyPriorCheckService.check(eui, type)).thenReturn(Optional.empty());
        when(ranchQueryPort.findAllByFarmId(FARM_ID)).thenReturn(List.of(
                new LivestockInfo(livestockId, FARM_ID, "SL-2024-005", "FEMALE", null, null)));
    }

    /** Session finish reads frames through the IoT port: a tight cluster at
     * the anchor passes the keep-in gauge and clears staticMinFrames (20). */
    private void stubAnchorClusterFrames(Long deviceId) {
        List<TrackDraftPoint> frames = new ArrayList<>();
        for (int i = 0; i < 22; i++) {
            frames.add(new TrackDraftPoint(ANCHOR_LAT, ANCHOR_LNG, 1.5,
                    Instant.now().minusSeconds(600 - i * 10L)));
        }
        when(iotQueryPort.findTrackPoints(eq(deviceId), any(Instant.class), any(Instant.class), eq(false)))
                .thenReturn(frames);
        when(iotQueryPort.findDeviceLifecycleStatus(deviceId)).thenReturn(Optional.of("ACTIVE"));
        when(iotQueryPort.findDeviceTenantId(deviceId)).thenReturn(Optional.of(TENANT_ID));
        when(identityQueryPort.findFarmById(FARM_ID)).thenReturn(Optional.of(
                new FarmInfo(FARM_ID, TENANT_ID, "Demo Farm", null, null)));
    }

    /** Valid COMPLETED session (fresh, e_p90 set, not invalidated). */
    private DeviceCalibrationSession completedSession(Long deviceId) {
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setDeviceId(deviceId);
        session.setFarmId(FARM_ID);
        session.setAnchorLat(ANCHOR_LAT);
        session.setAnchorLng(ANCHOR_LNG);
        session.setBasisLat(new BigDecimal("30.000100"));
        session.setBasisLng(new BigDecimal("120.000100"));
        session.setStartedAt(Instant.now().minusSeconds(3600));
        session.setEndedAt(Instant.now().minusSeconds(600));
        session.setStatus("COMPLETED");
        session.setFrameCount(52);
        session.setEP90M(new BigDecimal("8.40"));
        session.setSource("RANCHER_SESSION");
        session.setCreatedAt(Instant.now());
        return session;
    }

    /** Runs work in its own committed transaction (NOT_SUPPORTED test body). */
    private <T> T tx(Supplier<T> work) {
        return transactionTemplate.execute(status -> work.get());
    }
}
