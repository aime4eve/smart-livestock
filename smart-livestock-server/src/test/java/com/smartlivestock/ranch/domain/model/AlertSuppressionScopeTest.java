package com.smartlivestock.ranch.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the suppression scope key construction site — the key
 * formats are load-bearing for the active unique index on
 * alert_suppressions, so their exact shape is locked here.
 */
class AlertSuppressionScopeTest {

    // --- Device scope ---

    @Test
    void deviceScopeKeyUsesTypeAndDeviceIdWithFixedSceneD() {
        AlertSuppressionScope scope = AlertSuppressionScope.device(42L, AlertType.DEVICE_OFFLINE);

        assertThat(scope.getScopeKey()).isEqualTo("DEVICE_OFFLINE|d42");
        assertThat(scope.getScene()).isEqualTo("D");
    }

    @Test
    void deviceScopeKeysDifferByAlertType() {
        String offline = AlertSuppressionScope.device(7L, AlertType.DEVICE_OFFLINE).getScopeKey();
        String battery = AlertSuppressionScope.device(7L, AlertType.DEVICE_LOW_BATTERY).getScopeKey();

        assertThat(offline).isNotEqualTo(battery);
        assertThat(battery).isEqualTo("DEVICE_LOW_BATTERY|d7");
    }

    // --- Needs-on-site scope ---

    @Test
    void needsOnSiteScopeKeyUsesLiteralAndDoesNotClashWithOfflineScope() {
        AlertSuppressionScope scope = AlertSuppressionScope.needsOnSite(42L);

        assertThat(scope.getScopeKey()).isEqualTo("NEEDS_ON_SITE|d42");
        assertThat(scope.getScene()).isEqualTo("D");

        // Keyed differently from the offline scope so the two never silence each other.
        assertThat(scope.getScopeKey())
                .isNotEqualTo(AlertSuppressionScope.device(42L, AlertType.DEVICE_OFFLINE).getScopeKey());
    }

    // --- Fence scope ---

    @Test
    void fenceScopeKeyEmbedsLivestockFenceAndScene() {
        AlertSuppressionScope scope = AlertSuppressionScope.fence(7L, 9L, "zone.base");

        assertThat(scope.getScopeKey()).isEqualTo("FENCE|l7|f9|szone.base");
        assertThat(scope.getScene()).isEqualTo("zone.base");
    }

    @Test
    void fenceScopeKeysDifferByScene() {
        String base = AlertSuppressionScope.fence(7L, 9L, "zone.base").getScopeKey();
        String legacy = AlertSuppressionScope.fence(7L, 9L, "alert.fence.breach").getScopeKey();

        assertThat(base).isNotEqualTo(legacy);
    }

    @Test
    void fenceSceneKeyAtMaxLengthIsAccepted() {
        String scene100 = "s".repeat(100);

        assertThat(AlertSuppressionScope.fence(1L, 2L, scene100).getScene()).hasSize(100);
    }

    // --- Phase rank ---

    @Test
    void phaseRankFollowsFenceStateDeclarationOrder() {
        assertThat(AlertSuppressionScope.phaseRank(FenceState.SAFE)).isZero();
        assertThat(AlertSuppressionScope.phaseRank(FenceState.APPROACHING)).isEqualTo(1);
        assertThat(AlertSuppressionScope.phaseRank(FenceState.JUST_LEFT)).isEqualTo(2);
        assertThat(AlertSuppressionScope.phaseRank(FenceState.FAR)).isEqualTo(3);
    }

    @Test
    void phaseRankByNameMatchesEnumRank() {
        for (FenceState state : FenceState.values()) {
            assertThat(AlertSuppressionScope.phaseRank(state.name()))
                    .isEqualTo(AlertSuppressionScope.phaseRank(state));
        }
    }

    // --- Invalid input ---

    @Test
    void nullOrEmptyArgumentsAreRejected() {
        assertThatThrownBy(() -> AlertSuppressionScope.device(null, AlertType.DEVICE_OFFLINE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AlertSuppressionScope.device(0L, AlertType.DEVICE_OFFLINE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AlertSuppressionScope.device(42L, null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> AlertSuppressionScope.needsOnSite(null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> AlertSuppressionScope.fence(null, 9L, "s"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AlertSuppressionScope.fence(7L, null, "s"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AlertSuppressionScope.fence(7L, 9L, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AlertSuppressionScope.fence(7L, 9L, "  "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AlertSuppressionScope.fence(7L, 9L, "s".repeat(101)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nullOrUnknownPhaseNamesAreRejected() {
        assertThatThrownBy(() -> AlertSuppressionScope.phaseRank((FenceState) null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AlertSuppressionScope.phaseRank((String) null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AlertSuppressionScope.phaseRank("NOT_A_STATE"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
