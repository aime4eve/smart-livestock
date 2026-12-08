package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Issue #78 §10.2: the signed-distance snapshot rides in message_args[4]. */
class AlertDtoTest {

    @Test
    void readsTheFifthMessageArgumentAsSignedDistance() {
        Alert alert = alert("[\"C001\",\"North\",\"28.1\",\"112.1\",-18.0]");

        assertThat(AlertDto.from(alert).signedDistanceM()).isEqualTo(-18.0);
    }

    @Test
    void exposesTheMessageKeySoRebaselineRowsAreIdentifiable() {
        Alert alert = alert("[]");
        alert.setMessageKey("alert.fence.escape.rebased");

        assertThat(AlertDto.from(alert).messageKey())
                .isEqualTo("alert.fence.escape.rebased");
    }

    @Test
    void legacyFourArgumentAlertsHaveNoDistance() {
        Alert alert = alert("[\"C001\",\"North\",\"28.1\",\"112.1\"]");

        assertThat(AlertDto.from(alert).signedDistanceM()).isNull();
    }

    @Test
    void malformedArgumentsDoNotBreakTheList() {
        Alert alert = alert("not-json");

        assertThat(AlertDto.from(alert).signedDistanceM()).isNull();
    }

    @Test
    void nullDistanceIsAccepted() {
        Alert alert = alert("[\"C001\",\"North\",\"28.1\",\"112.1\",null]");

        assertThat(AlertDto.from(alert).signedDistanceM()).isNull();
    }

    @Test
    void textualDistanceStillParses() {
        Alert alert = alert("[\"C001\",\"North\",\"28.1\",\"112.1\",\"12.5\"]");

        assertThat(AlertDto.from(alert).signedDistanceM()).isEqualTo(12.5);
    }

    private static Alert alert(String messageArgs) {
        Alert alert = new Alert(1L, 10L, 20L, AlertType.FENCE_APPROACH,
                Severity.WARNING, "fallback");
        alert.setId(5L);
        alert.setMessageKey("alert.fence.zoneExit");
        alert.setMessageArgs(messageArgs);
        alert.setPhase("JUST_LEFT");
        return alert;
    }
}
