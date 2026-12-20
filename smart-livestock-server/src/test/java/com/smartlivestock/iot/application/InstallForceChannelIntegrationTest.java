package com.smartlivestock.iot.application;

import com.smartlivestock.iot.application.command.InstallDeviceCommand;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceStatus;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.port.CalibrationQueryPort;
import com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.iot.infrastructure.persistence.JpaDeviceRepositoryImpl;
import com.smartlivestock.iot.infrastructure.persistence.JpaInstallationRepositoryImpl;
import com.smartlivestock.ranch.application.quality.CalibrationProperties;
import com.smartlivestock.ranch.application.quality.DeviceGpsQualityRecomputeService;
import com.smartlivestock.ranch.application.service.DeviceAlertLifecycleService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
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
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * OQ8 force-bind channel on real rows (lifecycle plan 2026-12-19 Task 6,
 * review ISS-01, spec §1.7): with enforce-before-install ON, an
 * uncalibrated ACTIVE TRACKER is still blocked on the regular W1 path, but
 * {@code install(command, skipCalibrationGate=true)} binds it — the ONLY
 * exemption. Every pre-existing check survives the force: INACTIVE device,
 * an already-active installation, the same-type livestock conflict. A
 * forced bind does NOT fabricate a valid calibration
 * ({@code calibrationStatus} stays MISSING) while the trust start still
 * lands (writer 1, spec §2.1 — bind success is calibration-independent).
 * Local machines without Docker skip this class; the 123 testbed covers it.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        // The grey-rollout switch under test: gate enforced, so the force
        // channel's exemption is observable against a live block.
        "smartlivestock.calibration.enforce-before-install=true"
})
@Import({
        InstallationApplicationService.class,
        CalibrationGateService.class,
        CalibrationQueryAdapter.class,
        CalibrationProperties.class,
        JpaDeviceRepositoryImpl.class,
        JpaInstallationRepositoryImpl.class,
        JpaDeviceCalibrationSessionRepositoryImpl.class,
        JpaDeviceGpsQualityRepositoryImpl.class,
})
class InstallForceChannelIntegrationTest {

    /** V9 seed farm (tenant 1). Livestock ids and EUIs here are unused by
     * the Task-5 classes sharing this testbed DB per JVM run; WITHIN this
     * class each committed install reserves its livestock, so the same-type
     * conflict test uses its own 71/72 pair — a reused livestock would trip
     * the legacy conflict BEFORE the assertion point (wrong failure). */
    private static final Long TENANT_ID = 1L;
    private static final Long OPERATOR_ID = 2L;

    @Autowired
    private InstallationApplicationService installationService;
    @Autowired
    private CalibrationQueryPort calibrationQueryPort;
    @Autowired
    private DeviceRepository deviceRepository;
    @Autowired
    private InstallationRepository installationRepository;
    @Autowired
    private DeviceGpsQualityRepository qualityRepository;

    @MockBean
    private RanchQueryPort ranchQueryPort;
    @MockBean
    private SignalRevisionService signalRevisionService;
    @MockBean
    private DeviceAlertLifecycleService deviceAlertLifecycleService;
    @MockBean
    private DeviceGpsQualityRecomputeService recomputeService;

    @Test
    void regularPathStillBlocksButForceChannelBindsUncalibratedTracker() {
        Device device = persistActiveDevice("aa5a0103ff000021", DeviceType.TRACKER);
        Long livestockId = 61L;

        // Control: the regular W1 path still answers 409 under enforce=on.
        assertThatThrownBy(() -> installationService.install(
                new InstallDeviceCommand(device.getId(), livestockId, OPERATOR_ID)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.DEVICE_CALIBRATION_REQUIRED));
        assertThat(installationRepository.findActiveByDeviceId(device.getId())).isEmpty();

        // Force: the ONLY exemption — the same command, gate skipped.
        var forced = installationService.install(
                new InstallDeviceCommand(device.getId(), livestockId, OPERATOR_ID), true);

        assertThat(forced.deviceId()).isEqualTo(device.getId());
        assertThat(installationRepository.findActiveByDeviceId(device.getId())).isPresent();

        // Forcing does not fabricate calibration: status stays MISSING and
        // the binding gate would still reject the device if it were ever
        // re-checked without the force flag (spec §1.7 semantics).
        var status = calibrationQueryPort.calibrationStatus(device.getId());
        assertThat(status.status())
                .isEqualTo(CalibrationStatusInfo.Status.MISSING);
        assertThat(calibrationQueryPort.hasValidCalibration(device.getId())).isFalse();

        // Trust start still lands with the bind (writer 1, spec §2.1).
        DeviceGpsQuality quality = qualityRepository.findById(device.getId()).orElseThrow();
        assertThat(quality.getEffectiveSince()).isNotNull();
        assertThat(quality.getEffectiveSince())
                .isAfterOrEqualTo(CalibrationQueryAdapter.TRUST_START_LOWER_BOUND);
        assertThat(quality.getEffectiveSince()).isBeforeOrEqualTo(Instant.now());
    }

    @Test
    void forceKeepsTheInactiveDeviceCheck() {
        Device device = persistDevice("aa5a0103ff000022", DeviceType.TRACKER,
                DeviceStatus.INVENTORY);

        assertThatThrownBy(() -> installationService.install(
                new InstallDeviceCommand(device.getId(), 62L, OPERATOR_ID), true))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.DEVICE_NOT_ACTIVE));
        assertThat(installationRepository.findActiveByDeviceId(device.getId())).isEmpty();
    }

    @Test
    void forceKeepsTheActiveInstallationConflictCheck() {
        Device device = persistActiveDevice("aa5a0103ff000023", DeviceType.TRACKER);
        installationService.install(
                new InstallDeviceCommand(device.getId(), 63L, OPERATOR_ID), true);

        // Second bind attempt on the same device must still conflict even
        // through the force channel (仅豁免标定项 — the rest stays).
        assertThatThrownBy(() -> installationService.install(
                new InstallDeviceCommand(device.getId(), 62L, OPERATOR_ID), true))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.STATE_CONFLICT));
        // The original binding is untouched.
        assertThat(installationRepository.findActiveByDeviceId(device.getId()))
                .hasValueSatisfying(i -> assertThat(i.getLivestockId()).isEqualTo(63L));
    }

    @Test
    void forceKeepsTheSameTypeLivestockConflictCheck() {
        Device first = persistActiveDevice("aa5a0103ff000024", DeviceType.TRACKER);
        Device second = persistActiveDevice("aa5a0103ff000025", DeviceType.TRACKER);
        installationService.install(
                new InstallDeviceCommand(first.getId(), 71L, OPERATOR_ID), true);

        // Livestock 71 already carries a TRACKER (the bind above) — a second
        // one must still be rejected even through the force channel.
        assertThatThrownBy(() -> installationService.install(
                new InstallDeviceCommand(second.getId(), 71L, OPERATOR_ID), true))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.STATE_CONFLICT));
        assertThat(installationRepository.findActiveByDeviceId(second.getId())).isEmpty();
    }

    // ── helpers ──────────────────────────────────────────────────────────

    private Device persistActiveDevice(String eui, DeviceType type) {
        return persistDevice(eui, type, DeviceStatus.ACTIVE);
    }

    private Device persistDevice(String eui, DeviceType type, DeviceStatus status) {
        Device device = new Device();
        device.setTenantId(TENANT_ID);
        device.setDeviceCode("IT-" + eui);
        device.setSerialNo(eui);
        device.setDevEui(eui);
        device.setDeviceType(type);
        device.setStatus(status);
        return deviceRepository.save(device);
    }
}
