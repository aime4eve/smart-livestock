package com.smartlivestock.ranch.domain.model;

import com.smartlivestock.shared.common.ApiException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.*;

class AlertTest {

    private Alert createActiveAlert() {
        return new Alert(
            1L, // farmId
            100L, // livestockId
            10L, // fenceId
            AlertType.FENCE_BREACH,
            Severity.WARNING,
            "Livestock has breached the fence boundary"
        );
    }

    @Test
    void shouldCreateActiveAlert() {
        Alert alert = createActiveAlert();

        assertThat(alert.getStatus()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(alert.getFarmId()).isEqualTo(1L);
        assertThat(alert.getLivestockId()).isEqualTo(100L);
        assertThat(alert.getFenceId()).isEqualTo(10L);
        assertThat(alert.getType()).isEqualTo(AlertType.FENCE_BREACH);
        assertThat(alert.getSeverity()).isEqualTo(Severity.WARNING);
        assertThat(alert.getMessage()).isEqualTo("Livestock has breached the fence boundary");
        assertThat(alert.getResolvedType()).isNull();
        assertThat(alert.getResolvedAt()).isNull();
    }

    @Test
    void shouldTransitionActiveToDismissed() {
        Alert alert = createActiveAlert();

        alert.dismiss(200L);

        assertThat(alert.getStatus()).isEqualTo(AlertStatus.DISMISSED);
        assertThat(alert.getResolvedType()).isEqualTo("MANUAL_DISMISS");
        assertThat(alert.getResolvedAt()).isNotNull();
        assertThat(alert.getHandledBy()).isEqualTo(200L); // legacy compat
    }

    @Test
    void shouldTransitionActiveToAutoResolved() {
        Alert alert = createActiveAlert();

        alert.autoResolve();

        assertThat(alert.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
        assertThat(alert.getResolvedType()).isEqualTo("AUTO");
        assertThat(alert.getResolvedAt()).isNotNull();
    }

    @Test
    void shouldAutoResolveBeIdempotent() {
        Alert alert = createActiveAlert();
        alert.autoResolve();

        // Second call should be no-op
        assertThatCode(() -> alert.autoResolve()).doesNotThrowAnyException();
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
    }

    @Test
    void shouldAutoResolveCloseNeedsOnSiteToDo() {
        // #126 review: a device that reports again has effectively handled
        // the NEEDS_ON_SITE to-do — autoResolve closes it (idempotent guard
        // extended to the aging state).
        Alert alert = createActiveAlert();
        alert.markNeedsOnSite("OFFLINE_AGING", AGING_AT);

        alert.autoResolve();

        assertThat(alert.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
        assertThat(alert.getResolvedType()).isEqualTo("AUTO");
        assertThat(alert.getResolvedAt()).isNotNull();
    }

    @Test
    void shouldRejectDismissOnDismissed() {
        Alert alert = createActiveAlert();
        alert.dismiss(200L);

        assertThatThrownBy(() -> alert.dismiss(300L))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("ACTIVE");
    }

    @Test
    void shouldRejectDismissOnAutoResolved() {
        Alert alert = createActiveAlert();
        alert.autoResolve();

        assertThatThrownBy(() -> alert.dismiss(300L))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("ACTIVE");
    }

    // ── Offline-aging transitions (issue #126) ──

    private static final Instant AGING_AT = Instant.parse("2026-12-17T08:00:00Z");

    @Test
    void shouldTransitionActiveToNeedsOnSite() {
        Alert alert = createActiveAlert();

        alert.markNeedsOnSite("OFFLINE_AGING", AGING_AT);

        assertThat(alert.getStatus()).isEqualTo(AlertStatus.NEEDS_ON_SITE);
        assertThat(alert.getResolvedType()).isEqualTo("OFFLINE_AGING");
        assertThat(alert.getResolvedAt()).isEqualTo(AGING_AT);
    }

    @Test
    void shouldTransitionNeedsOnSiteToArchived() {
        Alert alert = createActiveAlert();
        alert.markNeedsOnSite("OFFLINE_AGING", AGING_AT);

        Instant archivedAt = AGING_AT.plusSeconds(86400);
        alert.markArchived("OFFLINE_AGING", archivedAt);

        assertThat(alert.getStatus()).isEqualTo(AlertStatus.ARCHIVED);
        assertThat(alert.getResolvedType()).isEqualTo("OFFLINE_AGING");
        assertThat(alert.getResolvedAt()).isEqualTo(archivedAt);
    }

    @Test
    void shouldArchiveActiveRowDirectly() {
        Alert alert = createActiveAlert();

        alert.markArchived("OFFLINE_AGING", AGING_AT);

        assertThat(alert.getStatus()).isEqualTo(AlertStatus.ARCHIVED);
        assertThat(alert.getResolvedAt()).isEqualTo(AGING_AT);
    }

    @Test
    void shouldRejectNeedsOnSiteOnNonActive() {
        Alert dismissed = createActiveAlert();
        dismissed.dismiss(200L);
        assertThatThrownBy(() -> dismissed.markNeedsOnSite("OFFLINE_AGING", AGING_AT))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("ACTIVE");

        Alert archived = createActiveAlert();
        archived.markArchived("OFFLINE_AGING", AGING_AT);
        assertThatThrownBy(() -> archived.markNeedsOnSite("OFFLINE_AGING", AGING_AT))
            .isInstanceOf(ApiException.class);
    }

    @Test
    void shouldRejectArchiveOnResolvedOrDismissed() {
        Alert dismissed = createActiveAlert();
        dismissed.dismiss(200L);
        assertThatThrownBy(() -> dismissed.markArchived("OFFLINE_AGING", AGING_AT))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("NEEDS_ON_SITE");

        Alert autoResolved = createActiveAlert();
        autoResolved.autoResolve("AUTO");
        assertThatThrownBy(() -> autoResolved.markArchived("OFFLINE_AGING", AGING_AT))
            .isInstanceOf(ApiException.class);
    }

    @Test
    void shouldKeepArchivedRowFrozen() {
        Alert archived = createActiveAlert();
        archived.markArchived("OFFLINE_AGING", AGING_AT);

        assertThatThrownBy(() -> archived.markArchived("OFFLINE_AGING", AGING_AT.plusSeconds(60)))
            .isInstanceOf(ApiException.class);
        assertThat(archived.getResolvedAt()).isEqualTo(AGING_AT);
    }

    // ── Ranch confirmation of NEEDS_ON_SITE (dismiss = confirm, spec §2.2) ──

    @Test
    void shouldConfirmNeedsOnSiteWithoutChangingStatus() {
        Alert alert = createActiveAlert();
        alert.markNeedsOnSite("OFFLINE_AGING", AGING_AT);

        alert.confirmNeedsOnSite(200L);

        // Status stays NEEDS_ON_SITE so the platform device-alert view keeps it.
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.NEEDS_ON_SITE);
        assertThat(alert.getAcknowledgedBy()).isEqualTo(200L);
        assertThat(alert.getAcknowledgedAt()).isNotNull();
        // Aging stamp untouched.
        assertThat(alert.getResolvedType()).isEqualTo("OFFLINE_AGING");
        assertThat(alert.getResolvedAt()).isEqualTo(AGING_AT);
    }

    @Test
    void shouldRejectConfirmNeedsOnSiteOnActive() {
        Alert alert = createActiveAlert();

        assertThatThrownBy(() -> alert.confirmNeedsOnSite(200L))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("NEEDS_ON_SITE");
        assertThat(alert.getAcknowledgedBy()).isNull();
        assertThat(alert.getAcknowledgedAt()).isNull();
    }

    @Test
    void shouldRejectConfirmNeedsOnSiteOnDismissed() {
        Alert alert = createActiveAlert();
        alert.dismiss(200L);

        assertThatThrownBy(() -> alert.confirmNeedsOnSite(300L))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("NEEDS_ON_SITE");
    }

    // ── Direct-build factory for the offline escalation path ──

    @Test
    void shouldBuildNeedsOnSiteRowDirectlyWithoutActiveStop() {
        Alert alert = Alert.needsOnSite(
            1L, null, null, 20L,
            AlertType.DEVICE_OFFLINE,
            Severity.WARNING,
            "Device offline beyond needs-attention threshold",
            "OFFLINE_AGING", AGING_AT);

        // Born NEEDS_ON_SITE — never passed through ACTIVE.
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.NEEDS_ON_SITE);
        assertThat(alert.getFarmId()).isEqualTo(1L);
        assertThat(alert.getDeviceId()).isEqualTo(20L);
        assertThat(alert.getType()).isEqualTo(AlertType.DEVICE_OFFLINE);
        assertThat(alert.getSeverity()).isEqualTo(Severity.WARNING);
        assertThat(alert.getResolvedType()).isEqualTo("OFFLINE_AGING");
        assertThat(alert.getResolvedAt()).isEqualTo(AGING_AT);
        assertThat(alert.getAcknowledgedBy()).isNull();
    }
}
