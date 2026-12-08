package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.FenceState;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.smartlivestock.ranch.domain.model.FenceState.APPROACHING;
import static com.smartlivestock.ranch.domain.model.FenceState.FAR;
import static com.smartlivestock.ranch.domain.model.FenceState.JUST_LEFT;
import static com.smartlivestock.ranch.domain.model.FenceState.SAFE;
import static org.assertj.core.api.Assertions.assertThat;

class FenceStateMachineTest {

    private final FenceStateMachine machine = new FenceStateMachine();

    @Test
    void fullMatrixForNormalZone() {
        assertDecision(SAFE, SAFE, List.of(), List.of());
        assertDecision(SAFE, APPROACHING, List.of(APPROACHING), List.of());
        assertDecision(SAFE, JUST_LEFT, List.of(JUST_LEFT), List.of());
        assertDecision(SAFE, FAR, List.of(FAR), List.of());

        assertDecision(APPROACHING, SAFE, List.of(), List.of(APPROACHING));
        assertDecision(APPROACHING, APPROACHING, List.of(), List.of());
        assertDecision(APPROACHING, JUST_LEFT, List.of(JUST_LEFT), List.of(APPROACHING));
        assertDecision(APPROACHING, FAR, List.of(FAR), List.of(APPROACHING));

        assertDecision(JUST_LEFT, SAFE, List.of(), List.of(JUST_LEFT));
        assertDecision(JUST_LEFT, APPROACHING, List.of(APPROACHING), List.of(JUST_LEFT));
        assertDecision(JUST_LEFT, JUST_LEFT, List.of(), List.of());
        assertDecision(JUST_LEFT, FAR, List.of(FAR), List.of(JUST_LEFT));

        assertDecision(FAR, SAFE, List.of(), List.of(FAR));
        assertDecision(FAR, APPROACHING, List.of(APPROACHING), List.of(FAR));
        assertDecision(FAR, JUST_LEFT, List.of(JUST_LEFT), List.of(FAR));
        assertDecision(FAR, FAR, List.of(), List.of());
    }

    @Test
    void boundaryOnlyEmitsApproaching() {
        assertThat(machine.decide(SAFE, APPROACHING, true, true).toCreate())
                .containsExactly(APPROACHING);
        assertThat(machine.decide(SAFE, JUST_LEFT, true, true).toCreate()).isEmpty();
        assertThat(machine.decide(SAFE, FAR, true, true).toCreate()).isEmpty();
        assertThat(machine.decide(APPROACHING, FAR, true, true).toCreate()).isEmpty();
        assertThat(machine.decide(APPROACHING, FAR, true, true).toResolve())
                .containsExactly(APPROACHING);
    }

    @Test
    void boundaryTakesPrecedenceOverAlertOnExit() {
        assertThat(machine.decide(SAFE, APPROACHING, true, false).toCreate())
                .containsExactly(APPROACHING);
        assertThat(machine.decide(SAFE, JUST_LEFT, true, false).toCreate()).isEmpty();
        assertThat(machine.decide(SAFE, FAR, true, false).toCreate()).isEmpty();
        assertThat(machine.decide(APPROACHING, FAR, true, false).toResolve())
                .containsExactly(APPROACHING);
    }

    @Test
    void zoneWithoutAlertOnExitOnlyAdvancesState() {
        assertThat(machine.decide(SAFE, JUST_LEFT, false, false).toCreate()).isEmpty();
        assertThat(machine.decide(SAFE, FAR, false, false).toCreate()).isEmpty();
        assertThat(machine.decide(APPROACHING, JUST_LEFT, false, false).toCreate()).isEmpty();
        assertThat(machine.decide(APPROACHING, JUST_LEFT, false, false).toResolve())
                .containsExactly(APPROACHING);
    }

    private void assertDecision(FenceState from, FenceState to,
                                List<FenceState> create, List<FenceState> resolve) {
        FenceStateMachine.Decision decision = machine.decide(from, to, false, true);
        assertThat(decision.toCreate()).as("%s -> %s create", from, to).containsExactlyElementsOf(create);
        assertThat(decision.toResolve()).as("%s -> %s resolve", from, to).containsExactlyElementsOf(resolve);
    }
}
