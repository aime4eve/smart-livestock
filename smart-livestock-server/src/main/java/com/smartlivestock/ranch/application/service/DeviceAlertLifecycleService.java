package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.application.signal.SignalEventType;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Closes the device-scoped alerts of a device that leaves the farm's monitored
 * set (GitLab issue #125). Unbinding or deleting a device used to leave its
 * LINK_QUALITY / DEVICE_OFFLINE / ... rows ACTIVE for good: every automatic
 * resolution of those rows depends on the device still reporting or still
 * being installed. Fence alerts describe the animal's last known position,
 * not the hardware, and are deliberately left alone here.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DeviceAlertLifecycleService {

    /** Alert types that describe the hardware, not the animal. */
    public static final List<AlertType> DEVICE_ALERT_TYPES = List.of(
            AlertType.DEVICE_OFFLINE,
            AlertType.LINK_QUALITY,
            AlertType.DEVICE_LOW_BATTERY,
            AlertType.DEVICE_TAMPER,
            AlertType.DEVICE_CLOCK_ABNORMAL);

    public static final String RESOLVED_DEVICE_UNBOUND = "DEVICE_UNBOUND";
    public static final String RESOLVED_DEVICE_DELETED = "DEVICE_DELETED";

    /**
     * Aging reason stamped by the offline scheduler when a DEVICE_OFFLINE
     * row converts to NEEDS_ON_SITE or ARCHIVED (issue #126).
     */
    public static final String RESOLVED_OFFLINE_AGING = "OFFLINE_AGING";

    private final AlertRepository alertRepository;
    private final SignalRevisionService signalRevisionService;

    /**
     * Resolves every ACTIVE device-scoped alert of the device with the given
     * reason and bumps the farm's alert revision per row. Idempotent.
     *
     * @return how many alerts were resolved
     */
    @Transactional
    public int resolveDeviceAlerts(Long deviceId, String resolvedType) {
        int resolved = 0;
        for (AlertType type : DEVICE_ALERT_TYPES) {
            for (Alert alert : alertRepository.findByDeviceIdAndTypeAndStatus(
                    deviceId, type, AlertStatus.ACTIVE)) {
                alert.autoResolve(resolvedType);
                Alert saved = alertRepository.save(alert);
                signalRevisionService.bumpStatus(
                        saved.getFarmId(), SignalEventType.ALERT_CHANGED, "ALERT", saved.getId());
                resolved++;
            }
        }
        if (resolved > 0) {
            log.info("Device [{}] left the monitored set: resolved {} alert(s) as {}",
                    deviceId, resolved, resolvedType);
        }
        return resolved;
    }
}
