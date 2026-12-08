package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.shared.domain.MovementPhysics;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Issue #78 N1: the three-level engine keeps the existing movement
 * plausibility gate. Untrusted fixes never advance state; a real gap or a
 * recovery frame goes through re-baseline.
 *
 * <p>A clock-reversed / replayed fix ({@code elapsed <= 0}) is SKIP, not
 * LONG_GAP: MovementPhysics returns no speed for both, and treating the
 * clock case as a gap would fire a spurious .rebased alert (P2 review M3).
 * The caller must pass the real interval; null means "unknown", which is
 * also SKIP rather than a guessed rebaseline.</p>
 */
@Component
public class FenceEvaluationGate {

    public FenceEvaluationMode decide(MovementState from, MovementState to,
                                      boolean trusted, boolean continuous,
                                      boolean hasPrevious, Duration elapsed) {
        if (!trusted) {
            return FenceEvaluationMode.SKIP;
        }
        if (!hasPrevious) {
            return FenceEvaluationMode.FIRST_FIX;
        }
        if (elapsed != null) {
            if (elapsed.isZero() || elapsed.isNegative()) {
                return FenceEvaluationMode.SKIP;
            }
            if (elapsed.compareTo(MovementPhysics.MAX_SPEED_INFERENCE_INTERVAL) > 0) {
                return FenceEvaluationMode.LONG_GAP;
            }
        }
        if (!continuous) {
            // The caller did not supply an interval; never guess a long gap.
            return FenceEvaluationMode.SKIP;
        }
        if (MovementState.evaluatesAlerts(from, to, true)) {
            return FenceEvaluationMode.NORMAL;
        }
        if (to == MovementState.NORMAL) {
            return FenceEvaluationMode.RECOVERY;
        }
        return FenceEvaluationMode.SKIP;
    }
}
