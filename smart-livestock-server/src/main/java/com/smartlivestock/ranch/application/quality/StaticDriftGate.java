package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.port.dto.MotionEvidence;

import java.math.BigDecimal;

/**
 * P1 static-drift gate: decide whether one GPS fix is plausible enough to
 * evaluate against a fence.
 *
 * <p>The existing speed gate only rejects fixes above the species ceiling
 * (5 m/s for cattle). A stationary device can drift hundreds of metres over
 * minutes at 0.1–0.2 m/s, pass that gate, and produce false fence exits. The
 * device itself already reports the counter-evidence: zero steps and an
 * acceleration magnitude at rest (~1 g).</p>
 *
 * <p>Suppression is deliberately bounded by the device's own noise envelope
 * (1.5 × max(E, 10 m)); excursions beyond that need the window-median
 * evidence added in P1.5. This class never turns a large unexplained jump
 * into “stationary” on step/acceleration alone.</p>
 *
 * <p>This class is pure and deterministic so it can be unit-tested with real
 * frames. It does not mutate raw GPS; it only decides whether the consumer
 * should hold the credible position for this frame.</p>
 */
public final class StaticDriftGate {

    // Device mounting and accelerometer scale vary: 317 rests at 0.46-0.74 g
    // while 277/307 rest at 0.9-1.2 g. The step counter remains the primary
    // signal; this band only excludes clearly active frames (2 g+).
    static final double REST_MIN_G = 0.25;
    static final double REST_MAX_G = 1.4;
    static final double DEFAULT_DEVICE_E_METERS = 30.0;
    static final double MIN_ENVELOPE_METERS = 10.0;
    static final double ENVELOPE_MULTIPLIER = 1.5;

    private StaticDriftGate() {}

    /**
     * @param evidence        step/acceleration evidence for this frame
     * @param deviceE         device quality E (p95 static error), null = default 30 m
     * @param excursionMeters distance from the previous credible position
     * @param minRestFrames   how many of the sampled frames must look at rest
     */
    public static Decision evaluate(MotionEvidence evidence, BigDecimal deviceE,
                                    double excursionMeters, int minRestFrames) {
        return evaluate(evidence, deviceE, excursionMeters, minRestFrames, null);
    }

    /**
     * @param window window-median verdict for the same fix; null when the
     *               caller did not query it (small excursion / disabled).
     *               A stable window (short-vs-long median <= 40 m) is the
     *               evidence that the 101 m single-frame spike is drift, not
     *               movement. When the window is available and unstable, the
     *               frame is never suppressed even if steps/accel look rest.
     */
    public static Decision evaluate(MotionEvidence evidence, BigDecimal deviceE,
                                    double excursionMeters, int minRestFrames,
                                    WindowedMotionClassifier.Result window) {
        boolean staticEvidence = evidence != null
                && evidence.stepNumber() != null
                && evidence.stepNumber() == 0
                && isRestAcceleration(evidence.accelMagnitudeG())
                && evidence.restFrameCount() >= Math.max(1, minRestFrames);

        double e = deviceE == null ? DEFAULT_DEVICE_E_METERS : deviceE.doubleValue();
        double envelope = ENVELOPE_MULTIPLIER * Math.max(e, MIN_ENVELOPE_METERS);
        boolean windowAvailable = window != null
                && window.shortSamples() >= 3 && window.longSamples() >= 3;
        // Stable means either the long median agrees with the short one, or
        // the current fix sits inside the short-window median (the animal has
        // just relocated and is now stationary at the new place). The latter
        // keeps suppression working in the 12 h window where the long median
        // still spans the old and new locations.
        boolean windowStable = windowAvailable
                && (window.shortToLongMeters() <= WindowedMotionClassifier.MOVING_THRESHOLD_METERS
                || window.currentToShortMeters() <= WindowedMotionClassifier.MOVING_THRESHOLD_METERS);
        boolean suppress = staticEvidence && excursionMeters > 0 && excursionMeters < envelope
                && (!windowAvailable || windowStable);

        return new Decision(staticEvidence, suppress, excursionMeters, envelope,
                evidence == null ? 0 : evidence.restFrameCount(),
                windowAvailable, windowStable,
                windowAvailable ? window.shortToLongMeters() : Double.NaN,
                evidence == null ? null : evidence.stepNumber(),
                evidence == null ? null : evidence.accelMagnitudeG());
    }

    public static boolean isRestAcceleration(BigDecimal accelMagnitudeG) {
        if (accelMagnitudeG == null) {
            return false;
        }
        double g = accelMagnitudeG.doubleValue();
        return g >= REST_MIN_G && g <= REST_MAX_G;
    }

    public record Decision(
            boolean staticEvidence,
            boolean suppress,
            double excursionMeters,
            double envelopeMeters,
            int restFrameCount,
            boolean windowAvailable,
            boolean windowStable,
            double windowShortToLongMeters,
            Integer stepNumber,
            BigDecimal accelMagnitudeG
    ) {
    }
}
