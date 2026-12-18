package com.smartlivestock.ranch.application.dto;

import java.math.BigDecimal;

/**
 * Request body for PUT /farms/{farmId}/devices/{deviceId}/threshold-override
 * (issue #141, spec §4 B4, Task 8). {@code meters} is validated server-side
 * against the guardrail [0.5 × E_static, 2 × E_static] — the client never
 * gets to set an arbitrary threshold.
 */
public record SaveThresholdOverrideRequest(BigDecimal meters) {
}
