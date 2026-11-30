package com.smartlivestock.shared.domain;

/**
 * Animal species of a livestock record and the speed ceiling its fence
 * evaluation uses (issue #23, movement rules confirmed 2026-11-30).
 *
 * <p>{@code normalMaxSpeedMps} is the highest speed the animal can sustain
 * on its own. A fix whose implied speed from the previous credible fix
 * exceeds it is "untrusted": it neither moves the credible position nor
 * raises or resolves fence alerts (a GPS/LBS jump or a vehicle transport).
 * It is a physiological ceiling, not a preference, so it is never a
 * per-farm setting.
 *
 * <p>Only CATTLE is calibrated (standing-animal jump evidence, test device
 * 359: 10.4 m/s; walk ~1.4 m/s, sprint ~8-9 m/s). The other GAT-100 target
 * species keep the legacy global ceiling until measured on real animals —
 * a horse sustains 5-7 m/s in a gallop, so reusing the cattle value would
 * suppress real movement. TODO: calibrate SHEEP / HORSE / CAMEL before the
 * platform onboards them.
 */
public enum LivestockSpecies {

    CATTLE(5.0),
    SHEEP(15.0),
    HORSE(15.0),
    CAMEL(15.0);

    private final double normalMaxSpeedMps;

    LivestockSpecies(double normalMaxSpeedMps) {
        this.normalMaxSpeedMps = normalMaxSpeedMps;
    }

    public double normalMaxSpeedMps() {
        return normalMaxSpeedMps;
    }

    /** Resolves a persisted code, falling back to CATTLE for null/unknown values. */
    public static LivestockSpecies fromCode(String code) {
        if (code == null || code.isBlank()) {
            return CATTLE;
        }
        for (LivestockSpecies species : values()) {
            if (species.name().equalsIgnoreCase(code.trim())) {
                return species;
            }
        }
        return CATTLE;
    }
}
