package com.smartlivestock.iot.application;

import com.smartlivestock.iot.application.dto.GpsLogDto;
import com.smartlivestock.iot.application.dto.TrajectoryPointDto;
import com.smartlivestock.shared.domain.MovementPhysics;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Query-time trusted-trajectory marking for the trajectory read path
 * (GitLab issue #29). The ingest pipeline keeps every legal fix untouched
 * (NIX-220 — "raw frames are never modified or dropped"), so display quality
 * can only be governed here. This service never mutates or filters rows; it
 * only attaches a per-point verdict for the frontend to draw the trusted
 * polyline with.
 *
 * <p>Walk the ascending-time sequence against the last TRUSTED fix — the
 * query-side mirror of the DRIFT state machine (GpsLogEventConsumer): an
 * untrusted fix never advances the credible position, so the point that
 * "lands back" near the trusted trajectory (issue #29's 回落点) is trusted
 * again without any lookahead. Each step is judged by the same ruler as the
 * write path, {@code MovementPhysics.assess} conventions:
 *
 * <ul>
 *   <li>invalid fix (null / out-of-range / (0,0) no-fix): untrusted;</li>
 *   <li>gap over 12 h: no speed can be inferred — re-baseline, trusted
 *       (continuity broken, issue #23 rulings);</li>
 *   <li>duplicate stamps (after the ascending sort a clock-reversed pair
 *       collapses into an ordinary step): no time elapsed, nothing to infer,
 *       never suppress (same as {@code MovementPhysics.assess});</li>
 *   <li>implied speed (haversine distance / time gap) above the animal's
 *       ruler (learned movement threshold, else species ceiling): the
 *       arriving point — the side away from the trusted trajectory — is
 *       untrusted (SPEED_CEILING);</li>
 *   <li>slow-drift criterion (issue #29 / #24): a single step displacing
 *       more than {@link #SINGLE_STEP_JUMP_METERS} with no intermediate fix
 *       inside dense-trajectory gaps. 500 m / 30 min = 0.28 m/s sails under
 *       the 5 m/s ceiling, so speed alone cannot catch a standing animal's
 *       positional wander; real walking at the 30-min cadence always shows
 *       intermediate fixes, while drift produces exactly this one-big-step
 *       excursion signature.</li>
 * </ul>
 */
@Service
public class TrajectoryTrustService {

    /**
     * Single-step displacement that marks a slow drift excursion (issue #29,
     * re-assigned from #24). 200 m ≈ 4× the largest normal grazing step
     * observed between consecutive 30-min fixes in the issue-#24 device data,
     * while drift excursions run 500 m+; calibrated from real device logs,
     * tunable if other paddocks report differently.
     */
    public static final double SINGLE_STEP_JUMP_METERS = 200.0;

    /**
     * The jump criterion only judges dense-trajectory steps: at larger gaps
     * the animal had time to cover the distance legitimately, so the speed
     * ceiling and the 12 h re-baseline take over instead.
     */
    public static final Duration MAX_JUMP_RULE_INTERVAL = Duration.ofHours(2);

    public static final String REASON_SPEED_CEILING = "SPEED_CEILING";
    public static final String REASON_SINGLE_STEP_JUMP = "SINGLE_STEP_JUMP";
    public static final String REASON_INVALID_COORD = "INVALID_COORD";

    /**
     * Marks every point of [logs] with the trusted-trajectory verdict.
     *
     * @param maxSpeedMps the animal's movement ruler: learned threshold, else
     *                    species ceiling ({@code MovementProfileService
     *                    .thresholdFor} semantics)
     */
    public List<TrajectoryPointDto> mark(List<GpsLogDto> logs, double maxSpeedMps) {
        List<GpsLogDto> ascending = logs.stream()
                .sorted(Comparator.comparing(GpsLogDto::recordedAt,
                        Comparator.nullsFirst(Comparator.naturalOrder())))
                .toList();
        List<TrajectoryPointDto> marked = new ArrayList<>(ascending.size());
        GpsLogDto anchor = null; // last trusted fix = the credible trajectory tip
        for (GpsLogDto point : ascending) {
            if (point.recordedAt() == null
                    || !MovementPhysics.isValidCoordinate(point.latitude(), point.longitude())) {
                marked.add(TrajectoryPointDto.flagged(point, REASON_INVALID_COORD));
                continue;
            }
            if (anchor == null) {
                // First valid fix: nothing to judge it against — baseline.
                marked.add(TrajectoryPointDto.trusted(point));
                anchor = point;
                continue;
            }
            Duration gap = Duration.between(anchor.recordedAt(), point.recordedAt());
            if (gap.isZero() || gap.isNegative()) {
                // Duplicate stamps: no time elapsed, nothing to infer from,
                // never suppress (same convention as MovementPhysics.assess).
                marked.add(TrajectoryPointDto.trusted(point));
                anchor = point;
                continue;
            }
            if (gap.compareTo(MovementPhysics.MAX_SPEED_INFERENCE_INTERVAL) > 0) {
                // Continuity broken: re-baseline without suppression (issue #23).
                marked.add(TrajectoryPointDto.trusted(point));
                anchor = point;
                continue;
            }
            double distance = MovementPhysics.haversineMeters(
                    anchor.latitude().doubleValue(), anchor.longitude().doubleValue(),
                    point.latitude().doubleValue(), point.longitude().doubleValue());
            // Nanos, not millis: a sub-millisecond gap must not truncate to zero.
            double seconds = gap.toNanos() / 1_000_000_000.0;
            double speed = distance / seconds;
            if (speed > maxSpeedMps) {
                marked.add(TrajectoryPointDto.flagged(point, REASON_SPEED_CEILING));
                continue;
            }
            if (distance > SINGLE_STEP_JUMP_METERS
                    && gap.compareTo(MAX_JUMP_RULE_INTERVAL) <= 0) {
                marked.add(TrajectoryPointDto.flagged(point, REASON_SINGLE_STEP_JUMP));
                continue;
            }
            marked.add(TrajectoryPointDto.trusted(point));
            anchor = point;
        }
        return marked;
    }
}
