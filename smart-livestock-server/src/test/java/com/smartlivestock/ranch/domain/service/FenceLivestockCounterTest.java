package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.service.FenceLivestockCounter.PositionFix;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * JVM unit tests for the shared fence counting rule (GitLab issue #35).
 * The same rule backs the ranch overview and the live signal frames, so
 * both surfaces must agree: active fences only, fresh TRACKER fixes only
 * (the TRACKER filter itself lives at the call sites), point-in-polygon.
 */
class FenceLivestockCounterTest {

    private static final Instant NOW = Instant.parse("2026-12-02T00:00:00Z");

    private final FenceLivestockCounter counter =
            new FenceLivestockCounter(Clock.fixed(NOW, ZoneOffset.UTC));

    private static Fence fenceAt(String name, boolean active) {
        Fence fence = new Fence(1L, name, List.of(
                new GpsCoordinate("28.0", "112.0"),
                new GpsCoordinate("28.1", "112.0"),
                new GpsCoordinate("28.1", "112.1"),
                new GpsCoordinate("28.0", "112.1")
        ), "#4CAF50");
        fence.setId(10L);
        if (!active) fence.disable();
        return fence;
    }

    private static Livestock livestockInside(Instant fixAt) {
        Livestock livestock = new Livestock(1L, "SL-001", "Holstein", "F", null, null);
        livestock.setId(1L);
        livestock.updatePosition(new BigDecimal("28.05"), new BigDecimal("112.05"), fixAt);
        return livestock;
    }

    private static PositionFix fixInside(Instant fixAt) {
        return new PositionFix(
                1L,
                new BigDecimal("28.05"),
                new BigDecimal("112.05"),
                fixAt
        );
    }

    @Test
    void inactiveFenceIsNeverCounted() {
        Fence inactive = fenceAt("西区", false);
        Livestock inside = livestockInside(NOW);

        assertThat(counter.countInFence(List.of(inside), inactive)).isZero();
        assertThat(counter.countFixesInFence(List.of(fixInside(NOW)), inactive)).isZero();
    }

    @Test
    void staleFixOutsideFreshnessWindowIsNotCounted() {
        Fence active = fenceAt("东区", true);
        Instant edge = NOW.minus(FenceLivestockCounter.POSITION_MAX_AGE);
        Instant beyond = edge.minusSeconds(1);

        // Inside the window (boundary inclusive) both input shapes count.
        assertThat(counter.countInFence(List.of(livestockInside(edge)), active)).isEqualTo(1);
        assertThat(counter.countFixesInFence(List.of(fixInside(edge)), active)).isEqualTo(1);
        // One second beyond the 24h window drops out on both shapes.
        assertThat(counter.countInFence(List.of(livestockInside(beyond)), active)).isZero();
        assertThat(counter.countFixesInFence(List.of(fixInside(beyond)), active)).isZero();
        // A fix without a verifiable time cannot be proven fresh. Built via
        // reconstitutePosition because updatePosition null-guards to now().
        Livestock untimestamped = new Livestock(1L, "SL-002", "Holstein", "F", null, null);
        untimestamped.setId(2L);
        untimestamped.reconstitutePosition(
                new BigDecimal("28.05"), new BigDecimal("112.05"), null);
        assertThat(counter.countInFence(List.of(untimestamped), active)).isZero();
    }

    @Test
    void aggregateAndSnapshotShapesAgreeOnSameInput() {
        Fence active = fenceAt("东区", true);
        List<Livestock> livestock = List.of(
                livestockInside(NOW.minus(Duration.ofHours(1))),
                livestockInside(NOW.minus(Duration.ofHours(30))),  // stale
                livestockInside(NOW)                               // fresh, outside polygon below
        );
        ((Livestock) livestock.get(2)).updatePosition(
                new BigDecimal("28.5"), new BigDecimal("112.5"), NOW);
        List<PositionFix> fixes = List.of(
                fixInside(NOW.minus(Duration.ofHours(1))),
                fixInside(NOW.minus(Duration.ofHours(30))),
                new PositionFix(3L, new BigDecimal("28.5"), new BigDecimal("112.5"), NOW)
        );

        // Same logical positions must produce the same count on either
        // shape — this is the contract that keeps the live signal frame
        // and the ranch overview numerically identical (issue #35, case d).
        assertThat(counter.countInFence(livestock, active))
                .isEqualTo(1)
                .isEqualTo(counter.countFixesInFence(fixes, active));
    }

    @Test
    void outsidePolygonStillNotCountedAfterUnification() {
        Fence active = fenceAt("东区", true);
        PositionFix outside = new PositionFix(
                2L, new BigDecimal("28.5"), new BigDecimal("112.5"), NOW);
        assertThat(counter.countFixesInFence(List.of(outside), active)).isZero();
    }
}
