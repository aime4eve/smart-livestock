package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.domain.model.MovementState;
import org.junit.jupiter.api.Test;

import static com.smartlivestock.ranch.domain.model.MovementState.DRIFT;
import static com.smartlivestock.ranch.domain.model.MovementState.NORMAL;
import static com.smartlivestock.ranch.domain.model.MovementState.RECOVERING;
import static com.smartlivestock.ranch.domain.model.MovementState.TRANSPORT;
import static org.assertj.core.api.Assertions.assertThat;

class FenceEvaluationGateTest {

    private final FenceEvaluationGate gate = new FenceEvaluationGate();

    @Test
    void normalTrustedContinuousFixEvaluates() {
        assertThat(gate.decide(NORMAL, NORMAL, true, true, true))
                .isEqualTo(FenceEvaluationMode.NORMAL);
    }

    @Test
    void untrustedFixNeverAdvances() {
        assertThat(gate.decide(NORMAL, DRIFT, false, true, true))
                .isEqualTo(FenceEvaluationMode.SKIP);
    }

    @Test
    void firstCredibleFixOnlyAssociates() {
        assertThat(gate.decide(NORMAL, NORMAL, true, true, false))
                .isEqualTo(FenceEvaluationMode.FIRST_FIX);
    }

    @Test
    void longGapRebaselines() {
        assertThat(gate.decide(NORMAL, NORMAL, true, false, true))
                .isEqualTo(FenceEvaluationMode.LONG_GAP);
    }

    @Test
    void driftToNormalIsRecovery() {
        assertThat(gate.decide(DRIFT, NORMAL, true, true, true))
                .isEqualTo(FenceEvaluationMode.RECOVERY);
    }

    @Test
    void recoveringToNormalIsRecovery() {
        assertThat(gate.decide(RECOVERING, NORMAL, true, true, true))
                .isEqualTo(FenceEvaluationMode.RECOVERY);
    }

    @Test
    void transportToRecoveringFrameSkips() {
        assertThat(gate.decide(TRANSPORT, RECOVERING, true, true, true))
                .isEqualTo(FenceEvaluationMode.SKIP);
    }
}
