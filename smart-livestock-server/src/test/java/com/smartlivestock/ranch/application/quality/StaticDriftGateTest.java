package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.port.dto.MotionEvidence;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StaticDriftGateTest {

    private static MotionEvidence evidence(int steps, String accelG, int restFrames) {
        return new MotionEvidence(steps, new BigDecimal(accelG), restFrames, 5);
    }

    @Test
    void stationaryDeviceWithHundredMetreDrift_isSuppressedByItsOwnNoiseEnvelope() {
        StaticDriftGate.Decision decision = StaticDriftGate.evaluate(
                evidence(0, "1.06", 5), new BigDecimal("92.69"), 101.4, 3);

        assertTrue(decision.staticEvidence());
        assertTrue(decision.suppress());
        assertTrue(decision.envelopeMeters() > 101.4);
    }

    @Test
    void threeMetreBoundaryFlap_isSuppressed() {
        StaticDriftGate.Decision decision = StaticDriftGate.evaluate(
                evidence(0, "1.06", 5), new BigDecimal("92.69"), 3.1, 3);

        assertTrue(decision.suppress());
    }

    @Test
    void lowGravityRestDevice_isStillRest() {
        StaticDriftGate.Decision decision = StaticDriftGate.evaluate(
                evidence(0, "0.46", 5), new BigDecimal("49.90"), 10.0, 3);

        assertTrue(decision.staticEvidence());
        assertTrue(decision.suppress());
    }

    @Test
    void stepsPresent_meansMovementAndIsNeverSuppressed() {
        StaticDriftGate.Decision decision = StaticDriftGate.evaluate(
                evidence(12, "1.06", 0), new BigDecimal("92.69"), 101.4, 3);

        assertFalse(decision.staticEvidence());
        assertFalse(decision.suppress());
    }

    @Test
    void highAcceleration_meansMovementAndIsNeverSuppressed() {
        StaticDriftGate.Decision decision = StaticDriftGate.evaluate(
                evidence(0, "3.20", 0), new BigDecimal("92.69"), 101.4, 3);

        assertFalse(decision.staticEvidence());
        assertFalse(decision.suppress());
    }

    @Test
    void accurateDeviceWithLargeExcursion_isNotSuppressed() {
        StaticDriftGate.Decision decision = StaticDriftGate.evaluate(
                evidence(0, "1.06", 5), new BigDecimal("5.0"), 101.4, 3);

        assertTrue(decision.staticEvidence());
        assertFalse(decision.suppress());
    }

    @Test
    void tooFewRestFrames_isNotEnoughEvidence() {
        StaticDriftGate.Decision decision = StaticDriftGate.evaluate(
                evidence(0, "1.06", 2), new BigDecimal("92.69"), 101.4, 3);

        assertFalse(decision.staticEvidence());
        assertFalse(decision.suppress());
    }

    @Test
    void stableWindow_suppressesHundredMetreSpike() {
        WindowedMotionClassifier.Result window = new WindowedMotionClassifier.Result(
                WindowedMotionClassifier.State.UNKNOWN, 12.0, 101.0, 12, 100);

        StaticDriftGate.Decision decision = StaticDriftGate.evaluate(
                evidence(0, "1.06", 5), new BigDecimal("92.69"), 101.4, 3, window);

        assertTrue(decision.windowAvailable());
        assertTrue(decision.windowStable());
        assertTrue(decision.suppress());
    }

    @Test
    void relocatedButNowStationary_staysSuppressible() {
        // Long median still spans the old location; the current fix sits on
        // the short median, so the animal is stationary at the new place.
        WindowedMotionClassifier.Result window = new WindowedMotionClassifier.Result(
                WindowedMotionClassifier.State.MOVING, 222.0, 2.0, 12, 100);

        StaticDriftGate.Decision decision = StaticDriftGate.evaluate(
                evidence(0, "1.06", 5), new BigDecimal("92.69"), 101.4, 3, window);

        assertTrue(decision.windowStable());
        assertTrue(decision.suppress());
    }

    @Test
    void unstableWindow_vetoesSuppression() {
        WindowedMotionClassifier.Result window = new WindowedMotionClassifier.Result(
                WindowedMotionClassifier.State.MOVING, 120.0, 100.0, 12, 100);

        StaticDriftGate.Decision decision = StaticDriftGate.evaluate(
                evidence(0, "1.06", 5), new BigDecimal("92.69"), 101.4, 3, window);

        assertTrue(decision.windowAvailable());
        assertFalse(decision.windowStable());
        assertFalse(decision.suppress());
    }

    @Test
    void nullQualityFallsBackToThirtyMetreDefault() {
        StaticDriftGate.Decision inside = StaticDriftGate.evaluate(
                evidence(0, "1.06", 5), null, 44.0, 3);
        StaticDriftGate.Decision outside = StaticDriftGate.evaluate(
                evidence(0, "1.06", 5), null, 46.0, 3);

        assertTrue(inside.suppress());
        assertFalse(outside.suppress());
    }
}
