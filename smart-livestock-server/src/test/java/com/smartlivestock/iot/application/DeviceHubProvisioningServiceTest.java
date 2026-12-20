package com.smartlivestock.iot.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.identity.domain.repository.AuditLogRepository;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.model.TbDeviceBinding;
import com.smartlivestock.iot.domain.port.CalibrationQueryPort;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.iot.domain.port.dto.LivestockInfo;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.iot.domain.repository.TbDeviceBindingRepository;
import com.smartlivestock.iot.infrastructure.client.devicehub.DeviceHubClient;
import com.smartlivestock.iot.infrastructure.client.devicehub.dto.RegisterDeviceResult;
import com.smartlivestock.ranch.application.quality.CalibrationProperties;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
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
class DeviceHubProvisioningServiceTest {

    private static final String EUI = "001a0103ff000262";
    private static final Long TENANT_ID = 1L;
    private static final Long FARM_ID = 1L;
    private static final Long OPERATOR_ID = 2L;

    @Mock private DeviceHubClient deviceHubClient;
    @Mock private DeviceRepository deviceRepository;
    @Mock private TbDeviceBindingRepository bindingRepository;
    @Mock private InstallationRepository installationRepository;
    @Mock private AuditLogRepository auditLogRepository;
    @Mock private RanchQueryPort ranchQueryPort;
    @Mock private FamilyPriorCheckService familyPriorCheckService;
    @Mock private CalibrationQueryPort calibrationQueryPort;

    private DeviceHubProvisioningService service;
    private TransactionTemplate noopTx;

    @BeforeEach
    void setUp() {
        // Issue #67 / H2: provision() runs hub I/O outside the transaction and
        // commits the local writes through a TransactionTemplate — use a no-op
        // transaction manager so the callback still executes in tests.
        PlatformTransactionManager txManager = org.mockito.Mockito.mock(PlatformTransactionManager.class);
        org.mockito.Mockito.lenient()
                .when(txManager.getTransaction(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new SimpleTransactionStatus());
        noopTx = new TransactionTemplate(txManager);
        service = serviceWith(new CalibrationProperties(), noopTx);
    }

    /**
     * Builds the service around a REAL gate so the tests pin the W3 mounting;
     * the gate matrix itself lives in CalibrationGateServiceTest.
     */
    private DeviceHubProvisioningService serviceWith(CalibrationProperties properties,
                                                     TransactionTemplate transactionTemplate) {
        CalibrationGateService gate = new CalibrationGateService(properties, calibrationQueryPort);
        return new DeviceHubProvisioningService(deviceHubClient, deviceRepository,
                bindingRepository, installationRepository, auditLogRepository,
                ranchQueryPort, new ObjectMapper(), transactionTemplate,
                familyPriorCheckService, gate, calibrationQueryPort);
    }

    @Test
    void provisionShouldReportAppFacingFieldsOnHubSuccess() {
        when(deviceHubClient.register(any())).thenReturn(new RegisterDeviceResult(
                7L, EUI, "LIVESTOCK", "tb-hub-1", "ACTIVE", "REGISTERED"));
        when(deviceRepository.findAllByDevEuiIncludeDeleted(EUI)).thenReturn(List.of());
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted(EUI, TENANT_ID))
                .thenReturn(List.of());
        when(deviceRepository.findByDeviceCode("TB-CAP-1")).thenReturn(Optional.empty());
        when(deviceRepository.save(any(Device.class))).thenAnswer(invocation -> {
            Device device = invocation.getArgument(0);
            device.setId(100L);
            return device;
        });
        when(bindingRepository.findByProviderAndExternalDeviceId("THINGSBOARD", "tb-hub-1"))
                .thenReturn(Optional.empty());
        when(bindingRepository.findByDeviceIdAndProvider(100L, "THINGSBOARD"))
                .thenReturn(Optional.empty());
        when(bindingRepository.save(any(TbDeviceBinding.class))).thenAnswer(invocation -> {
            TbDeviceBinding binding = invocation.getArgument(0);
            if (binding.getId() == null) binding.setId(9L);
            return binding;
        });
        when(installationRepository.findActiveByDeviceId(100L)).thenReturn(Optional.empty());
        when(ranchQueryPort.findAllByFarmId(FARM_ID)).thenReturn(List.of(
                new LivestockInfo(9L, 1L, "ST-99", "MALE", null, null)));

        var result = service.provision(
                new DeviceHubProvisioningService.ProvisionCommand(
                        EUI, "TB-CAP-1", DeviceType.CAPSULE, 9L),
                TENANT_ID, FARM_ID, OPERATOR_ID);

        // The app wizard renders the result page from these fields; they must
        // match the local rollout path's ProvisionResult shape.
        assertThat(result.localDeviceId()).isEqualTo(100L);
        assertThat(result.deviceCode()).isEqualTo("TB-CAP-1");
        assertThat(result.bindingId()).isEqualTo(9L);
        assertThat(result.bindingStatus()).isEqualTo("RESOLVED");
        assertThat(result.bindingWritten()).isTrue();
        assertThat(result.deviceStatus()).isEqualTo("ACTIVE");
        assertThat(result.livestockId()).isEqualTo(9L);
        assertThat(result.installationCreated()).isTrue();
        assertThat(result.deviceType()).isEqualTo("CAPSULE");
        verify(auditLogRepository).save(any());
    }

