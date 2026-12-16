package com.smartlivestock.ranch.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.Clock;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Issue #126: the scheduler's aging pass must be driven by an injected Clock
 * so tests advance time deterministically (no real-clock short windows).
 * Covers the 7d → NEEDS_ON_SITE and 30d → ARCHIVED conversions (both the
 * direct ACTIVE→ARCHIVED and NEEDS_ON_SITE→ARCHIVED paths), idempotence,
 * the DEVICE_OFFLINE-only scope and the #125 interplay (AUTO_RESOLVED
 * DEVICE_UNBOUND rows are never re-marked).
 */
@ExtendWith(MockitoExtension.class)
class DeviceOfflineAlertSchedulerTest {

    private static final Instant NOW = Instant.parse("2026-12-17T08:00:00Z");

    @Mock private DeviceSignalPort deviceSignalPort;
    @Mock private AlertRepository alertRepository;
    @Mock private com.smartlivestock.ranch.application.signal.SignalRevisionService signalRevisionService;

    /** Manually-advancing clock: lets a test move through the 7d/30d gates. */
    private static final class StepClock extends Clock {
        private Instant instant;
        StepClock(Instant start) { this.instant = start; }
        void advance(Duration d) { instant = instant.plus(d); }
        @Override public Instant instant() { return instant; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    private DeviceSignalPort.DeviceSignal signal(Instant lastSeen) {
        return new DeviceSignalPort.DeviceSignal(
                21L, 1L, 7L, "CAP-21", "offline", lastSeen);
    }

    private DeviceOfflineAlertScheduler scheduler(StepClock clock) {
        return new DeviceOfflineAlertScheduler(deviceSignalPort, event -> { }, alertRepository,
                new ObjectMapper(), signalRevisionService, clock);
    }

    private DeviceOfflineAlertScheduler schedulerAtSystemTime() {
        return new DeviceOfflineAlertScheduler(deviceSignalPort, event -> { }, alertRepository,
                new ObjectMapper(), signalRevisionService, Clock.systemUTC());
    }

    private Alert openRow(AlertStatus status) {
        return openRow(31L, status);
    }

    /** Distinct ids matter: {@link Entity#equals} is id-based. */
    private Alert openRow(long id, AlertStatus status) {
        Alert alert = new Alert(1L, 7L, null, 21L, AlertType.DEVICE_OFFLINE,
                Severity.WARNING, "offline");
        alert.setId(id);
        alert.setStatus(status);
        return alert;
    }

    private List<Alert> stubOpenRows(Alert... rows) {
        List<Alert> asList = List.of(rows);
        when(alertRepository.findByDeviceIdAndTypeAndStatusIn(
                eq(21L), eq(AlertType.DEVICE_OFFLINE), anyCollection()))
                .thenReturn(asList);
        return asList;
    }

    // ── Original open/resolve behaviors (Clock-system construction) ──

    @Test
    void opensOnlyOneActiveTicketWhenSilentOverThreshold() {
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(Instant.now().minusSeconds(60 * 180))));
        when(alertRepository.findByDeviceIdAndTypeAndStatusIn(
                eq(21L), eq(AlertType.DEVICE_OFFLINE), anyCollection()))
                .thenReturn(List.of());
        when(alertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        schedulerAtSystemTime().reconcile();

        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(AlertType.DEVICE_OFFLINE);
        assertThat(captor.getValue().getSeverity()).isEqualTo(Severity.WARNING);
        assertThat(captor.getValue().getFarmId()).isEqualTo(1L);
        assertThat(captor.getValue().getDeviceId()).isEqualTo(21L);
        verify(signalRevisionService).bumpStatus(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.argThat(events ->
                events.size() == 2
                        && events.get(0).eventType() == com.smartlivestock.ranch.application.signal.SignalEventType.ALERT_CHANGED
                        && events.get(1).eventType() == com.smartlivestock.ranch.application.signal.SignalEventType.DEVICE_SIGNAL_CHANGED
        ));
    }

