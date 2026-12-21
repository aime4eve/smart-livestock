package com.smartlivestock.iot.application;

import com.smartlivestock.identity.domain.repository.AuditLogRepository;
import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceStatus;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.port.dto.LivestockInfo;
import com.smartlivestock.iot.domain.model.TbDeviceBinding;
import com.smartlivestock.iot.domain.port.CalibrationQueryPort;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.iot.domain.repository.TbDeviceBindingRepository;
import com.smartlivestock.iot.infrastructure.client.ns.NsClient;
import com.smartlivestock.iot.infrastructure.client.thingsboard.TbClient;
import com.smartlivestock.ranch.application.quality.CalibrationProperties;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TbDeviceProvisioningServiceTest {

    private static final String EUI = "001a0103ff000262";
    private static final Instant LATEST = Instant.ofEpochMilli(1787938283391L);

    @Mock private NsClient nsClient;
    @Mock private TbClient tbClient;
    @Mock private DeviceProfileRuleService profileRuleService;
    @Mock private DeviceRepository deviceRepository;
    @Mock private TbDeviceBindingRepository bindingRepository;
    @Mock private InstallationRepository installationRepository;
    @Mock private AuditLogRepository auditLogRepository;
    @Mock private RanchQueryPort ranchQueryPort;
    @Mock private FamilyPriorCheckService familyPriorCheckService;
    @Mock private CalibrationQueryPort calibrationQueryPort;

    private TbDeviceProvisioningService service;

    @BeforeEach
    void setUp() {
        service = serviceWith(new CalibrationProperties());
    }

    /**
     * Builds the service around a REAL gate so the tests pin the W2 mounting;
     * the gate matrix itself lives in CalibrationGateServiceTest.
     */
    private TbDeviceProvisioningService serviceWith(CalibrationProperties properties) {
        CalibrationGateService gate = new CalibrationGateService(properties, calibrationQueryPort);
        return new TbDeviceProvisioningService(nsClient, tbClient, profileRuleService,
                deviceRepository, bindingRepository, installationRepository, auditLogRepository,
                ranchQueryPort, familyPriorCheckService, gate, calibrationQueryPort);
    }

    @Test
    void normalizeEuiShouldLowercaseAndTrim() {
        assertThat(TbDeviceProvisioningService.normalizeEui(" 001A0103FF000262 "))
                .isEqualTo(EUI);
    }

    @Test
    void invalidEuiShouldFailBeforeExternalCalls() {
        assertThatThrownBy(() -> service.preflight("123", 1L))
                .isInstanceOf(Exception.class);
        verify(nsClient, never()).listDevices(any());
    }

    @Test
    void reconcileShouldBeReadOnlyAndReportMissingLocalLayers() {
        when(nsClient.listDevices(89)).thenReturn(List.of(
                new NsClient.NsDevice(EUI, 89, 18, "capsule-262")));
        when(tbClient.fetchDeviceProfiles()).thenReturn(Map.of("profile-1", "瘤胃胶囊-OC-配置-v2"));
        when(profileRuleService.resolveActiveTypeMap())
                .thenReturn(Map.of("瘤胃胶囊-OC-配置-v2", DeviceType.CAPSULE));
        when(tbClient.findDevices(EUI)).thenReturn(List.of(
                new TbClient.TbDeviceView("tb-1", EUI, "profile-1")));
        when(tbClient.fetchLatestTelemetryTs("tb-1")).thenReturn(LATEST);
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted(EUI, 1L))
                .thenReturn(List.of());

        var report = service.reconcile(89, 1L);
        var row = report.rows().get(0);

        assertThat(row.tbCandidates()).hasSize(1);
        assertThat(row.localDeviceId()).isNull();
        assertThat(row.bindingStatus()).isNull();
        assertThat(row.differenceCodes()).contains("LOCAL_MISSING");
        assertThat(row.importable()).isTrue();
        assertThat(row.action()).isEqualTo("CREATE_DEVICE_AND_BINDING");
        assertThat(report.counts().nsCount()).isEqualTo(1);
        verify(deviceRepository, never()).save(any());
        verify(bindingRepository, never()).save(any());
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    void reconcileShouldRejectCaseTwins() {
        when(nsClient.listDevices(89)).thenReturn(List.of(
                new NsClient.NsDevice(EUI, 89, 18, null)));
        when(tbClient.fetchDeviceProfiles()).thenReturn(Map.of("profile-1", "瘤胃胶囊-OC-配置-v2"));
        when(profileRuleService.resolveActiveTypeMap())
                .thenReturn(Map.of("瘤胃胶囊-OC-配置-v2", DeviceType.CAPSULE));
        when(tbClient.findDevices(EUI)).thenReturn(List.of(
                new TbClient.TbDeviceView("tb-lower", EUI, "profile-1"),
                new TbClient.TbDeviceView("tb-upper", EUI.toUpperCase(), "profile-1")));
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted(EUI, 1L))
                .thenReturn(List.of());

        var row = service.reconcile(89, 1L).rows().get(0);

        assertThat(row.tbCandidates()).extracting("tbDeviceId")
                .containsExactly("tb-lower", "tb-upper");
        assertThat(row.differenceCodes()).contains("TB_AMBIGUOUS");
        assertThat(row.importable()).isFalse();
        verify(tbClient, never()).fetchLatestTelemetryTs(anyString());
    }

    @Test
    void repeatedImportShouldReuseLocalDeviceAndBinding() {
        when(nsClient.listDevices(89)).thenReturn(List.of(
                new NsClient.NsDevice(EUI, 89, 18, null)));
        when(tbClient.fetchDeviceProfiles()).thenReturn(Map.of("profile-1", "瘤胃胶囊-OC-配置-v2"));
        when(profileRuleService.resolveActiveTypeMap())
                .thenReturn(Map.of("瘤胃胶囊-OC-配置-v2", DeviceType.CAPSULE));
        when(tbClient.findDevices(EUI)).thenReturn(List.of(
                new TbClient.TbDeviceView("tb-1", EUI, "profile-1")));

        Device created = device(100L, DeviceStatus.ACTIVE);
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted(EUI, 1L))
                .thenReturn(List.of())
                .thenReturn(List.of(created));
        when(deviceRepository.findByDeviceCode("TB-89-" + EUI)).thenReturn(Optional.empty());
        when(deviceRepository.save(any(Device.class))).thenAnswer(invocation -> {
            Device device = invocation.getArgument(0);
            device.setId(100L);
            return device;
        });
        when(bindingRepository.findByProviderAndExternalDeviceId("THINGSBOARD", "tb-1"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(binding(9L, 100L)));
        when(bindingRepository.findByDeviceIdAndProvider(100L, "THINGSBOARD"))
                .thenReturn(Optional.empty());
        when(bindingRepository.save(any(TbDeviceBinding.class))).thenAnswer(invocation -> {
            TbDeviceBinding binding = invocation.getArgument(0);
            if (binding.getId() == null) binding.setId(9L);
            return binding;
        });

        var first = service.importDevices(89,
                List.of(new TbDeviceProvisioningService.ImportItem(EUI, "tb-1", null)), 1L, 2L);
        var second = service.importDevices(89,
                List.of(new TbDeviceProvisioningService.ImportItem(EUI, "tb-1", null)), 1L, 2L);

        assertThat(first.results().get(0).result()).isEqualTo("IMPORTED");
        assertThat(second.results().get(0).result()).isEqualTo("ALREADY_BOUND");
        assertThat(second.results().get(0).localDeviceId()).isEqualTo(100L);
        assertThat(second.results().get(0).bindingId()).isEqualTo(9L);
        verify(deviceRepository, Mockito.times(2)).save(any(Device.class));
        verify(auditLogRepository, Mockito.times(2)).save(any());
    }

    @Test
    void provisionShouldRejectMovingInstalledDeviceToAnotherLivestock() {
        when(nsClient.findDeviceByEui(EUI)).thenReturn(Optional.of(
                new NsClient.NsDevice(EUI, 89, 18, "capsule")));
        when(tbClient.fetchDeviceProfiles()).thenReturn(Map.of("profile-1", "瘤胃胶囊-OC-配置-v2"));
        when(profileRuleService.resolveActiveTypeMap())
                .thenReturn(Map.of("瘤胃胶囊-OC-配置-v2", DeviceType.CAPSULE));
        when(tbClient.findDevices(EUI)).thenReturn(List.of(
                new TbClient.TbDeviceView("tb-1", EUI, "profile-1")));
        when(ranchQueryPort.findAllByFarmId(1L)).thenReturn(List.of(
                new LivestockInfo(9L, 1L, "ST-99", "MALE", null, null)));
        Device installed = device(133L, DeviceStatus.ACTIVE);
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted(EUI, 1L))
                .thenReturn(List.of(installed));
        when(installationRepository.findActiveByDeviceId(133L)).thenReturn(Optional.of(
                new Installation(133L, 1L, 2L)));

        assertThatThrownBy(() -> service.provision(
                new TbDeviceProvisioningService.ProvisionCommand(EUI, null, DeviceType.CAPSULE, 9L),
                1L, 1L, 2L)).isInstanceOf(Exception.class);

        verify(bindingRepository, never()).save(any());
        verify(installationRepository, never()).save(any());
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    void provisionShouldRejectWhenFamilyPriorConflictsWithMappedType() {
        // Issue #130: the App-echoed type and the rule-mapped type share the
        // same device_profile_rules origin, so a drifted rule (TRACKER family
        // flipped to CAPSULE) passes the existing deviceTypeMismatch check.
        // The independent family-prior fact (3 same-prefix TRACKERs) must block.
        stubTbInventoryMappedTo(DeviceType.CAPSULE);
        stubFamilyPriorConflict();

        assertThatThrownBy(() -> service.provision(
                new TbDeviceProvisioningService.ProvisionCommand(EUI, null, DeviceType.CAPSULE, null),
                1L, 1L, 2L))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.STATE_CONFLICT));

        verify(deviceRepository, never()).save(any(Device.class));
        verify(bindingRepository, never()).save(any());
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    void preflightShouldSurfaceFamilyPriorWarningWithoutChangingStatus() {
        stubTbInventoryMappedTo(DeviceType.CAPSULE);
        stubFamilyPriorConflict();

        var result = service.preflight(EUI, 1L);

        assertThat(result.typePriorWarning()).isEqualTo("family-prior:TRACKER");
        // Advisory only: the PENDING_* status machine must be untouched.
        assertThat(result.status()).isEqualTo("PENDING_TELEMETRY");
        // P1-2 triage (spec §1.6): no local device row → nothing ingested,
        // calibration status has nothing to derive from (both null/false).
        assertThat(result.localDeviceIngested()).isFalse();
        assertThat(result.calibrationStatus()).isNull();
    }

    @Test
    void preflightCarriesCalibrationStatusAndIngestionFlag() {
        // A4 (lifecycle plan 2026-12-19 Task 7): an ingested device carries
        // its four-state status derived through the port; the wizard guides
        // "calibrate first" from this field before the livestock pick.
        stubTbInventoryMappedTo(DeviceType.CAPSULE);
        when(tbClient.fetchLatestTelemetryTs("tb-1")).thenReturn(LATEST);
        when(deviceRepository.findAllByDevEuiIncludeDeleted(EUI)).thenReturn(List.of());
        Device existing = device(100L, DeviceStatus.ACTIVE);
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted(EUI, 1L))
                .thenReturn(List.of(existing));
        when(calibrationQueryPort.calibrationStatus(100L))
                .thenReturn(new com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo(
                        100L,
                        com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo.Status.EXPIRED,
                        Instant.now(), "MODEL_DEFAULT", false));

        var result = service.preflight(EUI, 1L);

        assertThat(result.localDeviceIngested()).isTrue();
        assertThat(result.localDeviceId()).isEqualTo(100L);
        assertThat(result.calibrationStatus()).isEqualTo("EXPIRED");
    }

    @Test
    void familyBelowThresholdShouldNotBlockProvisionNorWarn() {
        stubTbInventoryMappedTo(DeviceType.CAPSULE);
        // Small/spread family: the prior vote is not trusted, nothing blocks.
        when(familyPriorCheckService.check(EUI, DeviceType.CAPSULE))
                .thenReturn(Optional.empty());
        Device existing = device(100L, DeviceStatus.ACTIVE);
        when(deviceRepository.findAllByDevEuiIncludeDeleted(EUI)).thenReturn(List.of(existing));
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted(EUI, 1L))
                .thenReturn(List.of(existing));
        when(bindingRepository.findByDeviceIdAndProvider(100L, "THINGSBOARD"))
                .thenReturn(Optional.of(binding(9L, 100L)));
        when(bindingRepository.findByProviderAndExternalDeviceId("THINGSBOARD", "tb-1"))
                .thenReturn(Optional.of(binding(9L, 100L)));
        when(bindingRepository.save(any(TbDeviceBinding.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(installationRepository.findActiveByDeviceId(100L)).thenReturn(Optional.empty());
        // A4: preflight now derives the calibration status through the port
        // for any locally ingested device.
        when(calibrationQueryPort.calibrationStatus(100L))
                .thenReturn(new com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo(
                        100L,
                        com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo.Status.MISSING,
                        null, "MODEL_DEFAULT", false));

        var preflightResult = service.preflight(EUI, 1L);
        var provisionResult = service.provision(
                new TbDeviceProvisioningService.ProvisionCommand(EUI, null, DeviceType.CAPSULE, null),
                1L, 1L, 2L);

        assertThat(preflightResult.typePriorWarning()).isNull();
        assertThat(provisionResult.localDeviceId()).isEqualTo(100L);
        assertThat(provisionResult.deviceType()).isEqualTo("CAPSULE");
    }

    // ── W2 binding gate mounting (lifecycle plan 2026-12-19 Task 5) ───────

    /**
     * Stubs a clean fresh-device provision: the EUI is unknown locally, the
     * TB profile maps to {@code mappedType}. Strict-stub safe: the two
     * repository lookups that only run when a device already exists are
     * added by {@link #stubFreshProvisionForInstall(DeviceType)}.
     */
    private void stubFreshProvision(DeviceType mappedType) {
        String profileName = "profile-mapped-" + mappedType.name();
        when(nsClient.findDeviceByEui(EUI)).thenReturn(Optional.of(
                new NsClient.NsDevice(EUI, 89, 18, "ns-device")));
        when(tbClient.fetchDeviceProfiles()).thenReturn(Map.of("profile-1", profileName));
        when(profileRuleService.resolveActiveTypeMap()).thenReturn(Map.of(profileName, mappedType));
        when(tbClient.findDevices(EUI)).thenReturn(List.of(
                new TbClient.TbDeviceView("tb-1", EUI, "profile-1")));
        when(familyPriorCheckService.check(eq(EUI), eq(mappedType))).thenReturn(Optional.empty());
        when(deviceRepository.findAllByDevEuiIncludeDeleted(EUI)).thenReturn(List.of());
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted(EUI, 1L))
                .thenReturn(List.of());
        when(deviceRepository.findByDeviceCode(anyString())).thenReturn(Optional.empty());
        when(deviceRepository.save(any(Device.class))).thenAnswer(invocation -> {
            Device saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });
        when(bindingRepository.findByProviderAndExternalDeviceId("THINGSBOARD", "tb-1"))
                .thenReturn(Optional.empty());
        when(bindingRepository.save(any(TbDeviceBinding.class))).thenAnswer(invocation -> {
            TbDeviceBinding saved = invocation.getArgument(0);
            saved.setId(9L);
            return saved;
        });
    }

    /** Adds the livestock validation plus the existing-device lookups that
     * only the installation branch of provision() touches. */
    private void stubFreshProvisionForInstall(DeviceType mappedType) {
        stubFreshProvision(mappedType);
        when(ranchQueryPort.findAllByFarmId(1L)).thenReturn(List.of(
                new LivestockInfo(9L, 1L, "ST-9", "MALE", null, null)));
        when(bindingRepository.findByDeviceIdAndProvider(100L, "THINGSBOARD"))
                .thenReturn(Optional.empty());
        when(installationRepository.findActiveByDeviceId(100L)).thenReturn(Optional.empty());
    }

    @Test
    void provisionWithLivestockOnUncalibratedTrackerRejected409WithoutInstallOrTrustStart() {
        stubFreshProvisionForInstall(DeviceType.TRACKER);
        CalibrationProperties on = new CalibrationProperties();
        on.setEnforceBeforeInstall(true);
        when(calibrationQueryPort.hasValidCalibration(100L)).thenReturn(false);

        // The gate 409 fires INSIDE the provision transaction: with a real DB
        // the self-created device row rolls back with it (P1-2 rationale, the
        // DB-backed proof lives in the enforce-on integration test).
        assertThatThrownBy(() -> serviceWith(on).provision(
                new TbDeviceProvisioningService.ProvisionCommand(EUI, null, DeviceType.TRACKER, 9L),
                1L, 1L, 2L))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getCode())
                            .isEqualTo(ErrorCode.DEVICE_CALIBRATION_REQUIRED);
                    assertThat(apiEx.getMessage())
                            .isEqualTo("error.deviceCalibrationRequired");
                });

        verify(installationRepository, never()).save(any(Installation.class));
        verify(calibrationQueryPort, never()).markTrustStart(any(), any());
    }

    @Test
    void provisionWithLivestockOnCalibratedTrackerInstallsAndMarksTrustStart() {
        stubFreshProvisionForInstall(DeviceType.TRACKER);
        CalibrationProperties on = new CalibrationProperties();
        on.setEnforceBeforeInstall(true);
        when(calibrationQueryPort.hasValidCalibration(100L)).thenReturn(true);

        var result = serviceWith(on).provision(
                new TbDeviceProvisioningService.ProvisionCommand(EUI, null, DeviceType.TRACKER, 9L),
                1L, 1L, 2L);

        assertThat(result.installationCreated()).isTrue();
        assertThat(result.localDeviceId()).isEqualTo(100L);
        verify(calibrationQueryPort).markTrustStart(eq(100L), any(Instant.class));
    }

    @Test
    void provisionWithLivestockOnCapsuleOutsideWhitelistPassesWithoutCalibrationRead() {
        stubFreshProvisionForInstall(DeviceType.CAPSULE);
        CalibrationProperties on = new CalibrationProperties();
        on.setEnforceBeforeInstall(true);

        var result = serviceWith(on).provision(
                new TbDeviceProvisioningService.ProvisionCommand(EUI, null, DeviceType.CAPSULE, 9L),
                1L, 1L, 2L);

        assertThat(result.installationCreated()).isTrue();
        verify(calibrationQueryPort, never()).hasValidCalibration(any());
        // Writer 1 is bind-success semantics, not calibration semantics.
        verify(calibrationQueryPort).markTrustStart(eq(100L), any(Instant.class));
    }

    @Test
    void provisionWithoutLivestockNeverTouchesTheGateEvenWhenEnforced() {
        stubFreshProvision(DeviceType.TRACKER);
        CalibrationProperties on = new CalibrationProperties();
        on.setEnforceBeforeInstall(true);

        // P1-2 escape hatch: the no-livestock provision creates the device and
        // stays open under enforce=on, otherwise fresh devices could never be
        // imported for later calibration (enforce=on deadlock).
        var result = serviceWith(on).provision(
                new TbDeviceProvisioningService.ProvisionCommand(EUI, null, DeviceType.TRACKER, null),
                1L, 1L, 2L);

        assertThat(result.localDeviceId()).isEqualTo(100L);
        assertThat(result.installationCreated()).isFalse();
        verify(calibrationQueryPort, never()).hasValidCalibration(any());
        verify(calibrationQueryPort, never()).markTrustStart(any(), any());
    }

    @Test
    void provisionWithLivestockOffInstallsUncalibratedAndStillMarksTrustStart() {
        stubFreshProvisionForInstall(DeviceType.TRACKER);

        // Legacy default (enforce off): uncalibrated TRACKER installs exactly
        // as today; the trust-start write is bind semantics, switch-independent.
        var result = service.provision(
                new TbDeviceProvisioningService.ProvisionCommand(EUI, null, DeviceType.TRACKER, 9L),
                1L, 1L, 2L);

        assertThat(result.installationCreated()).isTrue();
        verify(calibrationQueryPort, never()).hasValidCalibration(any());
        verify(calibrationQueryPort).markTrustStart(eq(100L), any(Instant.class));
    }

    /** Shared stub: 3 same-prefix TRACKERs vs the rule-mapped CAPSULE. */
    private void stubFamilyPriorConflict() {
        when(familyPriorCheckService.check(EUI, DeviceType.CAPSULE))
                .thenReturn(Optional.of(new FamilyPriorCheckService.FamilyPrior(DeviceType.TRACKER, 3L)));
    }

    private void stubTbInventoryMappedTo(DeviceType mappedType) {
        String profileName = "瘤胃胶囊-OC-配置-v2";
        when(nsClient.findDeviceByEui(EUI)).thenReturn(Optional.of(
                new NsClient.NsDevice(EUI, 89, 18, "drifted-device")));
        when(tbClient.fetchDeviceProfiles()).thenReturn(Map.of("profile-1", profileName));
        when(profileRuleService.resolveActiveTypeMap()).thenReturn(Map.of(profileName, mappedType));
        when(tbClient.findDevices(EUI)).thenReturn(List.of(
                new TbClient.TbDeviceView("tb-1", EUI, "profile-1")));
    }

    private static Device device(Long id, DeviceStatus status) {
        Device device = new Device();
        device.setId(id);
        device.setTenantId(1L);
        device.setDeviceCode("TB-89-" + EUI);
        device.setSerialNo(EUI);
        device.setDevEui(EUI);
        device.setDeviceType(DeviceType.CAPSULE);
        device.setStatus(status);
        return device;
    }

    private static TbDeviceBinding binding(Long id, Long deviceId) {
        TbDeviceBinding binding = new TbDeviceBinding();
        binding.setId(id);
        binding.setTenantId(1L);
        binding.setDeviceId(deviceId);
        binding.setProvider(TbDeviceBinding.PROVIDER_THINGSBOARD);
        binding.setDeviceEui(EUI);
        binding.setExternalDeviceId("tb-1");
        binding.setExternalDeviceName(EUI);
        binding.setStatus(TbDeviceBinding.Status.RESOLVED);
        return binding;
    }
}
