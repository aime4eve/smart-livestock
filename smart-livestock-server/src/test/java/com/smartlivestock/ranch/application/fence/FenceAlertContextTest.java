package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.MovementState;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Issue #141 — the per-frame GNSS quality indicators (hdop / satelliteCount)
 * ride on the context without breaking any pre-#141 constructor: every old
 * signature still compiles and yields null quality, which the engine reads
 * as unknown (never as good or bad).
 */
class FenceAlertContextTest {

    private static final Instant T0 = Instant.parse("2026-12-18T09:00:00Z");

    private static Livestock animal() {
        Livestock livestock = new Livestock(1L, "C001", "ANGUS", "FEMALE", null, null);
        livestock.setId(10L);
        return livestock;
    }

    private static GpsCoordinate point(String lat) {
        return new GpsCoordinate(new BigDecimal(lat), new BigDecimal("112.8510"));
    }

    @Test
    void canonicalConstructor_carriesFrameGnssQuality() {
        FenceAlertContext context = new FenceAlertContext(
                animal(), 1L, 7L, point("28.2460"), point("28.2458"), null,
                MovementState.NORMAL, MovementState.NORMAL, true, true,
                T0, T0.plusSeconds(30), "AGENTIC_PLATFORM",
                new BigDecimal("2.5"), 377,
                new BigDecimal("1.2"), 9);

        assertEquals(new BigDecimal("1.2"), context.hdop());
        assertEquals(Integer.valueOf(9), context.satelliteCount());
    }

    @Test
    void canonicalConstructor_allowsNullQuality_forLegacyFirmware() {
        FenceAlertContext context = new FenceAlertContext(
                animal(), 1L, 7L, point("28.2460"), point("28.2458"), null,
                MovementState.NORMAL, MovementState.NORMAL, true, true,
                T0, T0.plusSeconds(30), "AGENTIC_PLATFORM",
                null, null, null, null);

        assertNull(context.hdop());
        assertNull(context.satelliteCount());
    }

    @Test
    void preFullSignatureConstructor_compilesAndLeavesQualityNull() {
        // The pre-#141 full signature (accuracy + stepNumber, no quality).
        FenceAlertContext context = new FenceAlertContext(
                animal(), 1L, 7L, point("28.2460"), point("28.2458"), point("28.2458"),
                MovementState.NORMAL, MovementState.NORMAL, true, true,
                T0, T0.plusSeconds(30), "AGENTIC_PLATFORM",
                new BigDecimal("2.5"), 377);

        assertNull(context.hdop(), "old signature must not fake a quality value");
        assertNull(context.satelliteCount(), "old signature must not fake a quality value");
        assertEquals(new BigDecimal("2.5"), context.accuracy());
        assertEquals(Integer.valueOf(377), context.stepNumber());
    }

    @Test
    void accuracyOnlyConstructor_compilesAndLeavesQualityNull() {
        FenceAlertContext context = new FenceAlertContext(
                animal(), 1L, 7L, point("28.2460"), point("28.2458"), point("28.2458"),
                MovementState.NORMAL, MovementState.NORMAL, true, true,
                T0, T0.plusSeconds(30), "AGENTIC_PLATFORM",
                new BigDecimal("2.5"));

        assertNull(context.hdop());
        assertNull(context.satelliteCount());
        assertNull(context.stepNumber());
    }

    @Test
    void minimalConstructor_compilesAndLeavesQualityNull() {
        FenceAlertContext context = new FenceAlertContext(
                animal(), 1L, 7L, point("28.2460"), point("28.2458"),
                MovementState.NORMAL, MovementState.NORMAL, true, true,
                T0, T0.plusSeconds(30), "AGENTIC_PLATFORM");

        assertNull(context.previousRaw());
        assertNull(context.accuracy());
        assertNull(context.stepNumber());
        assertNull(context.hdop());
        assertNull(context.satelliteCount());
    }
}
