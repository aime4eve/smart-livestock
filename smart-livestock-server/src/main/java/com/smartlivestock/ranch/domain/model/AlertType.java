package com.smartlivestock.ranch.domain.model;

public enum AlertType {
    FENCE_BREACH,
    FENCE_APPROACH,
    ZONE_APPROACH,
    TEMPERATURE_ABNORMAL,
    DIGESTIVE_ABNORMAL,
    ESTRUS,
    EPIDEMIC,
    AI_ANOMALY,
    DEVICE_TAMPER,
    DEVICE_LOW_BATTERY,
    DEVICE_OFFLINE,
    LINK_QUALITY,
    OUTLIER,
    RETURN_HOME,
    // Issue #121: device clock running ahead — future-stamped frames rejected
    // at the ingestion layer (>= 3 in a 5-minute window).
    DEVICE_CLOCK_ABNORMAL,
    // NIX-381: calving risk alert (chk_alerts_type rebuilt in V20261106130000)
    CALVING_WARNING
}
