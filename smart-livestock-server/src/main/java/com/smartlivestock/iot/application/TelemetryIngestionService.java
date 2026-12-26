package com.smartlivestock.iot.application;

import com.smartlivestock.iot.domain.event.TelemetryReceivedEvent;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceStatus;
import com.smartlivestock.iot.domain.model.DeviceTelemetryLog;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.model.GpsIngestionTask;
import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.model.TelemetrySource;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.shared.domain.LivestockSpecies;
import com.smartlivestock.iot.domain.port.dto.LivestockInfo;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.DeviceTelemetryLogRepository;
import com.smartlivestock.iot.domain.repository.GpsIngestionTaskRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.iot.domain.service.GpsDistanceDerivationService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.application.service.AlertSuppressionService;
import com.smartlivestock.ranch.application.service.DeviceAlertLifecycleService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.application.signal.SignalEventType;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import com.smartlivestock.ranch.application.signal.AlertCreatedEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Unified telemetry ingestion service (Phase 3 upgrade — 分流+透传 mode).
 * <p>
 * All data sources (agentic-middle-platform polling / datagen synthesis / HTTP push)
 * go through a single ingest() method that:
 * <ol>
 *   <li>Updates device runtime status snapshot (devices table)</li>
 *   <li>Writes device operational timeseries (device_telemetry_logs)</li>
 *   <li>Enqueues GPS writes for TRACKER devices (durable outbox)</li>
 *   <li>Detects device alerts (tamper / low battery) for live platform sources</li>
 *   <li>Publishes TelemetryReceivedEvent for cross-context consumption</li>
 *   <li>Advances sync cursor — only for AGENTIC_PLATFORM source</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TelemetryIngestionService {

    private final DeviceRepository deviceRepository;
    private final DeviceTelemetryLogRepository deviceTelemetryLogRepository;
    private final InstallationRepository installationRepository;
    private final RanchQueryPort ranchQueryPort;
    private final GpsIngestionTaskRepository gpsIngestionTaskRepository;
    private final AlertRepository alertRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final GpsDistanceDerivationService gpsDistanceDerivationService;
    private final GpsDataGovernanceService gpsDataGovernanceService;
    private final DeviceLinkQualityService deviceLinkQualityService;
    private final ObjectMapper objectMapper;
    private final SignalRevisionService signalRevisionService;
    private final TelemetryDedupApplicationService telemetryDedupService;
    private final DeviceClockDefenseService deviceClockDefenseService;
    /** Dismiss = silence (spec §2.2): gates tamper / battery / clock re-raises. */
    private final AlertSuppressionService suppressionService;

    /** Outcome of a dedup-gated ingest (NIX-370). */
    public enum DedupIngestOutcome { INGESTED, DUPLICATE }

    // ── Task 4 (spec §2.3): recovery thresholds ──────────────────────────

    /**
     * Battery recovery threshold. Creation stays at &lt;20; the 20–25 band is
     * deliberate hysteresis where nothing happens.
     */
    static final int BATTERY_RECOVERY_THRESHOLD = 25;

    /** Consecutive clear (tamper) / normal (clock) frames that fire a recovery. */
    static final int RECOVERY_FRAME_THRESHOLD = 3;

    /**
     * Task 4: per-device consecutive tamper-clear (0) frame counter, same
     * in-memory approach as the clock defense counters — a restart merely
     * re-counts, it can never falsely recover.
     */
    private final Map<Long, Integer> tamperClearStreaks = new ConcurrentHashMap<>();

    /**
     * Dedup-gated ingest for the THINGSBOARD REST channel (NIX-370, parking
     * TelemetryDedupApplicationService pattern): arbitrate the observation in
     * telemetry_ingestion_dedup first; only CANONICAL observations reach
     * ingest(). The upstream write path re-sends one physical frame as two
     * data points ~134ms apart, so exact-ts idempotency alone lets the second
     * point through as a duplicated business row.
     * <p>
     * One transaction on purpose: an ingest failure rolls the arbitration
     * back with it, so the frame is retried whole on the next poll — no lost
     * frames, no wedged cursor, no orphaned canonical rows.
     */
    @Transactional
    public DedupIngestOutcome ingestWithDedup(
            TelemetryDedupApplicationService.Observation observation,
            Map<String, Object> readings, Instant recordedAt) {
        TelemetryDedupApplicationService.Result result = telemetryDedupService.register(observation);
        if (result != TelemetryDedupApplicationService.Result.CANONICAL) {
            log.debug("Duplicate observation for device [{}] ts={} ({}), ingest skipped",
                    observation.deviceId(), recordedAt, result);
            return DedupIngestOutcome.DUPLICATE;
        }
        ingest(observation.deviceId(), readings, recordedAt, TelemetrySource.THINGSBOARD);
        return DedupIngestOutcome.INGESTED;
    }

    /**
     * Ingest telemetry data from any source (Phase 3 unified entry point).
     *
     * @param deviceId   the device reporting telemetry
     * @param readings   map of sensor readings using standard keys (see spec §6.2)
     * @param recordedAt timestamp of the reading
     * @param source     telemetry data source
     */
    @Transactional
    public void ingest(Long deviceId, Map<String, Object> readings,
                       Instant recordedAt, TelemetrySource source) {        Instant effectiveRecordedAt = recordedAt != null ? recordedAt : Instant.now();
        readings = new HashMap<>(readings);

        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "设备不存在: " + deviceId));

        if (device.getStatus() != DeviceStatus.ACTIVE) {
            throw new ApiException(ErrorCode.STATE_CONFLICT,
                    "设备未激活: " + device.getStatus());
        }

        // The partitioned table enforces one frame per (device, report_time).
        // Rejecting early keeps restart/backfill retries from reprocessing the
        // same frame into health, GPS, alerts, or signal events.
        if (deviceTelemetryLogRepository.existsByDeviceIdAndReportTime(
                deviceId, effectiveRecordedAt)) {
            log.debug("Skipping duplicate telemetry for device [{}] at {}", deviceId, effectiveRecordedAt);
            return;
        }

        // Resolve installation + farm context
        Long livestockId = null;
        Long farmId = null;
        // Speed ceiling for the segment distance follows the installed animal's species.
        LivestockSpecies species = LivestockSpecies.CATTLE;
        Installation installation = installationRepository.findActiveByDeviceId(deviceId).orElse(null);
        if (installation != null) {
            livestockId = installation.getLivestockId();
            LivestockInfo livestock = ranchQueryPort.findLivestockById(livestockId).orElse(null);
            if (livestock != null) {
                farmId = livestock.farmId();
                species = LivestockSpecies.fromCode(livestock.species());
            }
        }

        // Issue #121: a frame stamped more than 5 minutes into the future is a
        // device clock defect, not data. Reject it before any write path: no
        // gps_logs, no credible-position projection, no telemetry row. Stale
        // (out-of-order) frames keep their existing skip semantics elsewhere.
        if (deviceClockDefenseService.isFutureStamped(effectiveRecordedAt)) {
            long windowCount = deviceClockDefenseService.recordRejection(deviceId);
            long cumulative = deviceClockDefenseService.cumulativeRejections(deviceId);
            log.warn("Rejected future-stamped telemetry for device [{}]: recordedAt={} "
                            + "is beyond +{}min tolerance (window={}, cumulative={})",
                    deviceId, effectiveRecordedAt,
                    DeviceClockDefenseService.FUTURE_TOLERANCE.toMinutes(),
                    windowCount, cumulative);
            if (windowCount >= DeviceClockDefenseService.ALERT_THRESHOLD && farmId != null) {
                createDeviceAlertIfNotExists(device, farmId, AlertType.DEVICE_CLOCK_ABNORMAL,
                        Severity.WARNING,
                        "设备时钟异常: " + device.getDeviceCode() + " 近5分钟拒收 " + windowCount + " 条未来时间戳数据",
                        "alert.device.clockAbnormal",
                        List.of(device.getDeviceCode(), windowCount));
            }
            return;
        }

        // Task 4 (spec §2.3): recovery inputs for the two live sources only.
        // previousBattery is the device entity's PERSISTED battery — it must
        // be read before updateDeviceRuntimeStatus overwrites it with this
        // frame's value, so the "<25 → >=25" jump-frame check works with no
        // extra query and still works after a service restart (the old value
        // lives in the DB). The clock streak counts normal-stamped frames;
        // recordRejection above already reset it for rejected frames.
        Integer previousBattery = device.getBatteryLevel();
        boolean liveSource = source == TelemetrySource.AGENTIC_PLATFORM
                || source == TelemetrySource.THINGSBOARD;
        int consecutiveNormalFrames = 0;
        if (liveSource) {
            consecutiveNormalFrames = deviceClockDefenseService.recordNormalFrame(deviceId);
        }

        // 0. Data governance (NIX-220): flag invalid frames. Raw rows are still
        // persisted unchanged; geometric consumers must skip coord-flagged frames.
        gpsDataGovernanceService.evaluateAndFlag(
                device.getDeviceType(), source, device.getId(), readings, effectiveRecordedAt);

        // 1. Update device runtime status snapshot.
        // MANUAL_IMPORT backfills historical rows: it must not rewrite the
        // device's live snapshot (battery/rssi/lastOnlineAt) with stale values.
        if (source != TelemetrySource.MANUAL_IMPORT) {
            updateDeviceRuntimeStatus(device, readings);
            deviceRepository.save(device);
        }

       // 2. Derive segment distance before the current GPS fix becomes the latest row.
       deriveGpsDistance(device, readings, effectiveRecordedAt, species, source);

        // 3. Convert cumulative counters before the current row becomes the
        // previous baseline for these queries.
        computeStepDelta(device, readings, effectiveRecordedAt);
        computeGastricMotilityDelta(device, readings, effectiveRecordedAt, source);

        // 4. Write device operational timeseries
        logDeviceTelemetry(device, readings, effectiveRecordedAt, source);

        // 5. Enqueue GPS for GPS-capable devices; gps_logs is written by the outbox worker.
        enqueueGps(device, readings, effectiveRecordedAt, source);

        // 6. Keep device alerts aligned for the two live platform channels.
        if (liveSource) {
            // Task 4: recovery auto-resolve runs before the creation checks —
            // a recovering frame must clear suppressions before anything can
            // consult them again (package-visible for the replay test).
            evaluateDeviceAlertRecovery(device, farmId, previousBattery, readings,
                    consecutiveNormalFrames);
            detectDeviceAlerts(device, farmId, readings);
            // F3 link quality tiering against the receiving gateway (NIX-219).
            Object gatewayId = readings.get("gatewayId");
            deviceLinkQualityService.evaluate(device, farmId,
                    gatewayId != null ? gatewayId.toString() : null);
        }

        // 7. Publish telemetry event for cross-context consumption
        TelemetryReceivedEvent event = new TelemetryReceivedEvent(
                device.getId(), livestockId, farmId,
                device.getDeviceType(), readings, effectiveRecordedAt,
                source != null ? source.name() : "UNKNOWN");
        eventPublisher.publishEvent(event);

        // 8. Advance lastTelemetrySyncedAt to the ingested reportTime (not
        // Instant.now()). The cursor and reportTime must share the same time
        // basis so the > cursor filter in syncDevice() correctly skips
        // already-processed records. Using Instant.now() here created an
        // 8-hour gap when the platform reportTime is a local (UTC+8) value
        // stored as UTC, causing every dispatch to re-ingest the same
        // records.
        // THINGSBOARD also stamps reportTime (issue #30): the field doubles
        // as the device's "last data report time" surfaced to the app, and TB
        // devices otherwise leave it permanently empty. TB devices never go
        // through AgenticPlatformTelemetrySyncJob, so the cursor consumers
        // are unaffected.
        if (source == TelemetrySource.AGENTIC_PLATFORM
                || source == TelemetrySource.THINGSBOARD) {
            device.setLastTelemetrySyncedAt(effectiveRecordedAt);
            deviceRepository.save(device);
        }

        log.debug("Ingested telemetry for device [{}], source [{}], type [{}]",
                deviceId, source, device.getDeviceType());
    }

    /**
     * Backward-compatible ingest without source (defaults to HTTP).
     */
    @Transactional
    public void ingest(Long deviceId, Map<String, Object> readings, Instant recordedAt) {
        ingest(deviceId, readings, recordedAt, TelemetrySource.HTTP);
    }

   // --- Splitter methods ---

    /**
     * Compute stepNumber delta: platform reports cumulative value, activity_logs needs per-cycle increment.
     * Injects result as "stepCount" into readings for downstream HealthApplicationService consumption.
     * Three cases: first report (skip), normal delta (inject), regression/reset (discard).
     */
    private void computeStepDelta(Device device, Map<String, Object> readings, Instant recordedAt) {
        Integer currentStep = getInteger(readings, "stepNumber");
        if (currentStep == null) return;

        Integer lastStep = deviceTelemetryLogRepository
                .findLatestStepNumberByDeviceIdAndReportTimeBefore(device.getId(), recordedAt)
                .map(DeviceTelemetryLog::getStepNumber)
                .orElse(null);

        if (lastStep == null) {
            // First report: baseline only, no delta to inject
            return;
        }

        if (currentStep > lastStep) {
            int delta = currentStep - lastStep;
            readings.put("stepCount", delta);
        } else {
            // Regression or reset: discard this cycle
            log.warn("stepNumber regression: last={}, current={}, device={}", lastStep, currentStep, device.getId());
        }
    }

    /**
     * Capsule firmware reports a cumulative gastric motility counter. Health
     * consumers need the positive per-report delta; counter resets are ignored.
     */
    private void computeGastricMotilityDelta(
            Device device, Map<String, Object> readings, Instant recordedAt,
            TelemetrySource source) {
        if (device.getDeviceType() != DeviceType.CAPSULE || source == TelemetrySource.DATAGEN) {
            return;
        }
        Long currentCounter = getLong(readings, "gastricMotility");
        if (currentCounter == null) {
            return;
        }
        Long lastCounter = deviceTelemetryLogRepository
                .findLatestGastricMotilityByDeviceIdAndReportTimeBefore(device.getId(), recordedAt)
                .map(DeviceTelemetryLog::getGastricMotility)
                .orElse(null);
        if (lastCounter != null && currentCounter > lastCounter) {
            readings.put("gastricMotilityDelta", currentCounter - lastCounter);
        }
    }

    private void deriveGpsDistance(Device device, Map<String, Object> readings, Instant recordedAt,
                                   LivestockSpecies species, TelemetrySource source) {
        if (readings.containsKey("distanceMeters")) {
            return;
        }
        boolean hasCoordinates = readings.get("latitude") != null && readings.get("longitude") != null;
        if (!device.getDeviceType().supportsGps()) {
            // Same drift guard as enqueueGps: coordinates on a non-GPS device
            // type point to a device_profile_rules drift (issue #130).
            if (hasCoordinates) {
                warnGpsOnNonGpsDevice(device, readings.get("latitude"), readings.get("longitude"));
            }
            return;
        }

        BigDecimal latitude = toBigDecimal(readings.get("latitude"));
        BigDecimal longitude = toBigDecimal(readings.get("longitude"));
        if (latitude == null || longitude == null
                || latitude.abs().compareTo(BigDecimal.valueOf(90)) > 0
                || longitude.abs().compareTo(BigDecimal.valueOf(180)) > 0
                || (latitude.compareTo(BigDecimal.ZERO) == 0
                    && longitude.compareTo(BigDecimal.ZERO) == 0)) {
            return;
        }

        DeviceTelemetryLog previous = deviceTelemetryLogRepository
                .findLatestGpsByDeviceIdAndReportTimeBefore(device.getId(), recordedAt)
                .orElse(null);
        var previousPoint = previous == null ? null : new GpsDistanceDerivationService.GpsSegmentPoint(
                previous.getLatitude(), previous.getLongitude(), previous.getReportTime());
        var currentPoint = new GpsDistanceDerivationService.GpsSegmentPoint(
                latitude, longitude, recordedAt);

        gpsDistanceDerivationService.derive(previousPoint, currentPoint, species)
                .ifPresent(derivation -> {
                    readings.put("distanceMeters", derivation.distanceMeters());
                    if (derivation.untrusted()) {
                        gpsDataGovernanceService.flagUntrustedMove(
                                source, device.getId(), recordedAt, derivation.impliedSpeedMps());
                    }
                });
    }

    /**
     * Drift observability (issue #130): a frame carrying coordinates for a
     * device type whose {@code supportsGps()} is false is normal for capsules,
     * but a GPS-capable device misclassified by a drifted device_profile_rules
     * row would silently lose its GPS stream. The warn keeps that case visible.
     */
    private void warnGpsOnNonGpsDevice(Device device, Object latitude, Object longitude) {
        log.warn("Non-GPS device type {} on device [{}] ({}) carries coordinates lat={}, lng={} "
                        + "- suspected profile rule drift (issue #130); GPS processing skipped",
                device.getDeviceType(), device.getId(), device.getDeviceCode(), latitude, longitude);
    }

    private void updateDeviceRuntimeStatus(Device device, Map<String, Object> readings) {
        // runtimeStatus (online/offline) is now sourced from blade platform onlineStatus;
        // no longer derived locally from telemetry readings.
        Object battery = readings.get("battery");
        if (battery != null) device.setBatteryLevel(toInteger(battery));

        Object rssi = readings.get("rssi");
        if (rssi != null) device.setRssi(toInteger(rssi));

        Object snr = readings.get("snr");
        if (snr != null) device.setSnr(toBigDecimal(snr));

        Object gateway = readings.get("gatewayId");
        if (gateway != null) device.setLastGateway(gateway.toString());

        Object antiDis = readings.get("antiDisassemblyStatus");
        if (antiDis != null) device.setAntiDisassemblyStatus(toInteger(antiDis));

        device.setLastOnlineAt(Instant.now());
    }

    /**
     * @deprecated runtimeStatus is now sourced from the agentic-middle-platform
     * {@code onlineStatus} (1=online, otherwise offline). This local derivation
     * (including the {@code low_battery} value) is retained for reference only and
     * is no longer invoked by {@link #ingest}.
     */
    @Deprecated
    private String computeRuntimeStatus(Device device, Map<String, Object> readings) {
        Object antiDis = readings.get("antiDisassemblyStatus");
        if (antiDis != null && toInteger(antiDis) != 0) return "offline";
        Object battery = readings.get("battery");
        if (battery != null && toInteger(battery) < 10) return "low_battery";
        return "online";
    }

    private void logDeviceTelemetry(Device device, Map<String, Object> readings, Instant recordedAt,
                                    TelemetrySource source) {
        DeviceTelemetryLog logEntry = new DeviceTelemetryLog();
        logEntry.setDeviceId(device.getId());
        logEntry.setTenantId(device.getTenantId());
        // readings-first, snapshot fallback: MANUAL_IMPORT rows carry per-row
        // historical values (their device snapshot is intentionally untouched);
        // live sources already merged readings into the snapshot, so this is
        // behavior-neutral for AGENTIC_PLATFORM/DATAGEN/HTTP.
        Integer battery = getInteger(readings, "battery");
        logEntry.setBatteryLevel(battery != null ? battery : device.getBatteryLevel());
        Integer rssi = getInteger(readings, "rssi");
        logEntry.setRssi(rssi != null ? rssi : device.getRssi());
        BigDecimal snr = getBigDecimal(readings, "snr");
        logEntry.setSnr(snr != null ? snr : device.getSnr());
        String gatewayId = getString(readings, "gatewayId");
        logEntry.setGatewayId(gatewayId != null ? gatewayId : device.getLastGateway());
        logEntry.setLatitude(getBigDecimal(readings, "latitude"));
        logEntry.setLongitude(getBigDecimal(readings, "longitude"));
        // GNSS quality indicators (#141 P0): pass through when the decoded
        // frame carries them; old firmware leaves them null.
        logEntry.setHdop(parseHdop(readings.get("hdop")));
        logEntry.setSatelliteCount(parseSatelliteCount(readings.get("satelliteCount")));
        // Hex fallback writes per-cycle steps as stepCount. Persist it when
        // the platform decodeData carries no stepNumber, otherwise the
        // static-drift gate would silently lose its step evidence.
        Integer stepNumber = getInteger(readings, "stepNumber");
        if (stepNumber == null) {
            stepNumber = getInteger(readings, "stepCount");
        }
        logEntry.setStepNumber(stepNumber);
        logEntry.setGastricMotility(getLong(readings, "gastricMotility"));
        logEntry.setAccelXRaw(getInteger(readings, "accelXRaw"));
        logEntry.setAccelYRaw(getInteger(readings, "accelYRaw"));
        logEntry.setAccelZRaw(getInteger(readings, "accelZRaw"));
        logEntry.setAccelXG(getBigDecimal(readings, "accelXG"));
        logEntry.setAccelYG(getBigDecimal(readings, "accelYG"));
        logEntry.setAccelZG(getBigDecimal(readings, "accelZG"));
        logEntry.setAccelMagnitudeG(getBigDecimal(readings, "accelMagnitudeG"));
        logEntry.setMotionIntensity(getBigDecimal(readings, "motionIntensity"));
        logEntry.setActivityClass(getString(readings, "activityClass"));
        logEntry.setRollDegrees(getBigDecimal(readings, "rollDegrees"));
        logEntry.setPitchDegrees(getBigDecimal(readings, "pitchDegrees"));
        logEntry.setSource(source);
        logEntry.setReportTime(recordedAt);
        deviceTelemetryLogRepository.save(logEntry);
    }

   private void enqueueGps(Device device, Map<String, Object> readings, Instant recordedAt,
                           TelemetrySource source) {
       Object latObj = readings.get("latitude");
       Object lngObj = readings.get("longitude");
       boolean hasCoordinates = latObj != null && lngObj != null;
       if (!device.getDeviceType().supportsGps()) {
           // A non-GPS device type reporting coordinates usually means the
           // device_profile_rules type mapping drifted (issue #130, 2026-12-15
           // test-env incident); surface it instead of dropping the frame silently.
           if (hasCoordinates) {
               warnGpsOnNonGpsDevice(device, latObj, lngObj);
           }
           return;
       }

       if (hasCoordinates) {
           BigDecimal latitude;
           BigDecimal longitude;
           try {
               latitude = toBigDecimal(latObj);
               longitude = toBigDecimal(lngObj);
           } catch (RuntimeException e) {
               log.warn("Skipping unparseable GPS for device [{}]: {}", device.getId(), e.getMessage());
               return;
           }
           if (latitude == null || longitude == null
                   || latitude.abs().compareTo(BigDecimal.valueOf(90)) > 0
                   || longitude.abs().compareTo(BigDecimal.valueOf(180)) > 0) {
               log.warn("Skipping out-of-range GPS for device [{}]: lat={}, lng={}",
                       device.getId(), latObj, lngObj);
               return;
           }
           // Skip invalid GPS fixes (0,0 means no fix)
           if (latitude.compareTo(BigDecimal.ZERO) == 0
                   && longitude.compareTo(BigDecimal.ZERO) == 0) {
               log.debug("Skipping invalid GPS (0,0) for device [{}]", device.getId());
               return;
           }
           GpsIngestionTask task = new GpsIngestionTask();
           task.setDeviceId(device.getId());
           task.setLatitude(latitude);
           task.setLongitude(longitude);
           task.setAccuracy(parseAccuracy(readings.get("accuracy")));
           task.setHdop(parseHdop(readings.get("hdop")));
           task.setSatelliteCount(parseSatelliteCount(readings.get("satelliteCount")));
           task.setRecordedAt(recordedAt);
           task.setSource(source);
           gpsIngestionTaskRepository.enqueue(task);
       }
   }

    private void detectDeviceAlerts(Device device, Long farmId, Map<String, Object> readings) {
        // alerts.farm_id is NOT NULL: an unassigned device must not abort ingestion
        // (found live on 2026-09-15 with a real low-battery capsule).
        if (farmId == null) {
            return;
        }
        Object antiDis = readings.get("antiDisassemblyStatus");
        if (antiDis != null && toInteger(antiDis) != 0) {
            createDeviceAlertIfNotExists(device, farmId, AlertType.DEVICE_TAMPER, Severity.CRITICAL,
                    "设备防拆卸告警: " + device.getDeviceCode(),
                    "alert.device.tamper", List.of(device.getDeviceCode()));
        }
        if (device.getBatteryLevel() != null && device.getBatteryLevel() < 20) {
            // v2 template carries the device code ([code, level] args); the legacy
            // 1-arg key is kept so pre-existing alerts still render correctly.
            createDeviceAlertIfNotExists(device, farmId, AlertType.DEVICE_LOW_BATTERY, Severity.WARNING,
                    "设备低电量: " + device.getDeviceCode() + " 剩余" + device.getBatteryLevel() + "%",
                    "alert.device.lowBattery.v2",
                    List.of(device.getDeviceCode(), device.getBatteryLevel()));
        }
    }

    // ── Task 4 (spec §2.3): recovery auto-resolve for the three
    //    telemetry-triggered device alerts ─────────────────────────────────

    /**
     * Package-visible so the replay test can feed the real 2026-12-16
     * incident frames through the exact recovery logic ingest() runs — no
     * reflection. Called from ingest() for the two live sources only.
     * {@code previousBattery} is the device entity's persisted value read
     * before this frame overwrote it; {@code consecutiveNormalFrames} is the
     * clock defense streak (0 when the source is not live or the frame was
     * rejected).
     */
    void evaluateDeviceAlertRecovery(Device device, Long farmId, Integer previousBattery,
                                     Map<String, Object> readings, int consecutiveNormalFrames) {
        evaluateBatteryRecovery(device, farmId, previousBattery,
                getInteger(readings, "battery"));
        evaluateTamperRecovery(device, farmId, getInteger(readings, "antiDisassemblyStatus"));
        evaluateClockRecovery(device, farmId, consecutiveNormalFrames);
    }

    /**
     * Battery recovery fires on the jump frame only — previous &lt;
     * {@link #BATTERY_RECOVERY_THRESHOLD} AND now &ge; it. Reading the
     * previous level off the device entity (before the frame overwrites it)
     * means: no DB query on frames where the level stays &ge; 25 (the common
     * case, a hard requirement on this high-frequency path), and the check
     * still works after a restart because the old value persists in the DB.
     * The 20–25 band does nothing; a missing level does nothing.
     */
    void evaluateBatteryRecovery(Device device, Long farmId,
                                 Integer previousBattery, Integer currentBattery) {
        if (farmId == null || previousBattery == null || currentBattery == null) {
            return;
        }
        if (previousBattery >= BATTERY_RECOVERY_THRESHOLD
                || currentBattery < BATTERY_RECOVERY_THRESHOLD) {
            return;
        }
        resolveRecoveredAlerts(device.getId(), farmId, AlertType.DEVICE_LOW_BATTERY,
                DeviceAlertLifecycleService.RESOLVED_BATTERY_RECOVERED,
                AlertSuppressionService.REASON_BATTERY_RECOVERED);
    }

    /**
     * Tamper recovery: {@link #RECOVERY_FRAME_THRESHOLD} consecutive frames
     * reporting 0 (the re-assembled housing reports 0 — spec §9 assumption,
     * firmware latch behaviour still to be confirmed). A non-zero reading
     * restarts the streak; a missing field is "unknown" — it neither counts
     * nor resets. The recovery write fires on exactly the frame where the
     * streak reaches 3; after that the streak keeps counting without
     * re-querying.
     */
    void evaluateTamperRecovery(Device device, Long farmId, Integer tamperReading) {
        if (farmId == null) {
            return;
        }
        if (tamperReading == null) {
            return;
        }
        if (tamperReading != 0) {
            tamperClearStreaks.put(device.getId(), 0);
            return;
        }
        int streak = tamperClearStreaks.merge(device.getId(), 1, Integer::sum);
        if (streak == RECOVERY_FRAME_THRESHOLD) {
            resolveRecoveredAlerts(device.getId(), farmId, AlertType.DEVICE_TAMPER,
                    DeviceAlertLifecycleService.RESOLVED_TAMPER_CLEARED,
                    AlertSuppressionService.REASON_TAMPER_CLEARED);
        }
    }

    /**
     * Clock recovery: {@link #RECOVERY_FRAME_THRESHOLD} consecutive frames
     * with a normal stamp. The streak lives in
     * {@link DeviceClockDefenseService} (recordRejection resets it); this
     * method fires on the frame where the caller's count equals the
     * threshold exactly — later frames carry larger counts and do nothing.
     */
    void evaluateClockRecovery(Device device, Long farmId, int consecutiveNormalFrames) {
        if (farmId == null || consecutiveNormalFrames != RECOVERY_FRAME_THRESHOLD) {
            return;
        }
        resolveRecoveredAlerts(device.getId(), farmId, AlertType.DEVICE_CLOCK_ABNORMAL,
                DeviceAlertLifecycleService.RESOLVED_CLOCK_SYNCED,
                AlertSuppressionService.REASON_CLOCK_SYNCED);
    }

    /**
     * Shared recovery write. Resolves the type's ACTIVE rows with the
     * recovery reason, then clears the type's suppressions whenever rows
     * were resolved OR an ACTIVE suppression exists — a dismissed alert has
     * no ACTIVE row to resolve, so gating the clear on resolved rows alone
     * would leave the next episode silenced forever (plan Task 4: clear must
     * ride along with the resolve).
     */
    private void resolveRecoveredAlerts(Long deviceId, Long farmId, AlertType type,
                                        String resolvedType, String clearReason) {
        int resolvedCount = 0;
        for (Alert alert : alertRepository.findByDeviceIdAndTypeAndStatus(
                deviceId, type, AlertStatus.ACTIVE)) {
            alert.autoResolve(resolvedType);
            Alert saved = alertRepository.save(alert);
            signalRevisionService.bumpStatus(
                    saved.getFarmId(), SignalEventType.ALERT_CHANGED, "ALERT", saved.getId());
            resolvedCount++;
        }
        if (resolvedCount > 0
                || suppressionService.shouldSuppressDeviceAlert(farmId, deviceId, type)) {
            suppressionService.clearDeviceScopes(deviceId, type, clearReason);
        }
        log.info("Device [{}] {}: recovered, resolved {} active row(s), suppressions cleared",
                deviceId, type, resolvedCount);
    }

    private void createDeviceAlertIfNotExists(Device device, Long farmId,
                                               AlertType type, Severity severity, String message,
                                               String messageKey, List<?> messageArgs) {
        List<Alert> existing = alertRepository.findByDeviceIdAndTypeAndStatus(
                device.getId(), type, AlertStatus.ACTIVE);
        if (!existing.isEmpty()) return;

        // Dismiss = silence (spec §2.2): a suppressed device alert is not
        // rebuilt while the condition persists — tamper, low battery and
        // clock-abnormal all funnel through this one helper. The suppression
        // clears when the condition recovers (Task 4).
        if (suppressionService.shouldSuppressDeviceAlert(farmId, device.getId(), type)) {
            return;
        }

        Alert alert = new Alert(farmId, null, null, device.getId(), type, severity, message);
        alert.setMessageKey(messageKey);
        alert.setMessageArgs(toJson(messageArgs));
        alertRepository.save(alert);
        signalRevisionService.bumpStatus(
                farmId, SignalEventType.ALERT_CHANGED, "ALERT", alert.getId());
        eventPublisher.publishEvent(new AlertCreatedEvent(farmId, alert.getId()));
    }

    private String toJson(List<?> args) {
        try {
            return objectMapper.writeValueAsString(args);
        } catch (Exception e) {
            return "[]";
        }
    }

    // --- Type conversion helpers ---

    private BigDecimal toBigDecimal(Object value) {
        if (value == null) return null;
        if (value instanceof BigDecimal bd) return bd;
        if (value instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        return new BigDecimal(value.toString());
    }

    /**
     * Metres-valued accuracy only. The firmware 0x63 raw value is carried as
     * {@code accuracyRaw} and must never be written here until its unit is
     * confirmed; a negative value is not a usable accuracy.
     */
    private BigDecimal parseAccuracy(Object value) {
        if (value == null) return null;
        try {
            BigDecimal accuracy = toBigDecimal(value);
            // Metres only; a raw 0x63 value (515) must not be stored as 515 m.
            if (accuracy.signum() <= 0 || accuracy.compareTo(BigDecimal.valueOf(500)) > 0) {
                return null;
            }
            return accuracy;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * Dimensionless HDOP only (#141 P0): same plausibility window as the
     * decodeData parser (0 &lt; hdop &lt; 50). Guarding here too keeps direct
     * HTTP/MANUAL_IMPORT writers from pushing arbitrary numbers into gps_logs.
     */
    private BigDecimal parseHdop(Object value) {
        if (value == null) return null;
        try {
            BigDecimal hdop = toBigDecimal(value);
            if (hdop.signum() <= 0 || hdop.compareTo(BigDecimal.valueOf(50)) >= 0) {
                return null;
            }
            return hdop;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * Plausible satellite count only (#141 P0): 0 is "no fix" and a fix never
     * carries 60+ satellites; out-of-range values are dropped.
     */
    private Integer parseSatelliteCount(Object value) {
        Integer count = toInteger(value);
        if (count == null || count <= 0 || count >= 60) {
            return null;
        }
        return count;
    }

    private Integer toInteger(Object value) {
        if (value == null) return null;
        if (value instanceof Integer i) return i;
        if (value instanceof Number n) return n.intValue();
        return Integer.parseInt(value.toString());
    }

    private Integer getInteger(Map<String, Object> readings, String key) {
        Object val = readings.get(key);
        if (val == null) return null;
        if (val instanceof Integer i) return i;
        if (val instanceof Number n) return n.intValue();
        return Integer.parseInt(val.toString());
    }

    private Long getLong(Map<String, Object> readings, String key) {
        Object val = readings.get(key);
        if (val == null) return null;
        if (val instanceof Long l) return l;
        if (val instanceof Number n) return n.longValue();
        return Long.parseLong(val.toString());
    }

    private BigDecimal getBigDecimal(Map<String, Object> readings, String key) {
        Object val = readings.get(key);
        if (val == null) return null;
        if (val instanceof BigDecimal bd) return bd;
        if (val instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        return new BigDecimal(val.toString());
    }

    private String getString(Map<String, Object> readings, String key) {
        Object val = readings.get(key);
        return val != null ? val.toString() : null;
    }
}
