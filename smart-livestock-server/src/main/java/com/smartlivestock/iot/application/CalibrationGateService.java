package com.smartlivestock.iot.application;

import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.port.CalibrationQueryPort;
import com.smartlivestock.ranch.application.quality.CalibrationProperties;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Single binding-gate component shared by all three install write paths
 * (lifecycle plan 2026-12-19 Task 3, spec §1.3 "单一组件，三路复用"; W1
 * install / W2 TB provision / W3 DeviceHub provision mount it in Task 5).
 *
 * <p>Check order (spec §1.3 rules 1-2): the master switch first —
 * {@code enforce-before-install=off} passes everything so the three paths
 * behave exactly as today (grey rollout carrier); then the locating-type
 * whitelist — non-locating types (e.g. CAPSULE) must never be blocked;
 * finally the existence-only valid-calibration check via the
 * {@link CalibrationQueryPort} (never recomputes E).</p>
 *
 * <p>Dependency note: calibration DATA reaches iot exclusively through the
 * port (spec §3.4 "W1/W2/W3 只依赖 Port，不反向 import ranch"); the
 * {@link CalibrationProperties} bean is the config carrier the plan
 * explicitly assigns to this component (Task 3: "读
 * CalibrationProperties.enforceBeforeInstall / locatingDeviceTypes").</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CalibrationGateService {

    private final CalibrationProperties properties;
    private final CalibrationQueryPort calibrationQueryPort;

    /**
     * Throws {@code DEVICE_CALIBRATION_REQUIRED} (409, STATE_CONFLICT family)
     * when the device is calibration-gated without a valid calibration;
     * returns silently in every pass case. Callers invoke this AFTER their
     * ACTIVE check and BEFORE writing the installation row (spec §1.3 W1-W3
     * mount points).
     *
     * @param deviceId   device being installed (error message argument)
     * @param deviceType the loaded device's type (whitelist dimension)
     */
    public void ensureInstallAllowed(Long deviceId, DeviceType deviceType) {
        if (!properties.isEnforceBeforeInstall()) {
            return;
        }
        if (!properties.getLocatingDeviceTypes().contains(deviceType)) {
            log.debug("Calibration gate pass: device [{}] type {} is outside the "
                    + "locating whitelist", deviceId, deviceType);
            return;
        }
        if (calibrationQueryPort.hasValidCalibration(deviceId)) {
            return;
        }
        log.info("Calibration gate block: device [{}] (type {}) has no valid "
                + "calibration and enforce-before-install is on",
                deviceId, deviceType);
        throw new ApiException(ErrorCode.DEVICE_CALIBRATION_REQUIRED,
                "error.deviceCalibrationRequired", new Object[]{deviceId});
    }
}
