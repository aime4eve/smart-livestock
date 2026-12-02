package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Counts livestock against fences by point-in-polygon on each animal's last
 * known GPS position. Single source shared by ranch-overview and the live
 * signal frames so both report the same semantics: only livestock with a
 * GPS fix inside an ACTIVE fence are counted; animals without a fix belong
 * to no fence at all.
 */
@Component
public class FenceLivestockCounter {

    /**
     * A position fix older than this window is treated as stale and stops
     * counting toward any fence (GitLab issue #35): without it, an animal
     * whose tracker was removed, sold, or moved keeps inflating its old
     * fence's count forever, because the last known position never expires.
     * Deliberately a class constant (not configuration) so every surface
     * sharing this counter keeps the identical cutoff; revisit only
     * together with the ranch-overview semantics.
     */
    public static final Duration POSITION_MAX_AGE = Duration.ofHours(24);

    private final Clock clock;

    public FenceLivestockCounter(Clock clock) {
        this.clock = clock;
    }

    /**
     * A single animal position candidate for fence counting: the animal id
     * plus its last known fix and the fix time. Lets snapshot-based callers
     * (live signal frames) reuse the exact same counting rule as the
     * aggregate-based ranch-overview path.
     */
    public record PositionFix(
            Long livestockId,
            BigDecimal latitude,
            BigDecimal longitude,
            Instant recordedAt
    ) {}

    public boolean hasGpsFix(Livestock livestock) {
        return livestock.getLastLatitude() != null && livestock.getLastLongitude() != null;
    }

    /**
     * Livestock currently located inside the fence polygon.
     * Returns 0 for an inactive fence; fixes older than
     * {@link #POSITION_MAX_AGE} (or without a verifiable fix time) are not
     * counted.
     */
    public int countInFence(List<Livestock> livestockList, Fence fence) {
        if (!fence.isActive()) return 0;
        Instant now = clock.instant();
        return (int) livestockList.stream()
                .filter(this::hasGpsFix)
                .filter(l -> isFresh(l.getLastPositionAt(), now))
                .filter(l -> inside(fence, l.getLastLatitude(), l.getLastLongitude()))
                .count();
    }

    /**
     * Snapshot-fix variant used by the live signal frames (GitLab issue
     * #35). Same rule as {@link #countInFence(List, Fence)}: active fence
     * only, fresh fix only, point-in-polygon. Callers apply the
     * TRACKER-device filter before building the fix list, mirroring the
     * ranch-overview call site. (Named apart from countInFence because the
     * two List element types would otherwise clash by erasure.)
     */
    public int countFixesInFence(List<PositionFix> fixes, Fence fence) {
        if (!fence.isActive()) return 0;
        Instant now = clock.instant();
        return (int) fixes.stream()
                .filter(f -> isFresh(f.recordedAt(), now))
                .filter(f -> inside(fence, f.latitude(), f.longitude()))
                .count();
    }

    /**
     * A fix without a verifiable time cannot be proven fresh — treat it as
     * stale so unknown-age coordinates never inflate a count.
     */
    private boolean isFresh(Instant fixAt, Instant now) {
        return fixAt != null && !fixAt.isBefore(now.minus(POSITION_MAX_AGE));
    }

    private boolean inside(Fence fence, BigDecimal latitude, BigDecimal longitude) {
        return fence.contains(new GpsCoordinate(latitude, longitude));
    }
}
