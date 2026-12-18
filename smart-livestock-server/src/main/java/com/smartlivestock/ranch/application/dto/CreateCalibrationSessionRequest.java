package com.smartlivestock.ranch.application.dto;

import java.math.BigDecimal;

/**
 * Request body for creating a self-service static calibration session
 * (issue #141, spec §5: POST /farms/{farmId}/calibration/sessions).
 * The anchor is the rancher's phone GPS fix taken next to the device.
 */
public record CreateCalibrationSessionRequest(
        Long deviceId,
        BigDecimal anchorLat,
        BigDecimal anchorLng
) {
}
