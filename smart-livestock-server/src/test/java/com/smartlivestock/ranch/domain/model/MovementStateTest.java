package com.smartlivestock.ranch.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Issue #23 state machine (rulings R5 / R8 / D5): an implausible fix is
 * DRIFT; three drift fixes in a row heading the same way make a TRANSPORT;
 * only a NORMAL → NORMAL trusted continuous fix may raise an alert.
 */
class MovementStateTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        // current     | trusted | continuous | sameHeading | next
        "NORMAL       | true    | true       | false       | NORMAL",
        "NORMAL       | true    | false      | false       | NORMAL",
        "DRIFT        | true    | true       | false       | NORMAL",
        "RECOVERING   | true    | true       | false       | NORMAL",
        "TRANSPORT    | true    | true       | false       | RECOVERING",
        "TRANSPORT    | true    | false      | false       | NORMAL",
        "NORMAL       | false   | true       | false       | DRIFT",
        "NORMAL       | false   | false      | true        | DRIFT",
        "DRIFT        | false   | true       | true        | TRANSPORT",
        "DRIFT        | false   | true       | false       | DRIFT",
        "TRANSPORT    | false   | true       | false       | TRANSPORT",
        "RECOVERING   | false   | true       | false       | TRANSPORT"
    })
    void transitions(MovementState current, boolean trusted, boolean continuous,
                     boolean sameHeading, MovementState next) {
        assertThat(MovementState.next(current, trusted, continuous, sameHeading)).isEqualTo(next);
    }

    @Test
    void aTrustedFixIgnoresTheHeadingFlag() {
        assertThat(MovementState.next(MovementState.DRIFT, true, true, true)).isEqualTo(MovementState.NORMAL);
        assertThat(MovementState.next(MovementState.TRANSPORT, true, true, true))
                .isEqualTo(MovementState.RECOVERING);
    }

    @Test
    void onlyDriftHoldsTheCrediblePosition() {
        assertThat(MovementState.DRIFT.advancesPosition()).isFalse();
        assertThat(MovementState.NORMAL.advancesPosition()).isTrue();
        assertThat(MovementState.TRANSPORT.advancesPosition()).isTrue();
        assertThat(MovementState.RECOVERING.advancesPosition()).isTrue();
    }

    @Test
    void onlyATrustedContinuousNormalToNormalFixMayAlert() {
        assertThat(MovementState.evaluatesAlerts(MovementState.NORMAL, MovementState.NORMAL, true)).isTrue();

        // drift, transport and broken continuity all re-baseline silently (R8 / D5)
        assertThat(MovementState.evaluatesAlerts(MovementState.DRIFT, MovementState.NORMAL, true)).isFalse();
        assertThat(MovementState.evaluatesAlerts(MovementState.RECOVERING, MovementState.NORMAL, true)).isFalse();
        assertThat(MovementState.evaluatesAlerts(MovementState.NORMAL, MovementState.DRIFT, true)).isFalse();
        assertThat(MovementState.evaluatesAlerts(MovementState.NORMAL, MovementState.NORMAL, false)).isFalse();
    }
}
