package com.smartlivestock.iot.interfaces.open;

import com.smartlivestock.iot.application.DeviceApplicationService;
import com.smartlivestock.iot.application.command.RegisterDeviceCommand;
import com.smartlivestock.iot.application.dto.DeviceDto;
import com.smartlivestock.identity.domain.model.ApiKey;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.security.ApiKeyAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Issue #67 / M5: device self-registration must be idempotent — a device
 * power-cycling and re-registering with the same EUI/serial replays the
 * existing result (HTTP 200, X-Idempotency-Status: HIT) instead of 409.
 */
@ExtendWith(MockitoExtension.class)
class OpenDeviceRegisterControllerTest {

    @Mock
    private DeviceApplicationService deviceApplicationService;
    @Mock
    private ApiKeyAuthService apiKeyAuthService;

    private OpenDeviceRegisterController controller;
    private final HttpServletRequest request = new MockHttpServletRequest();

    @BeforeEach
    void setUp() {
        controller = new OpenDeviceRegisterController(deviceApplicationService, apiKeyAuthService);
        org.mockito.Mockito.lenient().when(apiKeyAuthService.requireApiKey(any())).thenReturn("raw-key");
        org.mockito.Mockito.lenient()
                .doNothing().when(apiKeyAuthService).requireDeviceRegisterScope("raw-key");
        ApiKey key = new ApiKey();
        key.setTenantId(1L);
        org.mockito.Mockito.lenient()
                .when(apiKeyAuthService.validateRawKey("raw-key")).thenReturn(key);
    }

    private DeviceDto dto(long id) {
        return new DeviceDto(id, 1L, "SN-1", "SN-1", "CAPSULE", "INVENTORY",
                null, null, null, null, null, null, false,
                null, null, null, null, null, null, null, null,
                null, null, null, false);
    }

    @Test
    void firstRegistrationReturnsCreatedWithMissStatus() {
        when(deviceApplicationService.registerDevice(any(RegisterDeviceCommand.class)))
                .thenReturn(dto(10L));

        ResponseEntity<?> response = controller.registerDevice(
                Map.of("serialNo", "SN-1", "deviceType", "capsule", "devEui", "AABB"),
                "idem-1", request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getFirst("X-Idempotency-Status")).isEqualTo("MISS");
    }

    @Test
    void duplicateRegistrationReplaysExistingDeviceAsHit() {
        when(deviceApplicationService.registerDevice(any(RegisterDeviceCommand.class)))
                .thenThrow(new ApiException(ErrorCode.DUPLICATE_RESOURCE,
                        "error.deviceCodeDuplicate"));
        when(deviceApplicationService.findExistingForSelfRegistration("SN-1", "AABB", 1L))
                .thenReturn(Optional.of(dto(10L)));

        ResponseEntity<?> response = controller.registerDevice(
                Map.of("serialNo", "SN-1", "deviceType", "capsule", "devEui", "AABB"),
                "idem-2", request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getFirst("X-Idempotency-Status")).isEqualTo("HIT");
    }

    @Test
    void duplicateWithoutExistingDeviceStillFails() {
        when(deviceApplicationService.registerDevice(any(RegisterDeviceCommand.class)))
                .thenThrow(new ApiException(ErrorCode.DUPLICATE_RESOURCE,
                        "error.deviceCodeDuplicate"));
        when(deviceApplicationService.findExistingForSelfRegistration("SN-1", null, 1L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.registerDevice(
                Map.of("serialNo", "SN-1"), null, request))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.DUPLICATE_RESOURCE));
    }

    @Test
    void nonDuplicateErrorsAreNotSwallowed() {
        // deviceType is resolved before the service call — controller throws
        // 400 before ever reaching deviceApplicationService.registerDevice.

        assertThatThrownBy(() -> controller.registerDevice(
                Map.of("serialNo", "SN-1", "deviceType", "bogus"), null, request))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
        verify(deviceApplicationService, never())
                .findExistingForSelfRegistration(any(), any(), eq(1L));
    }
}
