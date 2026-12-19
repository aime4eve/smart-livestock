package com.smartlivestock.iot.application;

import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.port.CalibrationQueryPort;
import com.smartlivestock.ranch.application.quality.CalibrationProperties;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Lifecycle plan 2026-12-19 Task 3: the single binding-gate component
 * (spec §1.3) — switch two states, whitelist in/out, whitelist config
 * change takes effect, error code and i18n key of the block path. The
 * three install paths mount this in Task 5.
 */
@ExtendWith(MockitoExtension.class)
class CalibrationGateServiceTest {

    private static final Long DEVICE_ID = 7L;

    @Mock
    private CalibrationQueryPort calibrationQueryPort;

    private CalibrationGateService gate(CalibrationProperties properties) {
        return new CalibrationGateService(properties, calibrationQueryPort);
    }

    // ── master switch (grey rollout carrier, default off) ────────────────

    @Test
    void switchOffPassesEverythingWithoutTouchingThePort() {
        CalibrationProperties properties = new CalibrationProperties();
        properties.setEnforceBeforeInstall(false);

        assertThatCode(() -> gate(properties)
                .ensureInstallAllowed(DEVICE_ID, DeviceType.TRACKER))
                .doesNotThrowAnyException();

        verifyNoInteractions(calibrationQueryPort);
    }

    // ── whitelist dimension (spec §1.3 rule 1, review ISS-08) ────────────

    @Test
    void nonLocatingTypeCapsulePassesEvenWhenEnforced() {
        CalibrationProperties properties = new CalibrationProperties();
        properties.setEnforceBeforeInstall(true);

        assertThatCode(() -> gate(properties)
                .ensureInstallAllowed(DEVICE_ID, DeviceType.CAPSULE))
                .doesNotThrowAnyException();

        verifyNoInteractions(calibrationQueryPort);
    }

    @Test
    void earTagOutsideDefaultWhitelistPassesWhenEnforced() {
        CalibrationProperties properties = new CalibrationProperties();
        properties.setEnforceBeforeInstall(true);

        assertThatCode(() -> gate(properties)
                .ensureInstallAllowed(DEVICE_ID, DeviceType.EAR_TAG))
                .doesNotThrowAnyException();

        verifyNoInteractions(calibrationQueryPort);
    }

    /** Config-only change takes effect without code changes (OQ10 carrier). */
    @Test
    void whitelistConfigChangeGatesTheAddedType() {
        CalibrationProperties properties = new CalibrationProperties();
        properties.setEnforceBeforeInstall(true);
        properties.getLocatingDeviceTypes().add(DeviceType.CAPSULE);
        when(calibrationQueryPort.hasValidCalibration(DEVICE_ID)).thenReturn(false);

        assertThatThrownBy(() -> gate(properties)
                .ensureInstallAllowed(DEVICE_ID, DeviceType.CAPSULE))
                .isInstanceOf(ApiException.class);
    }

    // ── block path: code + i18n key (spec §1.3 rule 3) ───────────────────

    @Test
    void gatedDeviceWithoutValidCalibrationThrows409FamilyError() {
        CalibrationProperties properties = new CalibrationProperties();
        properties.setEnforceBeforeInstall(true);
        when(calibrationQueryPort.hasValidCalibration(DEVICE_ID)).thenReturn(false);

        assertThatThrownBy(() -> gate(properties)
                .ensureInstallAllowed(DEVICE_ID, DeviceType.TRACKER))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getCode())
                            .isEqualTo(ErrorCode.DEVICE_CALIBRATION_REQUIRED);
                    assertThat(apiEx.getMessage()).isEqualTo("error.deviceCalibrationRequired");
                    assertThat(apiEx.getMessageArgs()).containsExactly(DEVICE_ID);
                });
    }

    @Test
    void gatedDeviceWithValidCalibrationPasses() {
        CalibrationProperties properties = new CalibrationProperties();
        properties.setEnforceBeforeInstall(true);
        when(calibrationQueryPort.hasValidCalibration(DEVICE_ID)).thenReturn(true);

        assertThatCode(() -> gate(properties)
                .ensureInstallAllowed(DEVICE_ID, DeviceType.TRACKER))
                .doesNotThrowAnyException();
    }
}
