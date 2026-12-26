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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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
    /** Un-stubbed mock answers "not suppressed" — the legacy behaviour. */
    @Mock private AlertSuppressionService suppressionService;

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

    /** Records AlertCreatedEvent publications — the P0 loop is a push storm. */
    private final List<Object> published = new ArrayList<>();

    private DeviceOfflineAlertScheduler scheduler(StepClock clock) {
        published.clear();
        return new DeviceOfflineAlertScheduler(deviceSignalPort, published::add, alertRepository,
                new ObjectMapper(), signalRevisionService, clock, suppressionService);
    }

    private DeviceOfflineAlertScheduler schedulerAtSystemTime() {
        published.clear();
        return new DeviceOfflineAlertScheduler(deviceSignalPort, published::add, alertRepository,
                new ObjectMapper(), signalRevisionService, Clock.systemUTC(), suppressionService);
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

    private void stubLatestRow(Alert latest) {
        when(alertRepository.findLatestByDeviceIdAndType(21L, AlertType.DEVICE_OFFLINE))
                .thenReturn(Optional.ofNullable(latest));
    }

    // ── Original open/resolve behaviors (Clock-system construction) ──

    @Test
    void opensOnlyOneActiveTicketWhenSilentOverThreshold() {
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(Instant.now().minusSeconds(60 * 180))));
        when(alertRepository.findByDeviceIdAndTypeAndStatusIn(
                eq(21L), eq(AlertType.DEVICE_OFFLINE), anyCollection()))
                .thenReturn(List.of());
        stubLatestRow(null); // first episode: no prior DEVICE_OFFLINE row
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

    // ── recovery clears the silence (plan Task 4, spec §2.2) ─────────────

    @Test
    void recoveryClearsTheSuppressionEvenWhenNoRowIsOpen() {
        // A dismissed episode leaves no open row to resolve; the device
        // reporting again must still clear the suppression or the next
        // outage would stay silenced forever.
        DeviceSignalPort.DeviceSignal fresh = signal(Instant.now().minusSeconds(60));
        when(deviceSignalPort.findInstalledDeviceSignals()).thenReturn(List.of(fresh));
        stubOpenRows(); // no open row

        schedulerAtSystemTime().reconcile();

        verify(suppressionService).clearDeviceScopes(21L, AlertType.DEVICE_OFFLINE,
                AlertSuppressionService.REASON_DEVICE_RECOVERED);
        verify(alertRepository, never()).save(any());
    }

    @Test
    void recoveryClearsTheSuppressionAlongsideTheOpenRows() {
        DeviceSignalPort.DeviceSignal fresh = signal(Instant.now().minusSeconds(60));
        when(deviceSignalPort.findInstalledDeviceSignals()).thenReturn(List.of(fresh));
        Alert active = openRow(31L, AlertStatus.ACTIVE);
        Alert todo = openRow(32L, AlertStatus.NEEDS_ON_SITE);
        stubOpenRows(active, todo);
        when(alertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        schedulerAtSystemTime().reconcile();

        assertThat(active.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
        assertThat(todo.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
        verify(suppressionService).clearDeviceScopes(21L, AlertType.DEVICE_OFFLINE,
                AlertSuppressionService.REASON_DEVICE_RECOVERED);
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
    void needsOnSiteRowAlsoClosesWhenDeviceReportsAgain() {
        DeviceSignalPort.DeviceSignal fresh = signal(Instant.now().minusSeconds(60));
        Alert toDo = openRow(41L, AlertStatus.NEEDS_ON_SITE);
        Alert active = openRow(31L, AlertStatus.ACTIVE);
        when(deviceSignalPort.findInstalledDeviceSignals()).thenReturn(List.of(fresh));
        stubOpenRows(toDo, active);
        when(alertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        schedulerAtSystemTime().reconcile();

        // Review 2026-12-17: recovery closes both arms — an open NEEDS_ON_SITE
        // to-do must not hang until the 30d archive nor suppress the next
        // episode's ticket.
        verify(alertRepository).save(active);
        verify(alertRepository).save(toDo);
        assertThat(active.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
        assertThat(toDo.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
    }

    // ── Episode boundary (P0 review): no open→archive→re-open loop ──

    @Test
    void archivedEpisodeWithStillSilentDeviceDoesNotReopen() {
        StepClock clock = new StepClock(NOW);
        // Previous episode fully aged out (openRows query is empty), device
        // has NOT reported since that ticket was created — re-opening here
        // would loop open → archive → open with a push per cycle.
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(31)))));
        stubOpenRows();
        Alert archived = openRow(51L, AlertStatus.ACTIVE);
        archived.markArchived(DeviceAlertLifecycleService.RESOLVED_OFFLINE_AGING,
                NOW.minus(Duration.ofDays(1)));
        // The ticket was opened while the device was ALREADY silent, so its
        // createdAt is AFTER lastSeen — the episode has not ended and no new
        // ticket may open.
        archived.setCreatedAt(NOW.minus(Duration.ofDays(20)));
        stubLatestRow(archived);

        scheduler(clock).reconcile();

        verify(alertRepository, never()).save(any());
        assertThat(published).isEmpty();
    }

    @Test
    void reportedSinceLatestTicketAllowsNewEpisodeTicket() {
        StepClock clock = new StepClock(NOW);
        // Device recovered (old ticket AUTO_RESOLVED at its createdAt T-10d),
        // then went silent again — lastSeen (T-3d) is after that ticket's
        // creation, so this is a genuinely new episode and a ticket must open.
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(3)))));
        stubOpenRows();
        Alert previous = openRow(51L, AlertStatus.AUTO_RESOLVED);
        previous.setCreatedAt(NOW.minus(Duration.ofDays(10)));
        stubLatestRow(previous);
        when(alertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        scheduler(clock).reconcile();

        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isNull(); // brand-new ticket, not the old row
        assertThat(captor.getValue().getType()).isEqualTo(AlertType.DEVICE_OFFLINE);
        assertThat(published).hasSize(1); // one AlertCreatedEvent for one new ticket
    }

    @Test
    void neverSeenDeviceWithoutRowsOpensExactlyOnce() {
        StepClock clock = new StepClock(NOW);
        // lastSeen null and no prior row: first ticket opens...
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(null)));
        stubOpenRows();
        stubLatestRow(null);
        when(alertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        DeviceOfflineAlertScheduler sched = scheduler(clock); // clears the event log once
        sched.reconcile();

        verify(alertRepository).save(any());
        // ...and a second scan (row persisted with a real createdAt, still no
        // lastSeen → the "reported after" arm can never fire) must not open
        // another one.
        stubOpenRows();
        Alert persisted = openRow(51L, AlertStatus.ACTIVE);
        persisted.setCreatedAt(NOW.minusSeconds(60));
        stubLatestRow(persisted);
        sched.reconcile();

        verify(alertRepository).save(any()); // still exactly once
        assertThat(published).hasSize(1);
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

    // ── Dismiss = silence + escalation (plan Task 3, spec §2.2 Q4) ──

    @Test
    void silencedOfflineAlertDoesNotReopen() {
        StepClock clock = new StepClock(NOW);
        // The ranch dismissed the ACTIVE ticket: open rows are empty and the
        // DEVICE_OFFLINE scope is suppressed. The same episode must not
        // re-open — and nothing escalates yet (offline only 1 day).
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(1)))));
        stubOpenRows();
        stubLatestRow(null); // episode boundary would allow a ticket...
        when(suppressionService.shouldSuppressDeviceAlert(
                1L, 21L, AlertType.DEVICE_OFFLINE)).thenReturn(true); // ...but silence says no

        scheduler(clock).reconcile();

        verify(alertRepository, never()).save(any());
        assertThat(published).isEmpty();
        // The needs-on-site scope is a different scope: never even consulted
        // below the escalation gate.
        verify(suppressionService, never()).shouldSuppressNeedsOnSite(any(), any());
    }

    @Test
    void suppressedActiveTicketStillEscalatesAfterSevenDays() {
        StepClock clock = new StepClock(NOW);
        // The dismissed ACTIVE ticket stays closed (scope silenced), but the
        // device has been offline 8 days: the escalation must fire anyway and
        // create a row born NEEDS_ON_SITE — without a creation push.
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(8)))));
        stubOpenRows();
        stubLatestRow(null);
        when(suppressionService.shouldSuppressDeviceAlert(
                1L, 21L, AlertType.DEVICE_OFFLINE)).thenReturn(true);
        when(suppressionService.shouldSuppressNeedsOnSite(1L, 21L)).thenReturn(false);
        when(alertRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        scheduler(clock).reconcile();

        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(captor.capture());
        Alert escalated = captor.getValue();
        assertThat(escalated.getStatus()).isEqualTo(AlertStatus.NEEDS_ON_SITE);
        assertThat(escalated.getType()).isEqualTo(AlertType.DEVICE_OFFLINE);
        assertThat(escalated.getResolvedType())
                .isEqualTo(DeviceAlertLifecycleService.RESOLVED_OFFLINE_AGING);
        assertThat(escalated.getResolvedAt()).isEqualTo(NOW);
        assertThat(escalated.getSeverity()).isEqualTo(Severity.WARNING);
        assertThat(escalated.getMessageKey()).isEqualTo("alert.device.offline");
        assertThat(escalated.getSource()).isEqualTo("RULE");
        assertThat(escalated.getFarmId()).isEqualTo(1L);
        assertThat(escalated.getLivestockId()).isEqualTo(7L);
        assertThat(escalated.getFenceId()).isNull();
        assertThat(escalated.getDeviceId()).isEqualTo(21L);
        // Aging-path parity: signal revision only, no AlertCreatedEvent push.
        assertThat(published).isEmpty();
        verify(signalRevisionService).bumpStatus(eq(1L),
                eq(com.smartlivestock.ranch.application.signal.SignalEventType.ALERT_CHANGED),
                eq("ALERT"), any());
    }

    @Test
    void escalationHasAHardStopAtTheArchiveGate() {
        StepClock clock = new StepClock(NOW);
        // 31 days offline, previous row archived, DEVICE_OFFLINE scope still
        // silenced: the escalation branch runs but the archive gate must stop
        // it — otherwise every scan would rebuild an acknowledged to-do.
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(31)))));
        stubOpenRows();
        stubLatestRow(null);
        when(suppressionService.shouldSuppressDeviceAlert(
                1L, 21L, AlertType.DEVICE_OFFLINE)).thenReturn(true);

        scheduler(clock).reconcile();

        verify(alertRepository, never()).save(any());
        verify(suppressionService, never()).shouldSuppressNeedsOnSite(any(), any());
        assertThat(published).isEmpty();
    }

    @Test
    void needsOnSiteScopeSilenceBlocksTheEscalation() {
        StepClock clock = new StepClock(NOW);
        // The ranch acknowledged (dismissed) the NEEDS_ON_SITE to-do itself:
        // the 8-day escalation is held back by that separate scope.
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(8)))));
        stubOpenRows();
        Alert previous = openRow(51L, AlertStatus.ACTIVE);
        previous.setCreatedAt(NOW.minus(Duration.ofDays(1))); // lastSeen older → no new episode
        stubLatestRow(previous);
        when(suppressionService.shouldSuppressNeedsOnSite(1L, 21L)).thenReturn(true);

        scheduler(clock).reconcile();

        verify(alertRepository, never()).save(any());
        assertThat(published).isEmpty();
    }

    @Test
    void nullLastSeenNeverEscalates() {
        StepClock clock = new StepClock(NOW);
        // No lastSeenAt: no anchor to measure the offline duration from, so
        // the escalation branch must stay out of the way.
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(null)));
        stubOpenRows();
        Alert persisted = openRow(51L, AlertStatus.ACTIVE);
        persisted.setCreatedAt(NOW.minusSeconds(60)); // lastSeen null → no new episode
        stubLatestRow(persisted);

        scheduler(clock).reconcile();

        verify(alertRepository, never()).save(any());
        verify(suppressionService, never()).shouldSuppressNeedsOnSite(any(), any());
        assertThat(published).isEmpty();
    }

    @Test
    void rowsDismissedBeforeSuppressionExistedStillEscalate() {
        StepClock clock = new StepClock(NOW);
        // Pre-feature DISMISSED row (no suppression record): the escalation
        // branch does not depend on a suppression existing — the device has
        // been offline 8 days, so the to-do row is born anyway.
        when(deviceSignalPort.findInstalledDeviceSignals())
                .thenReturn(List.of(signal(NOW.minus(Duration.ofDays(8)))));
        stubOpenRows();
        Alert dismissed = openRow(51L, AlertStatus.ACTIVE);
        dismissed.setStatus(AlertStatus.DISMISSED);
        dismissed.setCreatedAt(NOW.minus(Duration.ofDays(1))); // lastSeen older → no new episode
        stubLatestRow(dismissed);
        when(alertRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        scheduler(clock).reconcile();

        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(AlertStatus.NEEDS_ON_SITE);
        assertThat(captor.getValue().getResolvedType())
                .isEqualTo(DeviceAlertLifecycleService.RESOLVED_OFFLINE_AGING);
        assertThat(published).isEmpty();
    }
}
