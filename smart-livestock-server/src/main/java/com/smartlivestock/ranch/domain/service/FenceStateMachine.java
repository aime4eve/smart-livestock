package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.FenceState;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Issue #78 §4.4: full 4x4 transition matrix. A boundary fence only emits
 * APPROACHING (its JUST_LEFT/FAR are replaced by the aggregate alerts);
 * a zone with {@code alertOnExit=false} only advances state.
 *
 * <p>Caller contract (T9): this matrix only returns this fix's from-to
 * decision. The caller must (a) resolve every other ACTIVE phase of the same
 * (livestock, fence), (b) handle a same-phase message_key change such as
 * CROSS_SITE_ANOMALY to ESCAPE outside this matrix, and (c) expect aggregate
 * alerts attached to the home boundary fence alongside boundary phase changes.</p>
 */
@Component
public class FenceStateMachine {

    public record Decision(List<FenceState> toCreate, List<FenceState> toResolve) {
        public static Decision none() {
            return new Decision(List.of(), List.of());
        }
    }

    public Decision decide(FenceState from, FenceState to,
                           boolean boundary, boolean alertOnExit) {
        if (from == to) {
            return Decision.none();
        }
        List<FenceState> create = new ArrayList<>();
        List<FenceState> resolve = new ArrayList<>();

        if (from != FenceState.SAFE) {
            resolve.add(from);
        }
        if (to != FenceState.SAFE) {
            create.add(to);
        }

        if (boundary) {
            create.removeIf(state -> state != FenceState.APPROACHING);
        } else if (!alertOnExit) {
            create.clear();
        }
        return new Decision(List.copyOf(create), List.copyOf(resolve));
    }
}