    @Test
    void resolvesActiveTicketWhenDeviceReportsAgain() {
        DeviceSignalPort.DeviceSignal fresh = signal(Instant.now().minusSeconds(60));
        Alert active = openRow(AlertStatus.ACTIVE);
        when(deviceSignalPort.findInstalledDeviceSignals()).thenReturn(List.of(fresh));
        stubOpenRows(active);
        when(alertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        schedulerAtSystemTime().reconcile();

        verify(alertRepository).save(active);
        assertThat(active.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
        verify(signalRevisionService).bumpStatus(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.argThat(events ->
                events.size() == 2
                        && events.stream().anyMatch(event -> event.eventType()
                                == com.smartlivestock.ranch.application.signal.SignalEventType.DEVICE_SIGNAL_CHANGED)
        ));
    }

    @Test
    void doesNotDuplicateActiveTicket() {
        DeviceSignalPort.DeviceSignal stale = signal(Instant.now().minusSeconds(60 * 180));
        Alert active = openRow(AlertStatus.ACTIVE);
        when(deviceSignalPort.findInstalledDeviceSignals()).thenReturn(List.of(stale));
        stubOpenRows(active);

        schedulerAtSystemTime().reconcile();

        verify(alertRepository, never()).save(any());
    }

    // ── Issue #126 aging ──

    @Test
    void silenceBeyondNeedsAttentionDaysConvertsActiveRowToNeedsOnSite() {
        StepClock clock = new StepClock(NOW);
        // lastSeen 8 days ago: offline (>= 2h) and past the 7d attention gate.
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(8)))));
        Alert active = openRow(AlertStatus.ACTIVE);
        stubOpenRows(active);
        when(alertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        scheduler(clock).reconcile();

        verify(alertRepository).save(active);
        assertThat(active.getStatus()).isEqualTo(AlertStatus.NEEDS_ON_SITE);
        assertThat(active.getResolvedType())
                .isEqualTo(DeviceAlertLifecycleService.RESOLVED_OFFLINE_AGING);
        assertThat(active.getResolvedAt()).isEqualTo(NOW);
        verify(signalRevisionService).bumpStatus(
                eq(1L), eq(com.smartlivestock.ranch.application.signal.SignalEventType.ALERT_CHANGED),
                eq("ALERT"), eq(31L));
    }

