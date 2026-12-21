package com.smartlivestock.iot.application;

import com.smartlivestock.iot.application.command.RegisterDeviceCommand;
import com.smartlivestock.iot.application.command.UpdateDeviceCommand;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceStatus;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.TbDeviceBindingRepository;
import com.smartlivestock.iot.infrastructure.client.agenticplatform.client.AgenticPlatformDeviceClient;
import com.smartlivestock.iot.infrastructure.client.agenticplatform.client.AgenticPlatformLicenseClient;
import com.smartlivestock.iot.infrastructure.client.agenticplatform.dto.DeviceRegistrationReq;
import com.smartlivestock.iot.infrastructure.client.agenticplatform.dto.DeviceRegistrationResp;
import com.smartlivestock.iot.infrastructure.client.agenticplatform.dto.InternalResponse;
import com.smartlivestock.iot.infrastructure.client.agenticplatform.dto.LicenseStatusResp;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeviceApplicationServiceTest {

    @Mock
    private DeviceRepository deviceRepository;

    @Mock
    private AgenticPlatformDeviceClient platformDeviceClient;

    @Mock
    private AgenticPlatformLicenseClient platformLicenseClient;

    @Mock
    private TbDeviceBindingRepository tbDeviceBindingRepository;

    @Mock
    private com.smartlivestock.identity.application.TenantZoneResolver tenantZoneResolver;

    @Mock
    private com.smartlivestock.iot.domain.port.CalibrationQueryPort calibrationQueryPort;

    @InjectMocks
    private DeviceApplicationService service;

    @Test
    void shouldRegisterDeviceWithDevEui() {
        when(deviceRepository.findByDeviceCode("DEV-001")).thenReturn(Optional.empty());
        when(deviceRepository.save(any(Device.class))).thenAnswer(inv -> {
            Device d = inv.getArgument(0);
            d.setId(1L);
            return d;
        });

        var cmd = new RegisterDeviceCommand("DEV-001", DeviceType.TRACKER, 1L, "AABBCCDDEEFF0011", null);
        var result = service.registerDevice(cmd);

        assertThat(result.deviceCode()).isEqualTo("DEV-001");
        assertThat(result.devEui()).isEqualTo("aabbccddeeff0011");
        verify(deviceRepository).findAllByDevEuiAndTenantIdIncludeDeleted("aabbccddeeff0011", 1L);
    }

    @Test
    void shouldTrimAndLowercaseEuiBeforeAllLookupsAndStorage() {
        // Issue #67 / M1: untrimmed EUI input must not bypass the global
        // unique index — normalization now trims + lowercases in one shared
        // entry point shared with TbDeviceProvisioningService.
        stubPlatformTimeZone();
        when(deviceRepository.findByDeviceCode("DEV-EUI")).thenReturn(Optional.empty());
        when(deviceRepository.findAllByDevEuiIncludeDeleted("aabbccddeeff0011"))
                .thenReturn(java.util.List.of());
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted("aabbccddeeff0011", 1L))
                .thenReturn(java.util.List.of());
        when(deviceRepository.save(any(Device.class))).thenAnswer(inv -> {
            Device d = inv.getArgument(0);
            d.setId(2L);
            return d;
        });
        InternalResponse<DeviceRegistrationResp> resp = new InternalResponse<>();
        resp.setSuccess(true);
        resp.setCode(200);
        DeviceRegistrationResp data = new DeviceRegistrationResp();
        data.setDeviceId("456");
        resp.setData(data);
        when(platformDeviceClient.registerDevice(any(DeviceRegistrationReq.class))).thenReturn(resp);

        var cmd = new RegisterDeviceCommand(
                "DEV-EUI", DeviceType.TRACKER, 1L, "  AABBccDDEEFF0011  ", null);
        var result = service.registerDevice(cmd);

        assertThat(result.devEui()).isEqualTo("aabbccddeeff0011");
        verify(deviceRepository).findAllByDevEuiIncludeDeleted("aabbccddeeff0011");
        verify(deviceRepository).findAllByDevEuiAndTenantIdIncludeDeleted("aabbccddeeff0011", 1L);
        verify(deviceRepository, org.mockito.Mockito.atLeastOnce())
                .save(org.mockito.ArgumentMatchers.argThat(
                        device -> "aabbccddeeff0011".equals(device.getDevEui())));
    }

    // ── Issue #67 / H1: business vs transient platform failures ─────────────

    private void stubPlatformTimeZone() {
        when(tenantZoneResolver.zoneForTenantStrict(1L))
                .thenReturn(java.time.ZoneId.of("Asia/Shanghai"));
    }

    @Test
    void shouldKeepDeviceInInventoryAndReportPlatformRegisteredFalseOnTransientFailure() {
        stubPlatformTimeZone();
        when(deviceRepository.findByDeviceCode("DEV-001")).thenReturn(Optional.empty());
        when(deviceRepository.findAllByDevEuiIncludeDeleted("aabbccddeeff0011")).thenReturn(java.util.List.of());
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted("aabbccddeeff0011", 1L))
                .thenReturn(java.util.List.of());
        when(deviceRepository.save(any(Device.class))).thenAnswer(inv -> {
            Device d = inv.getArgument(0);
            d.setId(1L);
            return d;
        });
        when(platformDeviceClient.registerDevice(any(DeviceRegistrationReq.class)))
                .thenThrow(new RuntimeException("connection refused"));

        var cmd = new RegisterDeviceCommand("DEV-001", DeviceType.TRACKER, 1L, "AABBCCDDEEFF0011", null);
        var result = service.registerDevice(cmd);

        // Transient platform outage: registration flow must not fail the request,
        // the device stays INVENTORY and the response admits it is not registered.
        assertThat(result.status()).isEqualTo(DeviceStatus.INVENTORY.name());
        assertThat(result.platformRegistered()).isFalse();
    }

    @Test
    void shouldReportPlatformRegisteredTrueOnSuccess() {
        stubPlatformTimeZone();
        when(deviceRepository.findByDeviceCode("DEV-001")).thenReturn(Optional.empty());
        when(deviceRepository.findAllByDevEuiIncludeDeleted("aabbccddeeff0011")).thenReturn(java.util.List.of());
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted("aabbccddeeff0011", 1L))
                .thenReturn(java.util.List.of());
        when(deviceRepository.save(any(Device.class))).thenAnswer(inv -> {
            Device d = inv.getArgument(0);
            d.setId(1L);
            return d;
        });
        InternalResponse<DeviceRegistrationResp> resp = new InternalResponse<>();
        resp.setSuccess(true);
        resp.setCode(200);
        DeviceRegistrationResp data = new DeviceRegistrationResp();
        data.setDeviceId("123");
        resp.setData(data);
        when(platformDeviceClient.registerDevice(any(DeviceRegistrationReq.class))).thenReturn(resp);

        var cmd = new RegisterDeviceCommand("DEV-001", DeviceType.TRACKER, 1L, "AABBCCDDEEFF0011", null);
        var result = service.registerDevice(cmd);

        assertThat(result.status()).isEqualTo(DeviceStatus.ACTIVE.name());
        assertThat(result.platformRegistered()).isTrue();
    }

    @Test
    void shouldPropagateBusinessPlatformFailureInsteadOfSwallowing() {
        when(deviceRepository.findByDeviceCode("DEV-001")).thenReturn(Optional.empty());
        when(deviceRepository.findAllByDevEuiIncludeDeleted("aabbccddeeff0011")).thenReturn(java.util.List.of());
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted("aabbccddeeff0011", 1L))
                .thenReturn(java.util.List.of());
        when(deviceRepository.save(any(Device.class))).thenAnswer(inv -> {
            Device d = inv.getArgument(0);
            d.setId(1L);
            return d;
        });
        InternalResponse<LicenseStatusResp> resp = new InternalResponse<>();
        resp.setSuccess(true);
        resp.setCode(200);
        LicenseStatusResp license = new LicenseStatusResp();
        license.setIsValid(Boolean.FALSE);
        license.setDeviceSn("SN-9");
        resp.setData(license);
        when(platformLicenseClient.getLicenseStatusBySn("SN-9")).thenReturn(resp);
        stubPlatformTimeZone();
        var cmd = new RegisterDeviceCommand("DEV-001", DeviceType.TRACKER, 1L, "AABBCCDDEEFF0011", "SN-9");

        // Business failure (invalid license): must reach the caller, not be
        // swallowed while the device row keeps a half-registered state.
        assertThatThrownBy(() -> service.registerDevice(cmd))
                .isInstanceOfSatisfying(ApiException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo(ErrorCode.AGENTIC_PLATFORM_LICENSE_INVALID));
    }

    @Test
    void shouldRejectDuplicateDeviceCode() {
        Device existing = new Device();
        existing.setId(99L);
        when(deviceRepository.findByDeviceCode("DEV-001")).thenReturn(Optional.of(existing));

        var cmd = new RegisterDeviceCommand("DEV-001", DeviceType.TRACKER, 1L, null, null);
        assertThatThrownBy(() -> service.registerDevice(cmd))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
                });
    }

    @Test
    void shouldUpdateDeviceCodeAndDevEui() {
        Device existing = new Device(1L, "DEV-001", DeviceType.TRACKER, null);
        existing.setStatus(DeviceStatus.ACTIVE);
        existing.setId(10L);
        when(deviceRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(deviceRepository.findByDeviceCode("DEV-002")).thenReturn(Optional.empty());
        when(deviceRepository.save(any(Device.class))).thenAnswer(inv -> inv.getArgument(0));

        var cmd = new UpdateDeviceCommand("DEV-002", "AABBCCDDEEFF0022");
        var result = service.updateDevice(10L, cmd);

        assertThat(result.deviceCode()).isEqualTo("DEV-002");
        assertThat(result.devEui()).isEqualTo("aabbccddeeff0022");
    }

    @Test
    void shouldLowercaseEuiOnFindOrCreate() {
        when(deviceRepository.save(any(Device.class))).thenAnswer(inv -> {
            Device d = inv.getArgument(0);
            d.setId(1L);
            return d;
        });

        service.findOrCreateByEui("ABCD1234", null, 1L);

        verify(deviceRepository).findAllByDevEuiAndTenantIdIncludeDeleted("abcd1234", 1L);
    }

    @Test
    void shouldRejectUpdateWithDuplicateCode() {
        Device existing = new Device(1L, "DEV-001", DeviceType.TRACKER, null);
        existing.setId(10L);
        Device other = new Device(2L, "DEV-002", DeviceType.CAPSULE, null);
        other.setId(20L);

        when(deviceRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(deviceRepository.findByDeviceCode("DEV-002")).thenReturn(Optional.of(other));

        var cmd = new UpdateDeviceCommand("DEV-002", null);
        assertThatThrownBy(() -> service.updateDevice(10L, cmd))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
                });
    }

    // ── A3 list calibrationStatus (lifecycle plan 2026-12-19 Task 7) ──────

    @Test
    void listByTenantFillsTheCalibrationTripleOnEveryRow() {
        Device valid = new Device(1L, "DEV-001", DeviceType.TRACKER, null);
        valid.setId(101L);
        valid.setStatus(DeviceStatus.ACTIVE);
        Device missing = new Device(2L, "DEV-002", DeviceType.TRACKER, null);
        missing.setId(102L);
        missing.setStatus(DeviceStatus.ACTIVE);
        Device expired = new Device(3L, "DEV-003", DeviceType.TRACKER, null);
        expired.setId(103L);
        expired.setStatus(DeviceStatus.ACTIVE);
        Device invalidated = new Device(4L, "DEV-004", DeviceType.TRACKER, null);
        invalidated.setId(104L);
        invalidated.setStatus(DeviceStatus.ACTIVE);
        when(deviceRepository.findByTenantIdPaged(42L, 0, 20))
                .thenReturn(java.util.List.of(valid, missing, expired, invalidated));
        when(deviceRepository.countByTenantIdPaged(42L)).thenReturn(4L);
        java.time.Instant lastSession = java.time.Instant.now();
        when(calibrationQueryPort.calibrationStatus(101L))
                .thenReturn(new com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo(
                        101L,
                        com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo.Status.VALID,
                        lastSession, "CALIBRATION_SESSION", false));
        when(calibrationQueryPort.calibrationStatus(102L))
                .thenReturn(new com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo(
                        102L,
                        com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo.Status.MISSING,
                        null, "MODEL_DEFAULT", false));
        when(calibrationQueryPort.calibrationStatus(103L))
                .thenReturn(new com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo(
                        103L,
                        com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo.Status.EXPIRED,
                        lastSession, "CALIBRATION_POINT", false));
        when(calibrationQueryPort.calibrationStatus(104L))
                .thenReturn(new com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo(
                        104L,
                        com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo.Status.INVALIDATED,
                        lastSession, "MODEL_DEFAULT", false));

        var page = service.listByTenant(42L, null, false, 1, 20);

        assertThat(page.items()).hasSize(4);
        assertThat(page.items().get(0).calibrationStatus()).isEqualTo("VALID");
        assertThat(page.items().get(0).lastSessionAt()).isEqualTo(lastSession);
        assertThat(page.items().get(0).eStaticSource()).isEqualTo("CALIBRATION_SESSION");
        // Unbound device rows derive the same way — session-table based, no
        // installation requirement (spec §3.2 A3 coverage guarantee).
        assertThat(page.items().get(1).calibrationStatus()).isEqualTo("MISSING");
        assertThat(page.items().get(1).lastSessionAt()).isNull();
        assertThat(page.items().get(1).eStaticSource()).isEqualTo("MODEL_DEFAULT");
        assertThat(page.items().get(2).calibrationStatus()).isEqualTo("EXPIRED");
        assertThat(page.items().get(3).calibrationStatus()).isEqualTo("INVALIDATED");
    }

    // ── R1.5-D1 detail calibrationStatus (lifecycle walkthrough 2026-12-21) ──

    @Test
    void getDeviceFillsTheCalibrationTripleThroughTheSamePort() {
        Device device = new Device(1L, "DEV-001", DeviceType.TRACKER, null);
        device.setId(514L);
        device.setStatus(DeviceStatus.ACTIVE);
        when(deviceRepository.findById(514L)).thenReturn(Optional.of(device));
        java.time.Instant lastSession = java.time.Instant.now();
        // Same derivation source as the list endpoint: the ranch-side port
        // (session-table based), here answering the invalidated state the
        // walkthrough observed for device 514.
        when(calibrationQueryPort.calibrationStatus(514L))
                .thenReturn(new com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo(
                        514L,
                        com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo.Status.INVALIDATED,
                        lastSession, "MODEL_DEFAULT", false));

        var dto = service.getDevice(514L);

        assertThat(dto.calibrationStatus()).isEqualTo("INVALIDATED");
        assertThat(dto.lastSessionAt()).isEqualTo(lastSession);
        assertThat(dto.eStaticSource()).isEqualTo("MODEL_DEFAULT");
    }

    @Test
    void getDeviceCarriesAValidCalibrationTripleToo() {
        Device device = new Device(1L, "DEV-002", DeviceType.TRACKER, null);
        device.setId(7L);
        device.setStatus(DeviceStatus.ACTIVE);
        when(deviceRepository.findById(7L)).thenReturn(Optional.of(device));
        java.time.Instant lastSession = java.time.Instant.now();
        when(calibrationQueryPort.calibrationStatus(7L))
                .thenReturn(new com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo(
                        7L,
                        com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo.Status.VALID,
                        lastSession, "CALIBRATION_SESSION", false));

        var dto = service.getDevice(7L);

        assertThat(dto.calibrationStatus()).isEqualTo("VALID");
        assertThat(dto.lastSessionAt()).isEqualTo(lastSession);
        assertThat(dto.eStaticSource()).isEqualTo("CALIBRATION_SESSION");
    }
}