    // ── W3 binding gate mounting (lifecycle plan 2026-12-19 Task 5) ───────

    /** Stubs a clean fresh-device provision with livestock 9 in farm 1. */
    private void stubFreshProvision(DeviceType commandType) {
        when(deviceHubClient.register(any())).thenReturn(new RegisterDeviceResult(
                7L, EUI, "LIVESTOCK", "tb-hub-1", "ACTIVE", "REGISTERED"));
        when(ranchQueryPort.findAllByFarmId(FARM_ID)).thenReturn(List.of(
                new LivestockInfo(9L, 1L, "ST-99", "MALE", null, null)));
        when(familyPriorCheckService.check(eq(EUI), eq(commandType))).thenReturn(Optional.empty());
        when(deviceRepository.findAllByDevEuiIncludeDeleted(EUI)).thenReturn(List.of());
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted(EUI, TENANT_ID))
                .thenReturn(List.of());
        when(deviceRepository.findByDeviceCode(anyString())).thenReturn(Optional.empty());
        when(deviceRepository.save(any(Device.class))).thenAnswer(invocation -> {
            Device device = invocation.getArgument(0);
            device.setId(100L);
            return device;
        });
        when(bindingRepository.findByProviderAndExternalDeviceId("THINGSBOARD", "tb-hub-1"))
                .thenReturn(Optional.empty());
        when(bindingRepository.findByDeviceIdAndProvider(100L, "THINGSBOARD"))
                .thenReturn(Optional.empty());
        when(bindingRepository.save(any(TbDeviceBinding.class))).thenAnswer(invocation -> {
            TbDeviceBinding binding = invocation.getArgument(0);
            if (binding.getId() == null) binding.setId(9L);
            return binding;
        });
        when(installationRepository.findActiveByDeviceId(100L)).thenReturn(Optional.empty());
    }

    private CalibrationProperties enforceOn() {
        CalibrationProperties properties = new CalibrationProperties();
        properties.setEnforceBeforeInstall(true);
        return properties;
    }

    @Test
    void provisionWithLivestockOnUncalibratedTrackerRejected409WithoutInstallOrTrustStart() {
        stubFreshProvision(DeviceType.TRACKER);
        when(calibrationQueryPort.hasValidCalibration(100L)).thenReturn(false);

        // The gate fires inside the TransactionTemplate callback: with a real
        // DB the self-created device row rolls back with it (P1-2 rationale —
        // the DB-backed proof lives in the enforce-on integration test).
        assertThatThrownBy(() -> serviceWith(enforceOn(), noopTx).provision(
                new DeviceHubProvisioningService.ProvisionCommand(
                        EUI, null, DeviceType.TRACKER, 9L),
                TENANT_ID, FARM_ID, OPERATOR_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getCode())
                            .isEqualTo(ErrorCode.DEVICE_CALIBRATION_REQUIRED);
                    assertThat(apiEx.getMessage())
                            .isEqualTo("error.deviceCalibrationRequired");
                });

        verify(installationRepository, never()).save(any());
        verify(calibrationQueryPort, never()).markTrustStart(any(), any());
    }

    @Test
    void provisionWithLivestockOnCalibratedTrackerInstallsAndMarksTrustStart() {
        stubFreshProvision(DeviceType.TRACKER);
        when(calibrationQueryPort.hasValidCalibration(100L)).thenReturn(true);

        var result = serviceWith(enforceOn(), noopTx).provision(
                new DeviceHubProvisioningService.ProvisionCommand(
                        EUI, null, DeviceType.TRACKER, 9L),
                TENANT_ID, FARM_ID, OPERATOR_ID);

        assertThat(result.installationCreated()).isTrue();
        assertThat(result.localDeviceId()).isEqualTo(100L);
        verify(calibrationQueryPort).markTrustStart(eq(100L), any(Instant.class));
    }

    @Test
    void provisionWithLivestockOnCapsuleOutsideWhitelistPassesWithoutCalibrationRead() {
        stubFreshProvision(DeviceType.CAPSULE);

        var result = serviceWith(enforceOn(), noopTx).provision(
                new DeviceHubProvisioningService.ProvisionCommand(
                        EUI, null, DeviceType.CAPSULE, 9L),
                TENANT_ID, FARM_ID, OPERATOR_ID);

        assertThat(result.installationCreated()).isTrue();
        verify(calibrationQueryPort, never()).hasValidCalibration(any());
        verify(calibrationQueryPort).markTrustStart(eq(100L), any(Instant.class));
    }

    @Test
    void provisionWithoutLivestockNeverTouchesTheGateEvenWhenEnforced() {
        when(deviceHubClient.register(any())).thenReturn(new RegisterDeviceResult(
                7L, EUI, "LIVESTOCK", "tb-hub-1", "ACTIVE", "REGISTERED"));
        when(familyPriorCheckService.check(eq(EUI), eq(DeviceType.TRACKER)))
                .thenReturn(Optional.empty());
        when(deviceRepository.findAllByDevEuiIncludeDeleted(EUI)).thenReturn(List.of());
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted(EUI, TENANT_ID))
                .thenReturn(List.of());
        when(deviceRepository.findByDeviceCode(anyString())).thenReturn(Optional.empty());
        when(deviceRepository.save(any(Device.class))).thenAnswer(invocation -> {
            Device device = invocation.getArgument(0);
            device.setId(100L);
            return device;
        });
        when(bindingRepository.findByProviderAndExternalDeviceId("THINGSBOARD", "tb-hub-1"))
                .thenReturn(Optional.empty());
        when(bindingRepository.findByDeviceIdAndProvider(100L, "THINGSBOARD"))
                .thenReturn(Optional.empty());
        when(bindingRepository.save(any(TbDeviceBinding.class))).thenAnswer(invocation -> {
            TbDeviceBinding binding = invocation.getArgument(0);
            if (binding.getId() == null) binding.setId(9L);
            return binding;
        });

        // P1-2 escape hatch: no-livestockId provision stays open under
        // enforce=on — no gate read, no install, no trust start.
        var result = serviceWith(enforceOn(), noopTx).provision(
                new DeviceHubProvisioningService.ProvisionCommand(
                        EUI, null, DeviceType.TRACKER, null),
                TENANT_ID, FARM_ID, OPERATOR_ID);

        assertThat(result.localDeviceId()).isEqualTo(100L);
        assertThat(result.installationCreated()).isFalse();
        verify(calibrationQueryPort, never()).hasValidCalibration(any());
        verify(calibrationQueryPort, never()).markTrustStart(any(), any());
    }

    @Test
    void provisionWithLivestockOffInstallsUncalibratedAndStillMarksTrustStart() {
        stubFreshProvision(DeviceType.TRACKER);

        // Legacy default (enforce off): uncalibrated TRACKER installs exactly
        // as today; the trust-start write is bind semantics, switch-independent.
        var result = service.provision(
                new DeviceHubProvisioningService.ProvisionCommand(
                        EUI, null, DeviceType.TRACKER, 9L),
                TENANT_ID, FARM_ID, OPERATOR_ID);

        assertThat(result.installationCreated()).isTrue();
        verify(calibrationQueryPort, never()).hasValidCalibration(any());
        verify(calibrationQueryPort).markTrustStart(eq(100L), any(Instant.class));
    }

    @Test
    void provisionWithoutDeviceTypeShouldSkipLocalWriteBackAndLeaveAppFieldsEmpty() {
        when(deviceHubClient.register(any())).thenReturn(new RegisterDeviceResult(
                7L, EUI, "LIVESTOCK", "tb-hub-1", "ACTIVE", "REGISTERED"));
        when(deviceRepository.findAllByDevEuiIncludeDeleted(EUI)).thenReturn(List.of());
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted(EUI, TENANT_ID))
                .thenReturn(List.of());

        var result = service.provision(
                new DeviceHubProvisioningService.ProvisionCommand(EUI, null, null, null),
                TENANT_ID, FARM_ID, OPERATOR_ID);

        // Hub registration succeeded but nothing local happened: the app-facing
        // fields stay empty instead of implying an installation.
        assertThat(result.tbDeviceId()).isEqualTo("tb-hub-1");
        assertThat(result.localDeviceId()).isNull();
        assertThat(result.deviceStatus()).isNull();
        assertThat(result.livestockId()).isNull();
        assertThat(result.installationCreated()).isFalse();
        assertThat(result.deviceType()).isNull();
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    void provisionShouldRejectDuplicateDeviceCodeBeforeCallingHub() {
        // Issue #67 / H2: local business guards run BEFORE the hub registration —
        // a locally-failing request must not leave hub-side state behind.
        Device other = new Device();
        other.setId(77L);
        when(deviceRepository.findAllByDevEuiIncludeDeleted(EUI)).thenReturn(List.of());
        when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted(EUI, TENANT_ID))
                .thenReturn(List.of());
        when(deviceRepository.findByDeviceCode("TB-CAP-1")).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.provision(
                new DeviceHubProvisioningService.ProvisionCommand(
                        EUI, "TB-CAP-1", DeviceType.CAPSULE, null),
                TENANT_ID, FARM_ID, OPERATOR_ID))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.getMessage()).isEqualTo("error.deviceCodeDuplicate");
                    assertThat(exception.getCode()).isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
                });
        verify(deviceHubClient, never()).register(any());
        verify(deviceRepository, never()).save(any());
    }

    @Test
    void provisionShouldRejectCrossTenantClaimBeforeCallingHub() {
        Device foreign = new Device();
        foreign.setId(88L);
        foreign.setTenantId(999L);
        when(deviceRepository.findAllByDevEuiIncludeDeleted(EUI)).thenReturn(List.of(foreign));

        assertThatThrownBy(() -> service.provision(
                new DeviceHubProvisioningService.ProvisionCommand(
                        EUI, "TB-CAP-1", DeviceType.CAPSULE, null),
                TENANT_ID, FARM_ID, OPERATOR_ID))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.getMessage()).isEqualTo("error.deviceEuiOwnedByOtherTenant");
                    assertThat(exception.getCode()).isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
                });
        verify(deviceHubClient, never()).register(any());
    }

    @Test
    void provisionShouldMapHubDuplicateAnswerToAlreadyRegisteredMessage() {
        when(deviceHubClient.register(any())).thenThrow(hubUnprocessableEntity(
                "{\"id\":7,\"devEui\":\"" + EUI + "\",\"project\":\"LIVESTOCK\","
                        + "\"tbDeviceId\":null,\"status\":\"FAILED\","
                        + "\"result\":\"ALREADY_REGISTERED\"}"));

        // livestockId stays null: the livestock guard runs before the hub call,
        // and this test targets the hub failure mapping only.
        assertThatThrownBy(() -> service.provision(
                new DeviceHubProvisioningService.ProvisionCommand(
                        EUI, "TB-CAP-1", DeviceType.CAPSULE, null),
                TENANT_ID, FARM_ID, OPERATOR_ID))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.getMessage())
                            .isEqualTo("iot.devicehub.deviceAlreadyRegistered");
                    assertThat(exception.getCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                    assertThat(exception.getMessageArgs()).containsExactly(EUI);
                });
        verify(deviceRepository, never()).save(any());
    }

    @Test
    void provisionShouldKeepGenericFailureForNonDuplicateHubRejections() {
        when(deviceHubClient.register(any())).thenThrow(hubUnprocessableEntity(
                "{\"result\":\"FAILED: TB connection refused\"}"));

        assertThatThrownBy(() -> service.provision(
                new DeviceHubProvisioningService.ProvisionCommand(
                        EUI, "TB-CAP-1", DeviceType.CAPSULE, null),
                TENANT_ID, FARM_ID, OPERATOR_ID))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.getMessage())
                            .isEqualTo("iot.devicehub.registerFailed");
                    assertThat(exception.getMessageArgs())
                            .containsExactly(EUI, "FAILED: TB connection refused");
                });
    }

    @Test
    void provisionShouldRejectFamilyPriorConflictBeforeCallingHub() {
        // Issue #130: the hub path's type comes from command.deviceType() —
        // the same device_profile_rules-derived echo as the TB path — so the
        // family-prior cross-check must fire here too, ahead of the hub I/O
        // (issue #67 / H2: all local guards precede remote state changes).
        when(familyPriorCheckService.check(EUI, DeviceType.CAPSULE))
                .thenReturn(Optional.of(new FamilyPriorCheckService.FamilyPrior(DeviceType.TRACKER, 3L)));

        assertThatThrownBy(() -> service.provision(
                new DeviceHubProvisioningService.ProvisionCommand(
                        EUI, "TB-CAP-1", DeviceType.CAPSULE, null),
                TENANT_ID, FARM_ID, OPERATOR_ID))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.getMessage()).isEqualTo("iot.tb.typePriorMismatch");
                    assertThat(exception.getCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                    assertThat(exception.getMessageArgs())
                            .containsExactly(EUI, "CAPSULE", "TRACKER", 3L);
                });
        verify(deviceHubClient, never()).register(any());
        verify(deviceRepository, never()).save(any());
        verify(auditLogRepository, never()).save(any());
    }

    private static FeignException hubUnprocessableEntity(String body) {
        Request request = Request.create(
                Request.HttpMethod.POST,
                "http://devicehub.test/api/v1/devices/register",
                Map.of(), null, StandardCharsets.UTF_8);
        return FeignException.errorStatus("register", Response.builder()
                .status(422)
                .reason("Unprocessable Entity")
                .request(request)
                .headers(Map.of())
                .body(body, StandardCharsets.UTF_8)
                .build());
    }
}
