package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.iot.domain.model.DeviceType;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Device calibration lifecycle switches (calibration-lifecycle plan
 * 2026-12-19 Task 1, spec §3.3 — prefix {@code smartlivestock.calibration}
 * verified free before introduction).
 *
 * <p>A dedicated bean rather than merging into {@link GpsQualityProperties}:
 * spec §3.3 defines {@code smartlivestock.calibration.*} as its own shipped
 * yml namespace, and mis-levelled keys would silently disable the gate
 * switch (spec §3.3 prefix warning). Defaults keep current behaviour — this
 * task ships keys only; consumers wire up in plan T3+ (gate service,
 * resolver freshness, whitelist check).</p>
 */
@Component
@ConfigurationProperties(prefix = "smartlivestock.calibration")
@Getter
@Setter
public class CalibrationProperties {

    /**
     * Binding gate master switch (spec §1.3). Default off: all three install
     * write paths (W1 install / W2 TB provision / W3 DeviceHub provision)
     * behave exactly as today — grey rollout carrier (plan T5). Turning it
     * on blocks installing devices without a valid calibration, except via
     * the OQ8 admin force channel.
     */
    private boolean enforceBeforeInstall = false;

    /**
     * Valid-calibration freshness in days (OQ7 carrier): a COMPLETED
     * calibration session counts as valid while it ended within this window.
     * Consumers (binding validity check and the StaticErrorResolver session
     * freshness — single authority per review ISS-05) switch from the
     * hardcoded 30-day lookback to this field in plan T3; the default 30
     * keeps the current behaviour unchanged.
     */
    private int sessionValidityDays = 30;

    /**
     * Locating-type whitelist for the binding gate (spec §1.3 rule 1, review
     * ISS-08; consumed by the gate service in plan T3). Only device types in
     * this list are calibration-gated at install time; others (e.g. CAPSULE)
     * pass without a calibration. Unknown config values fail startup binding
     * on purpose: a silently-dropped typo would empty the whitelist and
     * deadlock installs once {@link #enforceBeforeInstall} is on.
     */
    private List<DeviceType> locatingDeviceTypes =
            new ArrayList<>(List.of(DeviceType.TRACKER));
}
