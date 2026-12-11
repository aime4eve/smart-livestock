package com.smartlivestock.iot.application;

import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Keeps the cached {@code devices.runtime_status} snapshot aligned with the
 * newest ingest signal.
 * <p>
 * Background: the column used to be written only once, at activation, from the
 * platform {@code onlineStatus}. Telemetry ingestion stopped deriving it
 * locally (see {@code TelemetryIngestionService}), so the value froze: a live
 * device could keep showing "offline" and a silent device could keep showing
 * "online". {@code DeviceDto} only derives a value when the column is null, so
 * stored stale values always won.
 * <p>
 * This reconciler recomputes online/offline from the ingest-maintained markers
 * ({@code lastOnlineAt}, {@code lastTelemetrySyncedAt}) every cycle and writes
 * only when the value actually changes. It uses the same silence window as the
 * offline-alert scheduler, so the alert and the displayed status can never
 * disagree, and it covers every ingest channel (blade, ThingsBoard, DeviceHub,
 * HTTP) without depending on any upstream platform being reachable.
 * <p>
 * Runs on a dedicated executor instead of the shared {@code @Scheduled} pool:
 * that shared single-thread scheduler was observed dying silently in the field
 * (2026-09-30), freezing every task on it. The runnable also catches
 * {@code Throwable} so a failed cycle never cancels the schedule.
 */
@Slf4j
@Component
public class DeviceRuntimeStatusReconciler {

    private final DeviceRepository deviceRepository;
    private final long silenceHours;
    private final int batchSize;
    private final long pollIntervalMs;

    private ScheduledExecutorService executor;

    public DeviceRuntimeStatusReconciler(
            DeviceRepository deviceRepository,
            @Value("${alerts.device-offline.silence-hours:2}") long silenceHours,
            @Value("${devices.runtime-status.batch-size:500}") int batchSize,
            @Value("${devices.runtime-status.poll-ms:300000}") long pollIntervalMs) {
        this.deviceRepository = deviceRepository;
        this.silenceHours = silenceHours;
        this.batchSize = Math.max(1, batchSize);
        this.pollIntervalMs = pollIntervalMs;
    }

    @PostConstruct
    void start() {
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "device-runtime-status");
            thread.setDaemon(true);
            return thread;
        });
        // Initial delay equals the interval: no DB burst during application
        // startup, and the first correction lands one cycle after boot.
        executor.scheduleWithFixedDelay(this::reconcileQuietly,
                pollIntervalMs, pollIntervalMs, TimeUnit.MILLISECONDS);
        log.info("[DeviceRuntimeStatus] reconciler started (interval={}ms, silence={}h, batch={})",
                pollIntervalMs, silenceHours, batchSize);
    }

    @PreDestroy
    void stop() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    /**
     * One reconciliation pass over active devices. Public so tests and
     * ops tooling can trigger it without waiting for the schedule.
     *
     * @return scanned/changed counters for logging and tests
     */
    public Result reconcile() {
        Instant cutoff = Instant.now().minus(Duration.ofHours(silenceHours));
        int scanned = 0;
        int changed = 0;
        int wentOnline = 0;
        int wentOffline = 0;
        int offset = 0;
        while (true) {
            List<Device> devices = deviceRepository.findActivePaged(offset, batchSize);
            for (Device device : devices) {
                scanned++;
                String desired = isFresh(device, cutoff)
                        ? Device.RUNTIME_STATUS_ONLINE
                        : Device.RUNTIME_STATUS_OFFLINE;
                if (desired.equals(device.getRuntimeStatus())) {
                    continue;
                }
                device.setRuntimeStatus(desired);
                deviceRepository.updateRuntimeStatus(device.getId(), desired);
                changed++;
                if (Device.RUNTIME_STATUS_ONLINE.equals(desired)) {
                    wentOnline++;
                } else {
                    wentOffline++;
                }
            }
            if (devices.size() < batchSize) {
                break;
            }
            offset += batchSize;
        }
        if (changed > 0) {
            log.info("[DeviceRuntimeStatus] reconciled scanned={} changed={} online={} offline={} (silence={}h)",
                    scanned, changed, wentOnline, wentOffline, silenceHours);
        } else {
            log.debug("[DeviceRuntimeStatus] reconciled scanned={} changed=0", scanned);
        }
        return new Result(scanned, changed, wentOnline, wentOffline);
    }

    private void reconcileQuietly() {
        try {
            reconcile();
        } catch (Throwable t) {
            // scheduleWithFixedDelay cancels the task on the first thrown
            // exception - swallow and log so one bad cycle cannot kill the job.
            log.error("[DeviceRuntimeStatus] reconciliation pass failed - schedule kept alive", t);
        }
    }

    private boolean isFresh(Device device, Instant cutoff) {
        // Mirrors DeviceSignalPortImpl.lastSeenAt: the newest ingest marker
        // wins. Telemetry rows cannot be newer than lastOnlineAt for the live
        // channels (both are written in the same ingest transaction), so the
        // two device columns are enough and avoid one telemetry query per
        // device here.
        Instant lastSeen = Stream.of(device.getLastOnlineAt(), device.getLastTelemetrySyncedAt())
                .filter(Objects::nonNull)
                .max(Instant::compareTo)
                .orElse(null);
        return lastSeen != null && lastSeen.isAfter(cutoff);
    }

    /** Reconciliation counters: devices scanned, rows written, direction split. */
    public record Result(int scanned, int changed, int wentOnline, int wentOffline) {
    }
}
