package com.smartlivestock.ranch.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class MovementStateTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        // current      | trusted | away  | next
        "NORMAL        | true    | false | NORMAL",
        "SUSPECT       | true    | false | NORMAL",
        "TRANSPORT     | true    | false | RECOVERING",
        "RECOVERING    | true    | false | NORMAL",
        "NORMAL        | false   | true  | SUSPECT",
        "NORMAL        | false   | false | SUSPECT",
        "SUSPECT       | false   | true  | TRANSPORT",
        "SUSPECT       | false   | false | SUSPECT",
        "TRANSPORT     | false   | true  | TRANSPORT",
        "TRANSPORT     | false   | false | TRANSPORT",
        "RECOVERING    | false   | false | TRANSPORT"
    })
    void transitions(MovementState current, boolean trusted, boolean continuingAway, MovementState next) {
        assertThat(current.next(trusted, continuingAway)).isEqualTo(next);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aTrustedFixIgnoresTheAwayFlag(boolean continuingAway) {
        assertThat(MovementState.SUSPECT.next(true, continuingAway)).isEqualTo(MovementState.NORMAL);
        assertThat(MovementState.TRANSPORT.next(true, continuingAway)).isEqualTo(MovementState.RECOVERING);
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
