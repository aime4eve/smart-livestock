package com.smartlivestock.iot.application;

import com.smartlivestock.identity.domain.repository.AuditLogRepository;
import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceStatus;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.port.dto.LivestockInfo;
import com.smartlivestock.iot.domain.model.TbDeviceBinding;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.iot.domain.repository.TbDeviceBindingRepository;
import com.smartlivestock.iot.infrastructure.client.ns.NsClient;
import com.smartlivestock.iot.infrastructure.client.thingsboard.TbClient;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TbDeviceProvisioningServiceTest {

    private static final String EUI = "001a0103ff000262";
    private static final Instant LATEST = Instant.ofEpochMilli(1787938283391L);
    // EUI family prefix (first 10 chars) shared by all family devices below.
    private static final String FAMILY_PREFIX = EUI.substring(0, 10);
    private static final String FAMILY_EUI_1 = "001a0103ff000263";
    private static final String FAMILY_EUI_2 = "001a0103ff000264";
    private static final String FAMILY_EUI_3 = "001a0103ff000265";

    @Mock private NsClient nsClient;
    @Mock private TbClient tbClient;
    @Mock private DeviceProfileRuleService profileRuleService;
    @Mock private DeviceRepository deviceRepository;
    @Mock private TbDeviceBindingRepository bindingRepository;
    @Mock private InstallationRepository installationRepository;
    @Mock private AuditLogRepository auditLogRepository;
    @Mock private RanchQueryPort ranchQueryPort;

    private TbDeviceProvisioningService service;

    @BeforeEach
    void setUp() {
        service = new TbDeviceProvisioningService(nsClient, tbClient, profileRuleService,
                deviceRepository, bindingRepository, installationRepository, auditLogRepository,
                ranchQueryPort);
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
        when(deviceRepository.findAllByDevEuiStartingWithAndDeletedAtIsNull(FAMILY_PREFIX))
                .thenReturn(List.of(
                        familyDevice(201L, FAMILY_EUI_1, DeviceType.TRACKER),
                        familyDevice(202L, FAMILY_EUI_2, DeviceType.TRACKER),
                        familyDevice(203L, FAMILY_EUI_3, DeviceType.TRACKER)));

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
        when(deviceRepository.findAllByDevEuiStartingWithAndDeletedAtIsNull(FAMILY_PREFIX))
                .thenReturn(List.of(
                        familyDevice(201L, FAMILY_EUI_1, DeviceType.TRACKER),
                        familyDevice(202L, FAMILY_EUI_2, DeviceType.TRACKER),
                        familyDevice(203L, FAMILY_EUI_3, DeviceType.TRACKER)));

        var result = service.preflight(EUI, 1L);

        assertThat(result.typePriorWarning()).isEqualTo("family-prior:TRACKER");
        // Advisory only: the PENDING_* status machine must be untouched.
        assertThat(result.status()).isEqualTo("PENDING_TELEMETRY");
    }

    @Test
    void familyBelowThresholdShouldNotBlockProvisionNorWarn() {
        stubTbInventoryMappedTo(DeviceType.CAPSULE);
        // Only 2 family devices (< 3): the prior vote is not trusted.
        when(deviceRepository.findAllByDevEuiStartingWithAndDeletedAtIsNull(FAMILY_PREFIX))
                .thenReturn(List.of(
                        familyDevice(201L, FAMILY_EUI_1, DeviceType.TRACKER),
                        familyDevice(202L, FAMILY_EUI_2, DeviceType.TRACKER)));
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

        var preflightResult = service.preflight(EUI, 1L);
        var provisionResult = service.provision(
                new TbDeviceProvisioningService.ProvisionCommand(EUI, null, DeviceType.CAPSULE, null),
                1L, 1L, 2L);

        assertThat(preflightResult.typePriorWarning()).isNull();
        assertThat(provisionResult.localDeviceId()).isEqualTo(100L);
        assertThat(provisionResult.deviceType()).isEqualTo("CAPSULE");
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

    /** A family member: same EUI prefix as EUI but a different device row. */
    private static Device familyDevice(long id, String devEui, DeviceType type) {
        Device device = new Device();
        device.setId(id);
        device.setTenantId(1L);
        device.setDeviceCode("FAM-" + id);
        device.setSerialNo(devEui);
        device.setDevEui(devEui);
        device.setDeviceType(type);
        device.setStatus(DeviceStatus.ACTIVE);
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
