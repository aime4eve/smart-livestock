package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.domain.model.MovementState;
import org.springframework.stereotype.Component;

/**
 * Issue #78 N1: the three-level engine keeps the existing movement
 * plausibility gate. Untrusted fixes never advance state; a gap or a
 * recovery frame goes through re-baseline.
 */
@Component
public class FenceEvaluationGate {

    public FenceEvaluationMode decide(MovementState from, MovementState to,
                                      boolean trusted, boolean continuous,
                                      boolean hasPrevious) {
        if (!trusted) {
            return FenceEvaluationMode.SKIP;
        }
        if (!hasPrevious) {
            return FenceEvaluationMode.FIRST_FIX;
        }
        if (!continuous) {
            return FenceEvaluationMode.LONG_GAP;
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
