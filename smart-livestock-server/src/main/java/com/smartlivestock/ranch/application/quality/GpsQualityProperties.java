package com.smartlivestock.ranch.application.quality;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Provider selection for the per-device GPS quality estimate (issue #78).
 *
 * <p>AUTO (default) tries REPORTED_ACCURACY, then HISTORICAL_REST, then
 * DEFAULT. REPORTED/HISTORICAL force one source and fall back to DEFAULT when
 * that source has no estimate. P6 not being delivered is normal: AUTO simply
 * stays on HISTORICAL/DEFAULT.</p>
 *
 * <p>Issue #141 (2026-12-18): the engine-side E defaults to the device's
 * STATIC positioning error (user ruling) — a per-device calibration-point
 * measurement when available, else the model-level constant measured via RTK
 * sampling. {@code engineUses} selects which persisted layer the alert engine
 * consumes: static (default) / p95 / p50.</p>
 */
@Component
@ConfigurationProperties(prefix = "smartlivestock.gps-quality")
@Getter
@Setter
public class GpsQualityProperties {

    private String source = "AUTO";

    /**
     * Which estimate layer the alert engine consumes (#141): "static"
     * (default, user ruling 2026-12-18), "p95" (pre-#141 behaviour) or
     * "p50". Applied by {@link AutoDeviceQualityProvider}; persistence keeps
     * every layer regardless.
     */
    private String engineUses = "static";

    /**
     * Normalized {@link #engineUses} for callers that must match the exact
     * layer switch in {@link AutoDeviceQualityProvider} (#141 B4, Task 8 —
     * e.g. the threshold override only ever applies in the "static"
     * branch). Unknown values are returned as-is; the provider warns about
     * them and keeps the raw envelope estimate.
     */
    public String effectiveEngineUses() {
        return engineUses == null ? "static" : engineUses.trim().toLowerCase();
    }

    /**
     * Model-level static positioning error in meters (P95), measured by
     * parking sample devices on RTK truth points (2026-12-17/18 campaign:
     * 9.9 m and 14.6 m for two units → default 15).
     */
    private double staticModelMeters = 15.0;

    /** Minimum near-point frames before a calibration-point E is trusted. */
    private int staticMinFrames = 20;

    /**
     * P6 grey-scale switch (#141, spec §5.4/B6, default off): lets the
     * {@link StaticErrorResolver} use the reported-accuracy static source at
     * static priority 3. Toggling it only affects the static layer — never
     * the AUTO envelope chain nor the DEFAULT fallback.
     */
    private boolean p6Enabled = false;

    /**
     * In-progress calibration sessions older than this are lazily marked
     * ABANDONED / SESSION_TIMEOUT on the next read or finish (#141 Task 7,
     * spec §3 B5 — no dedicated scheduler; merged into this class instead of
     * a second properties bean per review note).
     */
    private int sessionTimeoutHours = 24;

    /** RTK-surveyed parking spots; a device resting within
     * {@link #CALIBRATION_RADIUS_M} of one calibrates itself (#141). */
    private List<StaticCalibrationPoint> staticCalibrationPoints = new ArrayList<>();

    /** Static calibrated values are clamped into [5, 50] m. */
    static final double STATIC_MIN_METERS = 5.0;
    static final double STATIC_MAX_METERS = 50.0;
    /** Near-point cut for calibration frames (#141 two-step experiment);
     *  public since Task 9 — the admin writeback ACL cuts its window frames
     *  with the same radius. */
    public static final double CALIBRATION_RADIUS_M = 100.0;

    /** Clamps a static candidate into [5, 50] m, two decimals HALF_UP.
     *  Public since Task 9 — the admin writeback ACL clamps the port value
     *  with this single authority instead of re-implementing the bounds. */
    public static BigDecimal clampStatic(double meters) {
        return clampStatic(BigDecimal.valueOf(meters));
    }

    public static BigDecimal clampStatic(BigDecimal meters) {
        return meters.max(BigDecimal.valueOf(STATIC_MIN_METERS))
                .min(BigDecimal.valueOf(STATIC_MAX_METERS))
                .setScale(2, RoundingMode.HALF_UP);
    }

    @Getter
    @Setter
    public static class StaticCalibrationPoint {
        /** RTK truth latitude of the parking spot. */
        private double lat;
        /** RTK truth longitude of the parking spot. */
        private double lng;
    }
}
