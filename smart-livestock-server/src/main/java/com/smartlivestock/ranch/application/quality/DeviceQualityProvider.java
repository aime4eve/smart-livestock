package com.smartlivestock.ranch.application.quality;

/**
 * Source of the per-device positioning error E (issue #78). Implementations
 * are composable: {@link AutoDeviceQualityProvider} prefers reported accuracy,
 * then historical rest-window scatter, then the default. P6 not being
 * delivered simply means there is no REPORTED_ACCURACY implementation.
 */
public interface DeviceQualityProvider {

    /** One of REPORTED_ACCURACY / HISTORICAL_REST / DEFAULT. */
    String source();

    /** Null when this provider has no estimate for the device. */
    QualityEstimate estimate(Long deviceId);
}
