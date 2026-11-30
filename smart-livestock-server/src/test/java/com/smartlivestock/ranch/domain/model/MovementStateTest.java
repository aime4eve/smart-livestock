package com.smartlivestock.ranch.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class MovementStateTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        // current      | trusted | next
        "NORMAL        | true    | NORMAL",
        "NORMAL        | false   | SUSPECT",
        "SUSPECT       | true    | NORMAL",
        "SUSPECT       | false   | TRANSPORT",
        "TRANSPORT     | true    | RECOVERING",
        "TRANSPORT     | false   | TRANSPORT",
        "RECOVERING    | true    | NORMAL",
        "RECOVERING    | false   | TRANSPORT"
    })
    void transitions(MovementState current, boolean trusted, MovementState next) {
        assertThat(current.next(trusted)).isEqualTo(next);
    }

    @Test
    void onlySuspectHoldsTheCrediblePosition() {
        assertThat(MovementState.SUSPECT.advancesPosition()).isFalse();
        assertThat(MovementState.NORMAL.advancesPosition()).isTrue();
        assertThat(MovementState.TRANSPORT.advancesPosition()).isTrue();
        assertThat(MovementState.RECOVERING.advancesPosition()).isTrue();
    }

    @Test
    void onlyNormalEvaluatesFences() {
        for (MovementState state : MovementState.values()) {
            assertThat(state.evaluatesAlerts()).isEqualTo(state == MovementState.NORMAL);
        }
    }
}
