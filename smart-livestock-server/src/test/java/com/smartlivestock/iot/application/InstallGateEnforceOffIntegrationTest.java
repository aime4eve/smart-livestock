package com.smartlivestock.iot.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.identity.infrastructure.persistence.JpaAuditLogRepositoryImpl;
import com.smartlivestock.iot.application.command.InstallDeviceCommand;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceStatus;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.port.CalibrationQueryPort;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.iot.domain.port.dto.LivestockInfo;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.iot.infrastructure.client.devicehub.DeviceHubClient;
import com.smartlivestock.iot.infrastructure.client.devicehub.dto.RegisterDeviceResult;
import com.smartlivestock.iot.infrastructure.client.ns.NsClient;
import com.smartlivestock.iot.infrastructure.client.thingsboard.TbClient;
import com.smartlivestock.iot.infrastructure.persistence.JpaDeviceRepositoryImpl;
import com.smartlivestock.iot.infrastructure.persistence.JpaInstallationRepositoryImpl;
import com.smartlivestock.iot.infrastructure.persistence.JpaTbDeviceBindingRepositoryImpl;
import com.smartlivestock.ranch.application.quality.CalibrationProperties;
import com.smartlivestock.ranch.application.service.DeviceAlertLifecycleService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.ranch.infrastructure.acl.CalibrationQueryAdapter;
import com.smartlivestock.ranch.infrastructure.persistence.JpaDeviceCalibrationSessionRepositoryImpl;
import com.smartlivestock.ranch.infrastructure.persistence.JpaDeviceGpsQualityRepositoryImpl;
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
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * DB-backed grey-rollout regression for the W1/W2/W3 binding-gate mounting
 * (lifecycle plan 2026-12-19 Task 5, spec §1.3): with
 * {@code enforce-before-install} OFF the three install paths must behave
 * exactly as before Task 5 — an uncalibrated ACTIVE tracker installs through
 * every path — while the bind-time trust start (spec §2.1 writer 1, a
 * storage-only write until Task 8 wires the pruning) still lands in
 * {@code device_gps_quality.effective_since} through the real ranch adapter.
 * Local machines without Docker skip this class; the 123 testbed covers it
 * (AGENTS §5b). Test methods run WITHOUT a Spring-managed transaction
 * ({@code NOT_SUPPORTED}) so the service calls commit their own transactions
 * and the real persistence effects are observable.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        // The DeviceHub path is @ConditionalOnProperty-gated: force-register
        // it in this slice so W3 is exercised like in the devicehub rollout.
        "smartlivestock.devicehub.enabled=true",
        // Grey-rollout default under test (explicit, mirrors application.yml).
        "smartlivestock.calibration.enforce-before-install=false"
})
@Import({
        InstallationApplicationService.class,
        TbDeviceProvisioningService.class,
        DeviceHubProvisioningService.class,
        CalibrationGateService.class,
        CalibrationQueryAdapter.class,
        CalibrationProperties.class,
        JpaDeviceRepositoryImpl.class,
        JpaInstallationRepositoryImpl.class,
        JpaTbDeviceBindingRepositoryImpl.class,
        JpaDeviceCalibrationSessionRepositoryImpl.class,
        JpaDeviceGpsQualityRepositoryImpl.class,
        // Hand-written identity repo the provision paths audit through.
        JpaAuditLogRepositoryImpl.class
})
class InstallGateEnforceOffIntegrationTest {

    /** V9 seed: farm 1 (tenant 1). Each test binds its OWN livestock —
     * NOT_SUPPORTED means committed install rows persist across methods, so
     * shared livestock would collide in findActiveByLivestockIdAndDeviceType
     * (Optional query → NonUniqueResult). Livestock 5/15/25 carry no seeded
     * tracker (device-index % 5 == 0 rows are skipped) nor capsule (only
     * multiples of 4 are seeded) in V10. */
    private static final Long FARM_ID = 1L;
    private static final Long TENANT_ID = 1L;
    private static final Long OPERATOR_ID = 2L;

    @Autowired
    private InstallationApplicationService installationService;
    @Autowired
    private TbDeviceProvisioningService tbProvisioningService;
    @Autowired
    private DeviceHubProvisioningService deviceHubProvisioningService;
    @Autowired
    private DeviceRepository deviceRepository;
    @Autowired
    private InstallationRepository installationRepository;
    @Autowired
    private DeviceGpsQualityRepository qualityRepository;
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

    // ── W1: install() legacy equivalence + trust-start storage ───────────

