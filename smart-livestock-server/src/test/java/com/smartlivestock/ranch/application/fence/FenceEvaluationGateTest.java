package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.domain.model.MovementState;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static com.smartlivestock.ranch.domain.model.MovementState.DRIFT;
import static com.smartlivestock.ranch.domain.model.MovementState.NORMAL;
import static com.smartlivestock.ranch.domain.model.MovementState.RECOVERING;
import static com.smartlivestock.ranch.domain.model.MovementState.TRANSPORT;
import static org.assertj.core.api.Assertions.assertThat;

class FenceEvaluationGateTest {

    private static final Duration FIVE_MINUTES = Duration.ofMinutes(5);

    private final FenceEvaluationGate gate = new FenceEvaluationGate();

    @Test
    void normalTrustedContinuousFixEvaluates() {
        assertThat(gate.decide(NORMAL, NORMAL, true, true, true, FIVE_MINUTES))
                .isEqualTo(FenceEvaluationMode.NORMAL);
    }

    @Test
    void untrustedFixNeverAdvances() {
        assertThat(gate.decide(NORMAL, DRIFT, false, true, true, FIVE_MINUTES))
                .isEqualTo(FenceEvaluationMode.SKIP);
    }

    @Test
    void firstCredibleFixOnlyAssociates() {
        assertThat(gate.decide(NORMAL, NORMAL, true, true, false, FIVE_MINUTES))
                .isEqualTo(FenceEvaluationMode.FIRST_FIX);
    }

    @Test
    void longGapRebaselines() {
        assertThat(gate.decide(NORMAL, NORMAL, true, false, true, Duration.ofHours(13)))
                .isEqualTo(FenceEvaluationMode.LONG_GAP);
    }

    @Test
    void clockReversedFixSkipsInsteadOfRebaselining() {
        assertThat(gate.decide(NORMAL, NORMAL, true, false, true, Duration.ofMinutes(-5)))
                .isEqualTo(FenceEvaluationMode.SKIP);
        assertThat(gate.decide(NORMAL, NORMAL, true, false, true, Duration.ZERO))
                .isEqualTo(FenceEvaluationMode.SKIP);
    }

    @Test
    void unknownGapSkipsRatherThanGuessing() {
        assertThat(gate.decide(NORMAL, NORMAL, true, false, true, null))
                .isEqualTo(FenceEvaluationMode.SKIP);
    }

    @Test
    void driftToNormalIsRecovery() {
        assertThat(gate.decide(DRIFT, NORMAL, true, true, true, FIVE_MINUTES))
                .isEqualTo(FenceEvaluationMode.RECOVERY);
    }

    @Test
    void recoveringToNormalIsRecovery() {
        assertThat(gate.decide(RECOVERING, NORMAL, true, true, true, FIVE_MINUTES))
                .isEqualTo(FenceEvaluationMode.RECOVERY);
    }

    @Test
    void transportToRecoveringFrameSkips() {
        assertThat(gate.decide(TRANSPORT, RECOVERING, true, true, true, FIVE_MINUTES))
                .isEqualTo(FenceEvaluationMode.SKIP);
    }
}
