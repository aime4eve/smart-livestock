package com.smartlivestock.ranch.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.signal.AlertCreatedEvent;
import org.springframework.context.ApplicationEventPublisher;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.application.signal.SignalEventType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Opens one idempotent DEVICE_OFFLINE ticket per installed active device after
 * the unified silence threshold, auto-resolves it when the device reports, and
 * ages stale rows in place (issue #126): silence beyond
 * {@code needs-attention-days} converts the ACTIVE row to NEEDS_ON_SITE
 * (platform-ops to-do), silence beyond {@code archive-days} archives it.
 * Aging only ever touches DEVICE_OFFLINE rows — the other device-level alert
 * types describe different failure modes with no "silence" semantics.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DeviceOfflineAlertScheduler {

    /**
     * Silence window shared with DeviceRuntimeStatusReconciler, so the alert
     * and the cached runtime status can never disagree on the threshold.
     */
    @Value("${alerts.device-offline.silence-hours:2}")
    private long silenceHours = 2;

    /** Silence beyond this many days flags the ticket for an on-site visit. */
    @Value("${alerts.device-offline.needs-attention-days:7}")
    private long needsAttentionDays = 7;

    /** Silence beyond this many days archives the ticket as pure history. */
    @Value("${alerts.device-offline.archive-days:30}")
    private long archiveDays = 30;

    private final DeviceSignalPort deviceSignalPort;
    private final ApplicationEventPublisher eventPublisher;
    private final AlertRepository alertRepository;
    private final ObjectMapper objectMapper;
    private final SignalRevisionService signalRevisionService;
    /** Injected (bean = Clock.systemUTC()); tests pass a fixed/mutable clock. */
    private final Clock clock;

    @Scheduled(fixedDelayString = "${alerts.device-offline.poll-ms:600000}")
    @Transactional
    public void reconcile() {
        try {
            int opened = 0;
            int resolved = 0;
            int aged = 0;
            for (DeviceSignalPort.DeviceSignal signal : deviceSignalPort.findInstalledDeviceSignals()) {
                // Open rows = ACTIVE tickets plus NEEDS_ON_SITE to-dos; only
                // rows in these two states keep a device "unresolved". Without
                // the NEEDS_ON_SITE arm the next pass would open a duplicate
                // ACTIVE ticket next to the aged to-do row.
                List<Alert> openRows = alertRepository.findByDeviceIdAndTypeAndStatusIn(
                        signal.deviceId(), AlertType.DEVICE_OFFLINE,
                        List.of(AlertStatus.ACTIVE, AlertStatus.NEEDS_ON_SITE));
                if (isOffline(signal)) {
                    if (openRows.isEmpty()) {
                        if (mayOpenNewTicket(signal)) {
                            open(signal);
                            opened++;
                        }
                    } else {
                        aged += ageOut(signal, openRows);
                    }
                } else {
                    // Recovery closes BOTH arms: the ACTIVE ticket and the
                    // NEEDS_ON_SITE to-do (review 2026-12-17 — a to-do left
                    // open after recovery would hang until the 30d archive
                    // and suppress the next episode's ticket).
                    for (Alert alert : openRows) {
                        alert.autoResolve();
                        alertRepository.save(alert);
                        signalRevisionService.bumpStatus(alert.getFarmId(), java.util.List.of(
                                new SignalRevisionService.SignalEvent(
                                        SignalEventType.ALERT_CHANGED, "ALERT", alert.getId()),
                                new SignalRevisionService.SignalEvent(
                                        SignalEventType.DEVICE_SIGNAL_CHANGED,
                                        "DEVICE", signal.deviceId())
                        ));
                        resolved++;
                    }
                }
            }
            if (opened > 0 || resolved > 0 || aged > 0) {
                log.info("Device offline reconciliation: opened={}, resolved={}, aged={}",
                        opened, resolved, aged);
            }
        } catch (Exception e) {
            log.warn("Device offline reconciliation failed: {}", e.getMessage());
        }
    }

    /**
     * Episode boundary (#126 review): a new ticket may open only when the
     * device has no DEVICE_OFFLINE row at all (first episode), or when it
     * reported after the newest row was created (previous episode ended —
     * the recovery auto-resolve stamped it). Without this, an archived
     * episode would re-open on every scan: open → age to ARCHIVED → open…,
     * each open firing a push (AlertCreatedEvent). A null lastSeenAt never
     * counts as "reported after", so never-seen devices cannot loop either.
     * A legacy row without createdAt (should not happen — DB default) is
     * treated as an unknown boundary: opening is the safe direction
     * (a duplicate ticket beats a silently-missed outage).
     */
    private boolean mayOpenNewTicket(DeviceSignalPort.DeviceSignal signal) {
        var latest = alertRepository.findLatestByDeviceIdAndType(
                signal.deviceId(), AlertType.DEVICE_OFFLINE);
        if (latest.isEmpty()) {
            return true;
        }
        Instant previousCreatedAt = latest.get().getCreatedAt();
        if (previousCreatedAt == null) {
            return true;
        }
        return signal.lastSeenAt() != null
                && signal.lastSeenAt().isAfter(previousCreatedAt);
    }

    private boolean isOffline(DeviceSignalPort.DeviceSignal signal) {
        return signal.lastSeenAt() == null
                || signal.lastSeenAt().isBefore(clock.instant().minus(Duration.ofHours(silenceHours)));
    }

    /**
     * In-place aging of DEVICE_OFFLINE rows (issue #126). Silence is measured
     * from the device's lastSeenAt — not from row creation — so the
     * transitions stay idempotent across repeated scans. Rows with a null
     * lastSeenAt never report and have no silence anchor: aging skips them
     * (the open ticket already flags the device as problematic).
     *
     * @return how many rows were transitioned
     */
    private int ageOut(DeviceSignalPort.DeviceSignal signal, List<Alert> openRows) {
        if (signal.lastSeenAt() == null) {
            return 0;
        }
        Duration silence = Duration.between(signal.lastSeenAt(), clock.instant());
        boolean archiveDue = silence.compareTo(Duration.ofDays(archiveDays)) >= 0;
        boolean needsAttentionDue = silence.compareTo(Duration.ofDays(needsAttentionDays)) >= 0;
        if (!archiveDue && !needsAttentionDue) {
            return 0;
        }
        String reason = DeviceAlertLifecycleService.RESOLVED_OFFLINE_AGING;
        Instant at = clock.instant();
        int aged = 0;
        for (Alert alert : openRows) {
            if (archiveDue) {
                if (alert.getStatus() != AlertStatus.ACTIVE
                        && alert.getStatus() != AlertStatus.NEEDS_ON_SITE) {
                    continue;
                }
                alert.markArchived(reason, at);
            } else {
                if (alert.getStatus() != AlertStatus.ACTIVE) {
                    continue; // already a NEEDS_ON_SITE to-do — idempotent no-op
                }
                alert.markNeedsOnSite(reason, at);
            }
            alertRepository.save(alert);
            signalRevisionService.bumpStatus(
                    alert.getFarmId(), SignalEventType.ALERT_CHANGED, "ALERT", alert.getId());
            aged++;
        }
        if (aged > 0) {
            log.info("Device [{}] silent for {}d: aged {} DEVICE_OFFLINE row(s) as {}",
                    signal.deviceId(), silence.toDays(), aged,
                    archiveDue ? AlertStatus.ARCHIVED : AlertStatus.NEEDS_ON_SITE);
        }
        return aged;
    }

    private void open(DeviceSignalPort.DeviceSignal signal) {
        Alert alert = new Alert(signal.farmId(), signal.livestockId(), null, signal.deviceId(),
                AlertType.DEVICE_OFFLINE, Severity.WARNING, "Device offline: " + signal.deviceCode());
        alert.setMessageKey("alert.device.offline");
        alert.setSource("RULE");
        try {
            alert.setMessageArgs(objectMapper.writeValueAsString(List.of(signal.deviceCode())));
        } catch (Exception ignored) {
            alert.setMessageArgs("[]");
        }
        alertRepository.save(alert);
        eventPublisher.publishEvent(new AlertCreatedEvent(signal.farmId(), alert.getId()));
        signalRevisionService.bumpStatus(signal.farmId(), java.util.List.of(
                new SignalRevisionService.SignalEvent(
                        SignalEventType.ALERT_CHANGED, "ALERT", alert.getId()),
                new SignalRevisionService.SignalEvent(
                        SignalEventType.DEVICE_SIGNAL_CHANGED,
                        "DEVICE", signal.deviceId())
        ));
    }
}
