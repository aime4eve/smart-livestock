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

    /**
     * Calibration-point near radius in meters (calibration-lifecycle plan
     * 2026-12-19 Task 1, spec §3.3). Key only in Task 1 — every consumer
     * still reads the compile-time {@link #CALIBRATION_RADIUS_M} constant
     * (100 m) until the read path switches to this field (plan T12), so the
     * default 50 (the tuned spec §2.5 target) deliberately differs from the
     * live constant today. Behaviour is unchanged by this key alone.
     */
    private double calibrationRadiusM = 50.0;

    /** Sliding-window knobs for the E time-semantics (spec §2.2/§2.3). */
    private StaticWindow staticWindow = new StaticWindow();

    /**
     * GNSS tier upgrade threshold (spec §2.4, review ISS-06): a device is
     * treated as GNSS tier while its observation window (the estimation
     * window; re-judged on every recompute) holds at least this many frames
     * with hdop present — default 1, i.e. pure presence semantics. Zero such
     * frames degrade the device to LEGACY, which the GNSS-only filter never
     * touches.
     */
    private int gnssTierMinFrames = 1;

    /**
     * GNSS-only window filter master switch (spec §2.4): on = the four
     * window queries require hdop presence for GNSS-tier devices (LEGACY
     * devices stay unfiltered, mirroring the fence engine's
     * "NULL=unknown never skips" semantics). Default off = all four queries
     * behave exactly as today.
     */
    private boolean gnssOnlyFilter = false;

    /**
     * E window semantics master switch (spec §4.2): "rolling" keeps the
     * current 30-day calendar windows (default — byte-for-byte current
     * behaviour); "sliding" switches the historical-rest source to the
     * most-recent-N qualified windows ({@link #staticWindow}) plus the
     * changepoint rule. The per-device effective_since hard cutoff is
     * independent of this switch (spec §2.1).
     */
    private String eWindowSemantics = "rolling";

    /**
     * Normalized {@link #eWindowSemantics} for consumers (plan Task 9,
     * mirroring {@link #effectiveEngineUses()}): trim + lowercase, and any
     * unknown value falls back to "rolling" — the conservative, byte-for-byte
     * current behaviour. Only the exact value "sliding" enables the new
     * window-set semantics (spec §4.2 grey carrier).
     */
    public String effectiveWindowSemantics() {
        String value = eWindowSemantics == null ? "" : eWindowSemantics.trim().toLowerCase();
        return "sliding".equals(value) ? "sliding" : "rolling";
    }

    /** True only when {@link #effectiveWindowSemantics()} is "sliding". */
    public boolean isSlidingWindow() {
        return "sliding".equals(effectiveWindowSemantics());
    }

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

    /**
     * Sliding-window knobs (spec §2.2/§2.3, plan 2026-12-19 Task 1). Keys
     * only in Task 1 — the window-set rework and the changepoint rule wire
     * them up in plan T9/T10; until then no consumer reads these fields and
     * the defaults below are the replay-tunable spec suggestions.
     */
    @Getter
    @Setter
    public static class StaticWindow {
        /** Most-recent N qualified windows kept in the sliding window set (spec §2.2 N). */
        private int maxWindows = 8;
        /** Qualified windows older than this many days stop being collected (spec §2.2 maxAge). */
        private int maxAgeDays = 7;
        /** Regime-change rule compares the most recent K windows against the full set (spec §2.3 K). */
        private int changepointK = 3;
        /** E adopts the recent median only when recent &lt; ratio × trailing (spec §2.3). */
        private double changepointRatio = 0.5;
    }
}