    @Test
    void silenceBelowNeedsAttentionDaysLeavesRowsUntouched() {
        StepClock clock = new StepClock(NOW);
        // lastSeen 6 days ago: offline but not yet at the 7d gate.
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(6)))));
        Alert active = openRow(AlertStatus.ACTIVE);
        stubOpenRows(active);

        scheduler(clock).reconcile();

        verify(alertRepository, never()).save(any());
        assertThat(active.getStatus()).isEqualTo(AlertStatus.ACTIVE);
    }

    @Test
    void silenceBeyondArchiveDaysArchivesActiveRowDirectly() {
        StepClock clock = new StepClock(NOW);
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(31)))));
        Alert active = openRow(AlertStatus.ACTIVE);
        stubOpenRows(active);
        when(alertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        scheduler(clock).reconcile();

        verify(alertRepository).save(active);
        assertThat(active.getStatus()).isEqualTo(AlertStatus.ARCHIVED);
        assertThat(active.getResolvedType())
                .isEqualTo(DeviceAlertLifecycleService.RESOLVED_OFFLINE_AGING);
        assertThat(active.getResolvedAt()).isEqualTo(NOW);
    }

    @Test
    void needsOnSiteRowArchivesAfterArchiveDays() {
        StepClock clock = new StepClock(NOW);
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(30)))));
        Alert toDo = openRow(41L, AlertStatus.ACTIVE);
        toDo.markNeedsOnSite(DeviceAlertLifecycleService.RESOLVED_OFFLINE_AGING,
                NOW.minus(Duration.ofDays(20)));
        stubOpenRows(toDo);
        when(alertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        scheduler(clock).reconcile();

        verify(alertRepository).save(toDo);
        assertThat(toDo.getStatus()).isEqualTo(AlertStatus.ARCHIVED);
        // resolved_at refreshes to the archive moment, not the old conversion
        assertThat(toDo.getResolvedAt()).isEqualTo(NOW);
    }

    @Test
    void agingIsIdempotentAcrossRepeatedScans() {
        StepClock clock = new StepClock(NOW);
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(10)))));
        Alert active = openRow(AlertStatus.ACTIVE);
        stubOpenRows(active);
        when(alertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        scheduler(clock).reconcile();
        assertThat(active.getStatus()).isEqualTo(AlertStatus.NEEDS_ON_SITE);

        // Second scan, one day later (< archive gate): the NEEDS_ON_SITE row
        // is a no-op — no repeated conversion, no save.
        clock.advance(Duration.ofDays(1));
        scheduler(clock).reconcile();

        verify(alertRepository).save(active); // exactly once across both scans
        assertThat(active.getStatus()).isEqualTo(AlertStatus.NEEDS_ON_SITE);
    }

    @Test
    void agingTouchesOnlyDeviceOfflineRows() {
        StepClock clock = new StepClock(NOW);
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(31)))));
        Alert active = openRow(AlertStatus.ACTIVE);
        stubOpenRows(active);
        when(alertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        scheduler(clock).reconcile();

        // The open-row query itself is DEVICE_OFFLINE-scoped: LINK_QUALITY /
        // DEVICE_LOW_BATTERY / ... rows can never enter the aging pass.
        verify(alertRepository).findByDeviceIdAndTypeAndStatusIn(
                eq(21L), eq(AlertType.DEVICE_OFFLINE), anyCollection());
        verify(alertRepository, never()).findByDeviceIdAndTypeAndStatus(
                eq(21L), eq(AlertType.LINK_QUALITY), any(AlertStatus.class));
    }

    @Test
    void autoResolvedUnboundRowsAreNeverReAged() {
        StepClock clock = new StepClock(NOW);
        // #125 closed this row as DEVICE_UNBOUND / AUTO_RESOLVED; the device
        // row must not re-enter aging (defensive: it never appears in the
        // ACTIVE+NEEDS_ON_SITE query, and the guard skips it even if it did).
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(31)))));
        Alert unbound = openRow(41L, AlertStatus.AUTO_RESOLVED);
        unbound.setResolvedType(DeviceAlertLifecycleService.RESOLVED_DEVICE_UNBOUND);
        stubOpenRows(unbound);

        scheduler(clock).reconcile();

        verify(alertRepository, never()).save(any());
        assertThat(unbound.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
        assertThat(unbound.getResolvedType())
                .isEqualTo(DeviceAlertLifecycleService.RESOLVED_DEVICE_UNBOUND);
    }

    @Test
    void needsOnSiteRowAloneDoesNotTriggerDuplicateTicket() {
        StepClock clock = new StepClock(NOW);
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(10)))));
        // Only the aged to-do row remains open — the scheduler must not open
        // a second ACTIVE ticket next to it.
        Alert toDo = openRow(AlertStatus.NEEDS_ON_SITE);
        stubOpenRows(toDo);

        scheduler(clock).reconcile();

        // No new open (the only save would come from aging; 10d < 30d and the
        // row is already NEEDS_ON_SITE → no save at all).
        verify(alertRepository, never()).save(any());
        assertThat(toDo.getStatus()).isEqualTo(AlertStatus.NEEDS_ON_SITE);
    }

    @Test
    void needsOnSiteRowStaysWhenDeviceReportsAgain() {
        DeviceSignalPort.DeviceSignal fresh = signal(Instant.now().minusSeconds(60));
        Alert toDo = openRow(41L, AlertStatus.NEEDS_ON_SITE);
        Alert active = openRow(31L, AlertStatus.ACTIVE);
        when(deviceSignalPort.findInstalledDeviceSignals()).thenReturn(List.of(fresh));
        stubOpenRows(toDo, active);
        when(alertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        schedulerAtSystemTime().reconcile();

        // Only the ACTIVE row auto-resolves; the NEEDS_ON_SITE to-do stays
        // for platform ops (spec leaves its closure to archiving/handling).
        verify(alertRepository).save(active);
        verify(alertRepository, never()).save(eq(toDo));
        assertThat(active.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
        assertThat(toDo.getStatus()).isEqualTo(AlertStatus.NEEDS_ON_SITE);
    }

    @Test
    void nullLastSeenSkipsAging() {
        StepClock clock = new StepClock(NOW);
        // Never-reported device: no silence anchor, aging stays out of the way.
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(null)));
        Alert active = openRow(AlertStatus.ACTIVE);
        stubOpenRows(active);

        scheduler(clock).reconcile();

        verify(alertRepository, never()).save(any());
        assertThat(active.getStatus()).isEqualTo(AlertStatus.ACTIVE);
    }
}