    @Test
    void w1OffInstallsUncalibratedTrackerExactlyAsBeforeAndStoresTrustStart() {
        Device device = persistActiveDevice("aa5a0103ff000001", DeviceType.TRACKER);
        Long livestockId = 5L;

        var result = installationService.install(
                new InstallDeviceCommand(device.getId(), livestockId, OPERATOR_ID));

        // Legacy outcome: the bind succeeded with no calibration on record.
        assertThat(result.deviceId()).isEqualTo(device.getId());
        assertThat(result.livestockId()).isEqualTo(livestockId);
        assertThat(installationRepository.findActiveByDeviceId(device.getId())).isPresent();

        // New storage-only write (spec §2.1 writer 1): clamped trust start on
        // the real row — no behavioural change until Task 8 wires the pruning.
        DeviceGpsQuality quality = qualityRepository.findById(device.getId()).orElseThrow();
        assertThat(quality.getEffectiveSince()).isNotNull();
        assertThat(quality.getEffectiveSince())
                .isAfterOrEqualTo(CalibrationQueryAdapter.TRUST_START_LOWER_BOUND);
        assertThat(quality.getEffectiveSince()).isBeforeOrEqualTo(Instant.now());
    }

    // ── W2: TB provision() legacy equivalence + trust-start storage ──────

    @Test
    void w2OffProvisionsUncalibratedTrackerWithLivestockExactlyAsBefore() {
        Long livestockId = 15L;
        stubTbPathTo("aa5a0103ff000002", DeviceType.TRACKER, livestockId);

        var result = tbProvisioningService.provision(
                new TbDeviceProvisioningService.ProvisionCommand(
                        "aa5a0103ff000002", null, DeviceType.TRACKER, livestockId),
                TENANT_ID, FARM_ID, OPERATOR_ID);

        assertThat(result.installationCreated()).isTrue();
        assertThat(result.deviceStatus()).isEqualTo("ACTIVE");
        assertThat(installationRepository.findActiveByDeviceId(result.localDeviceId())).isPresent();
        // Trust start on the real row, within both clamp bounds.
        DeviceGpsQuality quality = qualityRepository.findById(result.localDeviceId()).orElseThrow();
        assertThat(quality.getEffectiveSince()).isNotNull();
        assertThat(quality.getEffectiveSince())
                .isAfterOrEqualTo(CalibrationQueryAdapter.TRUST_START_LOWER_BOUND);
        assertThat(quality.getEffectiveSince()).isBeforeOrEqualTo(Instant.now());
    }

    // ── W3: DeviceHub provision() legacy equivalence + trust-start ───────

    @Test
    void w3OffProvisionsUncalibratedTrackerWithLivestockExactlyAsBefore() {
        Long livestockId = 25L;
        stubHubPathTo("aa5a0103ff000003", DeviceType.TRACKER, livestockId);

        var result = deviceHubProvisioningService.provision(
                new DeviceHubProvisioningService.ProvisionCommand(
                        "aa5a0103ff000003", null, DeviceType.TRACKER, livestockId),
                TENANT_ID, FARM_ID, OPERATOR_ID);

        assertThat(result.installationCreated()).isTrue();
        assertThat(result.deviceStatus()).isEqualTo("ACTIVE");
        assertThat(installationRepository.findActiveByDeviceId(result.localDeviceId())).isPresent();
        DeviceGpsQuality quality = qualityRepository.findById(result.localDeviceId()).orElseThrow();
        assertThat(quality.getEffectiveSince()).isNotNull();
        assertThat(quality.getEffectiveSince())
                .isAfterOrEqualTo(CalibrationQueryAdapter.TRUST_START_LOWER_BOUND);
        assertThat(quality.getEffectiveSince()).isBeforeOrEqualTo(Instant.now());
    }

    // ── helpers ───────────────────────────────────────────────────────────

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
     * The tbDeviceId is derived from the EUI so committed binding rows from
     * other tests never collide on provider+externalDeviceId. */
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
        when(deviceHubClient.register(org.mockito.ArgumentMatchers.any())).thenReturn(
                new RegisterDeviceResult(7L, eui, "LIVESTOCK", "tb-hub-" + eui, "ACTIVE", "REGISTERED"));
        when(familyPriorCheckService.check(eui, type)).thenReturn(Optional.empty());
        when(ranchQueryPort.findAllByFarmId(FARM_ID)).thenReturn(List.of(
                new LivestockInfo(livestockId, FARM_ID, "SL-2024-005", "FEMALE", null, null)));
    }

    /** Runs work in its own committed transaction (NOT_SUPPORTED test body). */
    private <T> T tx(Supplier<T> work) {
        return transactionTemplate.execute(status -> work.get());
    }
}
