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

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Opens one idempotent DEVICE_OFFLINE ticket per installed active device after
 * the unified silence threshold, and auto-resolves it when the device reports.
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

    private final DeviceSignalPort deviceSignalPort;
    private final ApplicationEventPublisher eventPublisher;
    private final AlertRepository alertRepository;
    private final ObjectMapper objectMapper;
    private final SignalRevisionService signalRevisionService;

    @Scheduled(fixedDelayString = "${alerts.device-offline.poll-ms:600000}")
    @Transactional
    public void reconcile() {
        try {
            int opened = 0;
            int resolved = 0;
            for (DeviceSignalPort.DeviceSignal signal : deviceSignalPort.findInstalledDeviceSignals()) {
                List<Alert> active = alertRepository.findByDeviceIdAndTypeAndStatus(
                        signal.deviceId(), AlertType.DEVICE_OFFLINE, AlertStatus.ACTIVE);
                if (isOffline(signal)) {
                    if (active.isEmpty()) {
                        open(signal);
                        opened++;
                    }
                } else {
                    for (Alert alert : active) {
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
            if (opened > 0 || resolved > 0) {
                log.info("Device offline reconciliation: opened={}, resolved={}", opened, resolved);
            }
        } catch (Exception e) {
            log.warn("Device offline reconciliation failed: {}", e.getMessage());
        }
    }

    private boolean isOffline(DeviceSignalPort.DeviceSignal signal) {
        return signal.lastSeenAt() == null
                || signal.lastSeenAt().isBefore(Instant.now().minus(Duration.ofHours(silenceHours)));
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
