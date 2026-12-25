package com.smartlivestock.iot.application;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.smartlivestock.iot.domain.event.TelemetryReceivedEvent;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceStatus;
import com.smartlivestock.iot.domain.model.DeviceTelemetryLog;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.model.GpsIngestionTask;
import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.model.TelemetrySource;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.iot.domain.port.dto.LivestockInfo;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.DeviceTelemetryLogRepository;
import com.smartlivestock.iot.domain.repository.GpsIngestionTaskRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.iot.domain.service.GpsDistanceDerivationService;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TelemetryIngestionServiceTest {

    @Mock private DeviceRepository deviceRepository;
    @Mock private DeviceTelemetryLogRepository deviceTelemetryLogRepository;
    @Mock private InstallationRepository installationRepository;
    @Mock private RanchQueryPort ranchQueryPort;
    @Mock private GpsIngestionTaskRepository gpsIngestionTaskRepository;
    @Mock private AlertRepository alertRepository;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private GpsDataGovernanceService gpsDataGovernanceService;
    @Mock private DeviceLinkQualityService deviceLinkQualityService;
    @Mock private com.smartlivestock.ranch.application.signal.SignalRevisionService signalRevisionService;
    @Mock private TelemetryDedupApplicationService telemetryDedupService;
    @Mock private com.smartlivestock.ranch.application.service.AlertSuppressionService suppressionService;

    private TelemetryIngestionService service;

    @BeforeEach
    void setUp() {
        service = new TelemetryIngestionService(
                deviceRepository, deviceTelemetryLogRepository, installationRepository,
                ranchQueryPort, gpsIngestionTaskRepository, alertRepository, eventPublisher,
                new GpsDistanceDerivationService(),
                gpsDataGovernanceService, deviceLinkQualityService,
                new com.fasterxml.jackson.databind.ObjectMapper(),
                signalRevisionService, telemetryDedupService,
                new DeviceClockDefenseService(), suppressionService);
    }

    private Device createCapsuleDevice(Long id) {
        Device d = new Device();
        d.setId(id);
        d.setDeviceType(DeviceType.CAPSULE);
        d.setStatus(DeviceStatus.ACTIVE);
        return d;
    }

    private Device createTrackerDevice(Long id) {
        Device d = new Device();
        d.setId(id);
        d.setDeviceType(DeviceType.TRACKER);
        d.setStatus(DeviceStatus.ACTIVE);
        return d;
    }

    private Device createEarTagDevice(Long id) {
        Device d = new Device();
        d.setId(id);
        d.setDeviceType(DeviceType.EAR_TAG);
        d.setStatus(DeviceStatus.ACTIVE);
        return d;
    }

    private Installation createInstallation(Long deviceId, Long livestockId) {
        Installation inst = new Installation(deviceId, livestockId, 1L);
        inst.setId(1L);
        return inst;
    }

    @Test
    void ingest_capsule_publishesGenericTelemetryEvent() {
        Device device = createCapsuleDevice(51L);
        Installation installation = createInstallation(51L, 10L);
        LivestockInfo livestockInfo = new LivestockInfo(10L, 1L, "C001", "FEMALE", new BigDecimal("28.2312"), new BigDecimal("112.9412"));

        when(deviceRepository.findById(51L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(51L)).thenReturn(Optional.of(installation));
        when(ranchQueryPort.findLivestockById(10L)).thenReturn(Optional.of(livestockInfo));

        Instant recordedAt = Instant.parse("2026-06-04T10:00:00Z");
        Map<String, Object> readings = Map.of(
                "temperatures", java.util.List.of(new BigDecimal("38.6")),
                "gastricMotility", 500000L
        );

        service.ingest(51L, readings, recordedAt);

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());

        Object published = eventCaptor.getValue();
        assertInstanceOf(TelemetryReceivedEvent.class, published);

        TelemetryReceivedEvent event = (TelemetryReceivedEvent) published;
        assertEquals(51L, event.getDeviceId());
        assertEquals(10L, event.getLivestockId());
        assertEquals(1L, event.getFarmId());
        assertEquals(DeviceType.CAPSULE, event.getDeviceType());
        assertEquals(readings, event.getReadings());
        assertEquals(recordedAt, event.getRecordedAt());
    }

    @Test
    void ingest_realCapsule_computesGastricCounterDeltaAndStoresRawCounter() {
        Device device = createCapsuleDevice(51L);
        Instant recordedAt = Instant.parse("2026-09-01T10:00:00Z");
        DeviceTelemetryLog previous = new DeviceTelemetryLog();
        previous.setGastricMotility(60000L);
        previous.setReportTime(recordedAt.minusSeconds(900));
        when(deviceRepository.findById(51L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(51L)).thenReturn(Optional.empty());
        when(deviceTelemetryLogRepository.findLatestGastricMotilityByDeviceIdAndReportTimeBefore(
                51L, recordedAt)).thenReturn(Optional.of(previous));

        service.ingest(51L, Map.of("gastricMotility", 60109L),
                recordedAt, TelemetrySource.THINGSBOARD);

        ArgumentCaptor<DeviceTelemetryLog> logCaptor =
                ArgumentCaptor.forClass(DeviceTelemetryLog.class);
        verify(deviceTelemetryLogRepository).save(logCaptor.capture());
        assertEquals(60109L, logCaptor.getValue().getGastricMotility());

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        TelemetryReceivedEvent event = (TelemetryReceivedEvent) eventCaptor.getValue();
        assertEquals(109L, event.getReadings().get("gastricMotilityDelta"));
    }

    @Test
    void ingest_realCapsule_ignoresGastricCounterReset() {
        Device device = createCapsuleDevice(51L);
        Instant recordedAt = Instant.parse("2026-09-01T10:00:00Z");
        DeviceTelemetryLog previous = new DeviceTelemetryLog();
        previous.setGastricMotility(60000L);
        previous.setReportTime(recordedAt.minusSeconds(900));
        when(deviceRepository.findById(51L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(51L)).thenReturn(Optional.empty());
        when(deviceTelemetryLogRepository.findLatestGastricMotilityByDeviceIdAndReportTimeBefore(
                51L, recordedAt)).thenReturn(Optional.of(previous));

        service.ingest(51L, Map.of("gastricMotility", 100L),
                recordedAt, TelemetrySource.THINGSBOARD);

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        TelemetryReceivedEvent event = (TelemetryReceivedEvent) eventCaptor.getValue();
        assertFalse(event.getReadings().containsKey("gastricMotilityDelta"));
    }

    @Test
    void ingest_tracker_enqueuesGpsAndPublishesEvent() {
        Device device = createTrackerDevice(1L);
        Installation installation = createInstallation(1L, 5L);
        LivestockInfo livestockInfo = new LivestockInfo(5L, 1L, "C002", "MALE", null, null);

        when(deviceRepository.findById(1L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(1L)).thenReturn(Optional.of(installation));
        when(ranchQueryPort.findLivestockById(5L)).thenReturn(Optional.of(livestockInfo));

        Instant recordedAt = Instant.parse("2026-06-04T10:00:00Z");
        Map<String, Object> readings = Map.of(
                "stepCount", 1500,
                "latitude", 28.229,
                "longitude", 112.938,
                "accuracy", new BigDecimal("5.5"),
                "hdop", new BigDecimal("1.8"),
                "satelliteCount", 14,
                "batteryLevel", 85
        );

        service.ingest(1L, readings, recordedAt);

        // Verify GPS was extracted and enqueued for the outbox worker
        ArgumentCaptor<GpsIngestionTask> taskCaptor = ArgumentCaptor.forClass(GpsIngestionTask.class);
        verify(gpsIngestionTaskRepository).enqueue(taskCaptor.capture());
        GpsIngestionTask task = taskCaptor.getValue();
        assertEquals(1L, task.getDeviceId());
        assertEquals(new BigDecimal("28.229"), task.getLatitude());
        assertEquals(new BigDecimal("112.938"), task.getLongitude());
        assertEquals(new BigDecimal("5.5"), task.getAccuracy());
        assertEquals(new BigDecimal("1.8"), task.getHdop());
        assertEquals(14, task.getSatelliteCount());
        assertEquals(recordedAt, task.getRecordedAt());
        assertEquals(TelemetrySource.HTTP, task.getSource());

        // #141 P0: GNSS quality indicators land on the telemetry row too
        ArgumentCaptor<DeviceTelemetryLog> logCaptor =
                ArgumentCaptor.forClass(DeviceTelemetryLog.class);
        verify(deviceTelemetryLogRepository).save(logCaptor.capture());
        assertEquals(new BigDecimal("1.8"), logCaptor.getValue().getHdop());
        assertEquals(14, logCaptor.getValue().getSatelliteCount());

        // Verify telemetry event published
        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());

        TelemetryReceivedEvent event = (TelemetryReceivedEvent) eventCaptor.getValue();
        assertEquals(DeviceType.TRACKER, event.getDeviceType());
        assertEquals(1500, event.getReadings().get("stepCount"));
    }

    @Test
    void ingest_capsule_doesNotExtractGps() {
        Device device = createCapsuleDevice(51L);
        Installation installation = createInstallation(51L, 10L);
        LivestockInfo livestockInfo = new LivestockInfo(10L, 1L, "C001", "FEMALE", new BigDecimal("28.2312"), new BigDecimal("112.9412"));

        when(deviceRepository.findById(51L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(51L)).thenReturn(Optional.of(installation));
        when(ranchQueryPort.findLivestockById(10L)).thenReturn(Optional.of(livestockInfo));

        Map<String, Object> readings = Map.of("temperatures", java.util.List.of(new BigDecimal("38.6")));
        service.ingest(51L, readings, Instant.now());

        verifyNoInteractions(gpsIngestionTaskRepository);
    }

    @Test
    void ingest_capsuleWithCoordinates_warnsProfileRuleDriftAndSkipsGps() {
        // Issue #130: a TRACKER misclassified as CAPSULE by a drifted
        // device_profile_rules row used to lose its GPS stream silently.
        // A non-GPS device type carrying coordinates must now log a drift
        // warning (still without enqueueing GPS, and capsules without
        // coordinates stay silent as before).
        Device device = createCapsuleDevice(52L);
        device.setDeviceCode("TRK-52");
        when(deviceRepository.findById(52L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(52L)).thenReturn(Optional.empty());

        Logger serviceLogger = (Logger) LoggerFactory.getLogger(TelemetryIngestionService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        serviceLogger.addAppender(appender);
        try {
            service.ingest(52L, Map.of(
                    "latitude", 28.229,
                    "longitude", 112.938
            ), Instant.parse("2026-08-31T01:00:00Z"), TelemetrySource.THINGSBOARD);
        } finally {
            serviceLogger.detachAppender(appender);
        }

        assertThat(appender.list).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getFormattedMessage()).contains("[52]");
            assertThat(event.getFormattedMessage()).contains("TRK-52");
            assertThat(event.getFormattedMessage()).contains("suspected profile rule drift");
        });
        verifyNoInteractions(gpsIngestionTaskRepository);
    }

    @Test
    void ingest_earTag_enqueuesGps() {
        Device device = createEarTagDevice(61L);
        when(deviceRepository.findById(61L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(61L)).thenReturn(Optional.empty());

        service.ingest(61L, Map.of(
                "latitude", 28.231,
                "longitude", 112.94
        ), Instant.parse("2026-08-31T01:00:00Z"));

        ArgumentCaptor<GpsIngestionTask> taskCaptor = ArgumentCaptor.forClass(GpsIngestionTask.class);
        verify(gpsIngestionTaskRepository).enqueue(taskCaptor.capture());
        assertEquals(61L, taskCaptor.getValue().getDeviceId());
        assertEquals(new BigDecimal("28.231"), taskCaptor.getValue().getLatitude());
        assertEquals(new BigDecimal("112.94"), taskCaptor.getValue().getLongitude());
    }

    @Test
    void ingest_gpsCapableDevice_derivesDistanceFromPreviousCoordinate() {
        Device device = createTrackerDevice(71L);
        when(deviceRepository.findById(71L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(71L)).thenReturn(Optional.empty());
        DeviceTelemetryLog previous = new DeviceTelemetryLog();
        previous.setLatitude(new BigDecimal("28.000000"));
        previous.setLongitude(new BigDecimal("112.000000"));
        previous.setReportTime(Instant.parse("2026-08-31T10:00:00Z"));
        when(deviceTelemetryLogRepository.findLatestGpsByDeviceIdAndReportTimeBefore(
                71L, Instant.parse("2026-08-31T10:30:00Z")))
                .thenReturn(Optional.of(previous));

        service.ingest(71L, Map.of(
                "latitude", 28.001,
                "longitude", 112.000
        ), Instant.parse("2026-08-31T10:30:00Z"));

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        TelemetryReceivedEvent event = (TelemetryReceivedEvent) eventCaptor.getValue();
        BigDecimal distance = (BigDecimal) event.getReadings().get("distanceMeters");
        assertNotNull(distance);
        assertThat(distance.doubleValue()).isBetween(105.0, 115.0);
    }

    @Test
    void ingest_deviceNotFound_throwsException() {
        when(deviceRepository.findById(999L)).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class,
                () -> service.ingest(999L, Map.of(), Instant.now()));
        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getCode());
    }

    @Test
    void ingest_deviceNotActive_throwsException() {
        Device device = createCapsuleDevice(51L);
        device.setStatus(DeviceStatus.INVENTORY);
        when(deviceRepository.findById(51L)).thenReturn(Optional.of(device));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.ingest(51L, Map.of("temperature", 38.5), Instant.now()));
        assertEquals(ErrorCode.STATE_CONFLICT, ex.getCode());
    }

    @Test
    void ingest_noActiveInstallation_succeedsWithoutLivestockId() {
        Device device = createCapsuleDevice(51L);
        when(deviceRepository.findById(51L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(51L)).thenReturn(Optional.empty());

        // Phase 3: telemetry ingestion without installation should succeed
        // (device ops data is valuable even before installation)
        assertDoesNotThrow(() -> service.ingest(51L, Map.of("temperature", 38.5), Instant.now()));

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        TelemetryReceivedEvent event = (TelemetryReceivedEvent) eventCaptor.getValue();
        assertNull(event.getLivestockId());
    }

    @Test
    void ingest_invalidGpsFix_skipsOutboxAndStillPublishesTelemetry() {
        Device device = createTrackerDevice(9L);
        when(deviceRepository.findById(9L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(9L)).thenReturn(Optional.empty());

        service.ingest(9L, Map.of(
                "latitude", BigDecimal.ZERO,
                "longitude", BigDecimal.ZERO,
                "battery", 80
        ), Instant.parse("2026-08-22T10:00:00Z"), TelemetrySource.AGENTIC_PLATFORM);

        verifyNoInteractions(gpsIngestionTaskRepository);
        verify(eventPublisher).publishEvent(any(TelemetryReceivedEvent.class));
        verify(deviceTelemetryLogRepository).save(any(DeviceTelemetryLog.class));
    }

    @Test
    void ingest_outOfRangeGps_skipsOutboxAndStillIngestsTelemetry() {
        Device device = createTrackerDevice(10L);
        when(deviceRepository.findById(10L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(10L)).thenReturn(Optional.empty());

        service.ingest(10L, Map.of(
                "latitude", 999,
                "longitude", 112.938,
                "battery", 90
        ), Instant.parse("2026-08-22T10:00:00Z"), TelemetrySource.AGENTIC_PLATFORM);

        verifyNoInteractions(gpsIngestionTaskRepository);
        verify(eventPublisher).publishEvent(any(TelemetryReceivedEvent.class));
        verify(deviceTelemetryLogRepository).save(any(DeviceTelemetryLog.class));
    }

    @Test
    void ingest_usesCurrentTimeWhenRecordedAtIsNull() {
        Device device = createCapsuleDevice(51L);
        Installation installation = createInstallation(51L, 10L);
        LivestockInfo livestockInfo = new LivestockInfo(10L, 1L, "C001", "FEMALE", new BigDecimal("28.2312"), new BigDecimal("112.9412"));

        when(deviceRepository.findById(51L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(51L)).thenReturn(Optional.of(installation));
        when(ranchQueryPort.findLivestockById(10L)).thenReturn(Optional.of(livestockInfo));

        service.ingest(51L, Map.of("temperature", 38.5), null);

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());

        TelemetryReceivedEvent event = (TelemetryReceivedEvent) eventCaptor.getValue();
        assertNotNull(event.getRecordedAt());
    }

    // --- NIX-79: MANUAL_IMPORT isolation (spec §4.4) ---

    @Test
    void ingest_manualImport_skipsRuntimeSnapshot_logsHistoricalValues() {
        Device device = createTrackerDevice(7L);
        device.setDeviceCode("TRK-7");
        device.setBatteryLevel(50);
        device.setRssi(-70);
        Instant previousOnlineAt = Instant.parse("2026-07-29T00:00:00Z");
        device.setLastOnlineAt(previousOnlineAt);

        when(deviceRepository.findById(7L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(7L)).thenReturn(Optional.empty());

        Instant recordedAt = Instant.parse("2026-07-23T16:09:11Z");
        Map<String, Object> readings = new java.util.HashMap<>(Map.of(
                "battery", 99,
                "rssi", -99,
                "snr", new BigDecimal("-9"),
                "latitude", new BigDecimal("28.246777"),
                "longitude", new BigDecimal("112.851138"),
                "stepCount", 27
        ));

        service.ingest(7L, readings, recordedAt, TelemetrySource.MANUAL_IMPORT);

        // Runtime snapshot untouched: no save, no field rewrite
        verify(deviceRepository, never()).save(any());
        assertEquals(50, device.getBatteryLevel());
        assertEquals(-70, device.getRssi());
        assertEquals(previousOnlineAt, device.getLastOnlineAt());

        // Telemetry log row carries the row's own historical values + source
        ArgumentCaptor<DeviceTelemetryLog> logCaptor = ArgumentCaptor.forClass(DeviceTelemetryLog.class);
        verify(deviceTelemetryLogRepository).save(logCaptor.capture());
        DeviceTelemetryLog logEntry = logCaptor.getValue();
        assertEquals(99, logEntry.getBatteryLevel());
        assertEquals(-99, logEntry.getRssi());
        assertEquals(new BigDecimal("-9"), logEntry.getSnr());
        assertEquals(TelemetrySource.MANUAL_IMPORT, logEntry.getSource());
        assertEquals(recordedAt, logEntry.getReportTime());

        // GPS enqueued with MANUAL_IMPORT source; no alerts; event still published
        ArgumentCaptor<GpsIngestionTask> taskCaptor = ArgumentCaptor.forClass(GpsIngestionTask.class);
        verify(gpsIngestionTaskRepository).enqueue(taskCaptor.capture());
        assertEquals(7L, taskCaptor.getValue().getDeviceId());
        assertEquals(new BigDecimal("28.246777"), taskCaptor.getValue().getLatitude());
        assertEquals(new BigDecimal("112.851138"), taskCaptor.getValue().getLongitude());
        assertEquals(recordedAt, taskCaptor.getValue().getRecordedAt());
        assertEquals(TelemetrySource.MANUAL_IMPORT, taskCaptor.getValue().getSource());
        verifyNoInteractions(alertRepository);
        verify(eventPublisher).publishEvent(any(TelemetryReceivedEvent.class));
    }

    @Test
    void ingest_platformDeviceFault_persistsLocalizedMessageKey() {
        Device device = createTrackerDevice(7L);
        device.setDeviceCode("TRK-7");
        device.setTenantId(1L);
        device.setBatteryLevel(50);
        when(deviceRepository.findById(7L)).thenReturn(Optional.of(device));
        stubFarmAssignment(7L);

        service.ingest(7L, Map.of("antiDisassemblyStatus", 1),
                Instant.now(), TelemetrySource.AGENTIC_PLATFORM);

        ArgumentCaptor<Alert> alertCaptor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(alertCaptor.capture());
        assertEquals("alert.device.tamper", alertCaptor.getValue().getMessageKey());
        assertTrue(alertCaptor.getValue().getMessageArgs().contains("TRK-7"));
        verify(signalRevisionService).bumpStatus(
                5L,
                com.smartlivestock.ranch.application.signal.SignalEventType.ALERT_CHANGED,
                "ALERT",
                alertCaptor.getValue().getId()
        );
    }

    @Test
    void ingest_duplicateDeviceAndTime_skipsAllProcessing() {
        Device device = createCapsuleDevice(151L);
        when(deviceRepository.findById(151L)).thenReturn(Optional.of(device));
        when(deviceTelemetryLogRepository.existsByDeviceIdAndReportTime(
                151L, Instant.parse("2026-09-27T16:40:00Z"))).thenReturn(true);

        service.ingest(
                151L,
                Map.of("gastricMotility", 252785L),
                Instant.parse("2026-09-27T16:40:00Z"),
                TelemetrySource.DATAGEN
        );

        verify(deviceTelemetryLogRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
        verify(gpsIngestionTaskRepository, never()).enqueue(any());
    }

    @Test
    void ingest_thingsBoardDeviceFault_triggersDeviceAlert() {
        Device device = createTrackerDevice(7L);
        device.setDeviceCode("TRK-TB");
        when(deviceRepository.findById(7L)).thenReturn(Optional.of(device));
        stubFarmAssignment(7L);

        service.ingest(7L, Map.of("antiDisassemblyStatus", 1),
                Instant.now(), TelemetrySource.THINGSBOARD);

        ArgumentCaptor<Alert> alertCaptor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(alertCaptor.capture());
        assertEquals("alert.device.tamper", alertCaptor.getValue().getMessageKey());
    }

    @Test
    void ingest_suppressedDeviceFault_skipsAlert() {
        // Dismiss = silence (plan Task 3): a tamper alert whose scope the
        // ranch dismissed is not rebuilt while the condition persists.
        Device device = createTrackerDevice(7L);
        device.setDeviceCode("TRK-7");
        when(deviceRepository.findById(7L)).thenReturn(Optional.of(device));
        stubFarmAssignment(7L);
        when(suppressionService.shouldSuppressDeviceAlert(5L, 7L,
                com.smartlivestock.ranch.domain.model.AlertType.DEVICE_TAMPER))
                .thenReturn(true);

        service.ingest(7L, Map.of("antiDisassemblyStatus", 1),
                Instant.now(), TelemetrySource.AGENTIC_PLATFORM);

        verify(alertRepository, never()).save(any());
    }

    // ── Task 4 (spec §2.3): battery recovery ─────────────────────────────

    private Device assignedTrackerWithBattery(int persistedBattery) {
        Device device = createTrackerDevice(7L);
        device.setDeviceCode("TRK-7");
        device.setBatteryLevel(persistedBattery);
        when(deviceRepository.findById(7L)).thenReturn(Optional.of(device));
        stubFarmAssignment(7L);
        return device;
    }

    @Test
    void batteryRecovery_at24DoesNothing() {
        assignedTrackerWithBattery(24);

        service.ingest(7L, Map.of("battery", 24),
                Instant.parse("2026-12-16T08:00:00Z"), TelemetrySource.AGENTIC_PLATFORM);

        verify(alertRepository, never()).findByDeviceIdAndTypeAndStatus(
                any(), eq(AlertType.DEVICE_LOW_BATTERY), any());
        verify(suppressionService, never()).clearDeviceScopes(any(), any(), any());
    }

    @Test
    void batteryRecovery_25ResolvesAndClearsTheSuppression() {
        Device device = assignedTrackerWithBattery(24); // previous frame's value
        Alert active = lowBatteryAlert(device);
        when(alertRepository.findByDeviceIdAndTypeAndStatus(
                7L, AlertType.DEVICE_LOW_BATTERY, AlertStatus.ACTIVE))
                .thenReturn(List.of(active));
        when(alertRepository.save(active)).thenReturn(active);

        service.ingest(7L, Map.of("battery", 25),
                Instant.parse("2026-12-16T08:00:00Z"), TelemetrySource.AGENTIC_PLATFORM);

        assertThat(active.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
        assertThat(active.getResolvedType())
                .isEqualTo(com.smartlivestock.ranch.application.service.DeviceAlertLifecycleService
                        .RESOLVED_BATTERY_RECOVERED);
        verify(suppressionService).clearDeviceScopes(7L, AlertType.DEVICE_LOW_BATTERY,
                com.smartlivestock.ranch.application.service.AlertSuppressionService
                        .REASON_BATTERY_RECOVERED);
    }

    @Test
    void batteryRecovery_hysteresisBand20to24DoesNothing() {
        assignedTrackerWithBattery(20);

        service.ingest(7L, Map.of("battery", 24),
                Instant.parse("2026-12-16T08:00:00Z"), TelemetrySource.AGENTIC_PLATFORM);

        verify(alertRepository, never()).findByDeviceIdAndTypeAndStatus(
                any(), eq(AlertType.DEVICE_LOW_BATTERY), any());
    }

    @Test
    void batteryRecovery_previousAlreadyAbove25_neverQueries() {
        // The jump-frame check reads the PREVIOUS level off the device entity:
        // with it already ≥ 25 there is no transition and no query at all —
        // this is the no-per-frame-DB-hit guarantee on the hot path.
        assignedTrackerWithBattery(30);

        service.ingest(7L, Map.of("battery", 80),
                Instant.parse("2026-12-16T08:00:00Z"), TelemetrySource.AGENTIC_PLATFORM);

        verify(alertRepository, never()).findByDeviceIdAndTypeAndStatus(
                any(), eq(AlertType.DEVICE_LOW_BATTERY), any());
    }

    @Test
    void batteryRecovery_missingLevelDoesNothing() {
        assignedTrackerWithBattery(24);

        service.ingest(7L, Map.of("rssi", -70),
                Instant.parse("2026-12-16T08:00:00Z"), TelemetrySource.AGENTIC_PLATFORM);

        verify(alertRepository, never()).findByDeviceIdAndTypeAndStatus(
                any(), eq(AlertType.DEVICE_LOW_BATTERY), any());
        verify(suppressionService, never()).clearDeviceScopes(any(), any(), any());
    }

    // ── Task 4 (spec §2.3): tamper recovery ──────────────────────────────

    private void stubTamperNoActiveRowButSuppressed() {
        when(alertRepository.findByDeviceIdAndTypeAndStatus(
                7L, AlertType.DEVICE_TAMPER, AlertStatus.ACTIVE))
                .thenReturn(List.of());
        when(suppressionService.shouldSuppressDeviceAlert(5L, 7L, AlertType.DEVICE_TAMPER))
                .thenReturn(true);
        // Every fixture frame carries a normal stamp: by frame 3 the clock
        // streak crosses the recovery threshold and runs its own one-time
        // check — it must not disturb the tamper assertions.
        when(alertRepository.findByDeviceIdAndTypeAndStatus(
                7L, AlertType.DEVICE_CLOCK_ABNORMAL, AlertStatus.ACTIVE))
                .thenReturn(List.of());
        when(suppressionService.shouldSuppressDeviceAlert(5L, 7L,
                AlertType.DEVICE_CLOCK_ABNORMAL)).thenReturn(false);
    }

    @Test
    void tamperRecovery_resolvesOnlyOnTheThirdConsecutiveZero() {
        assignedTrackerWithBattery(50);
        stubTamperNoActiveRowButSuppressed();

        int[] frames = {0, 0, 1, 0, 0, 0};
        for (int i = 0; i < frames.length; i++) {
            service.ingest(7L, Map.of("antiDisassemblyStatus", frames[i]),
                    Instant.parse("2026-12-16T09:00:0" + i + "Z"),
                    TelemetrySource.AGENTIC_PLATFORM);
        }

        // Exactly one recovery write: frame 6 (the third consecutive 0 after
        // the non-zero reset). Frames 1–5 never touch the DB for recovery.
        verify(suppressionService, times(1)).clearDeviceScopes(7L,
                AlertType.DEVICE_TAMPER,
                com.smartlivestock.ranch.application.service.AlertSuppressionService
                        .REASON_TAMPER_CLEARED);
        verify(alertRepository, never()).save(any());
    }

    @Test
    void tamperRecovery_missingFieldNeitherCountsNorResets() {
        assignedTrackerWithBattery(50);
        stubTamperNoActiveRowButSuppressed();

        // 0, missing, 0 → only two counted zeros (the missing frame is
        // "unknown": skipped, and the streak is NOT reset by it).
        service.ingest(7L, Map.of("antiDisassemblyStatus", 0),
                Instant.parse("2026-12-16T09:00:00Z"), TelemetrySource.AGENTIC_PLATFORM);
        service.ingest(7L, Map.of("rssi", -70),
                Instant.parse("2026-12-16T09:00:01Z"), TelemetrySource.AGENTIC_PLATFORM);
        service.ingest(7L, Map.of("antiDisassemblyStatus", 0),
                Instant.parse("2026-12-16T09:00:02Z"), TelemetrySource.AGENTIC_PLATFORM);

        verify(suppressionService, never()).clearDeviceScopes(any(), any(), any());

        // The null frame did not reset the streak: the third real zero fires.
        service.ingest(7L, Map.of("antiDisassemblyStatus", 0),
                Instant.parse("2026-12-16T09:00:03Z"), TelemetrySource.AGENTIC_PLATFORM);
        verify(suppressionService, times(1)).clearDeviceScopes(7L,
                AlertType.DEVICE_TAMPER,
                com.smartlivestock.ranch.application.service.AlertSuppressionService
                        .REASON_TAMPER_CLEARED);
    }

    @Test
    void tamperRecovery_nonZeroReadingResetsTheStreak() {
        assignedTrackerWithBattery(50);
        stubTamperNoActiveRowButSuppressed();

        int[] frames = {0, 0, 1, 0, 0};
        for (int i = 0; i < frames.length; i++) {
            service.ingest(7L, Map.of("antiDisassemblyStatus", frames[i]),
                    Instant.parse("2026-12-16T09:00:0" + i + "Z"),
                    TelemetrySource.AGENTIC_PLATFORM);
        }

        // Two zeros before the 1, two after — never three in a row.
        verify(suppressionService, never()).clearDeviceScopes(any(), any(), any());
    }

    // ── Task 4 (spec §2.3): clock recovery ───────────────────────────────

    private Device assignedTrackerForClock() {
        Device device = createTrackerDevice(7L);
        device.setDeviceCode("TRK-7");
        when(deviceRepository.findById(7L)).thenReturn(Optional.of(device));
        stubFarmAssignment(7L);
        return device;
    }

    @Test
    void clockRecovery_resolvesOnTheThirdConsecutiveNormalFrameOnly() {
        assignedTrackerForClock();
        Alert clockAlert = new Alert(5L, 3L, null, 7L,
                AlertType.DEVICE_CLOCK_ABNORMAL, Severity.WARNING, "clock");
        when(alertRepository.findByDeviceIdAndTypeAndStatus(
                7L, AlertType.DEVICE_CLOCK_ABNORMAL, AlertStatus.ACTIVE))
                .thenReturn(List.of(clockAlert));
        when(alertRepository.save(clockAlert)).thenReturn(clockAlert);

        // Four normal frames: the recovery fires exactly once — on frame 3
        // (count == 3); frame 4's larger count does not re-query.
        for (int i = 0; i < 4; i++) {
            service.ingest(7L, Map.of("battery", 50),
                    Instant.parse("2026-12-16T10:00:0" + i + "Z"),
                    TelemetrySource.AGENTIC_PLATFORM);
        }

        assertThat(clockAlert.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
        assertThat(clockAlert.getResolvedType())
                .isEqualTo(com.smartlivestock.ranch.application.service.DeviceAlertLifecycleService
                        .RESOLVED_CLOCK_SYNCED);
        verify(suppressionService, times(1)).clearDeviceScopes(7L,
                AlertType.DEVICE_CLOCK_ABNORMAL,
                com.smartlivestock.ranch.application.service.AlertSuppressionService
                        .REASON_CLOCK_SYNCED);
    }

    @Test
    void clockRecovery_futureFrameResetsTheNormalStreak() {
        assignedTrackerForClock();
        when(alertRepository.findByDeviceIdAndTypeAndStatus(
                7L, AlertType.DEVICE_CLOCK_ABNORMAL, AlertStatus.ACTIVE))
                .thenReturn(List.of());
        when(suppressionService.shouldSuppressDeviceAlert(5L, 7L,
                AlertType.DEVICE_CLOCK_ABNORMAL)).thenReturn(true);

        Instant base = Instant.now();
        // n, n → future (rejected, streak reset) → n, n: still never 3 in a row.
        service.ingest(7L, Map.of("battery", 50), base.minusSeconds(60),
                TelemetrySource.AGENTIC_PLATFORM);
        service.ingest(7L, Map.of("battery", 50), base.minusSeconds(59),
                TelemetrySource.AGENTIC_PLATFORM);
        service.ingest(7L, Map.of("battery", 50), base.plusSeconds(700),
                TelemetrySource.AGENTIC_PLATFORM);
        service.ingest(7L, Map.of("battery", 50), base.minusSeconds(58),
                TelemetrySource.AGENTIC_PLATFORM);
        service.ingest(7L, Map.of("battery", 50), base.minusSeconds(57),
                TelemetrySource.AGENTIC_PLATFORM);
        verify(suppressionService, never()).clearDeviceScopes(any(), any(), any());

        // The rejection did reset the streak: the next normal frame is the
        // third consecutive one and fires the recovery.
        service.ingest(7L, Map.of("battery", 50), base.minusSeconds(56),
                TelemetrySource.AGENTIC_PLATFORM);
        verify(suppressionService, times(1)).clearDeviceScopes(7L,
                AlertType.DEVICE_CLOCK_ABNORMAL,
                com.smartlivestock.ranch.application.service.AlertSuppressionService
                        .REASON_CLOCK_SYNCED);
    }

    @Test
    void recovery_nonLiveSourceNeverTriggers() {
        Device device = createTrackerDevice(7L);
        device.setDeviceCode("TRK-7");
        device.setBatteryLevel(24);
        when(deviceRepository.findById(7L)).thenReturn(Optional.of(device));
        stubFarmAssignment(7L);

        // HTTP source: the battery jump 24 → 25 and any number of normal
        // stamps must neither resolve nor clear (live sources only, spec §2.3).
        service.ingest(7L, Map.of("battery", 25),
                Instant.parse("2026-12-16T11:00:00Z"), TelemetrySource.HTTP);
        service.ingest(7L, Map.of("battery", 25),
                Instant.parse("2026-12-16T11:00:01Z"), TelemetrySource.HTTP);
        service.ingest(7L, Map.of("battery", 25),
                Instant.parse("2026-12-16T11:00:02Z"), TelemetrySource.HTTP);

        verify(alertRepository, never()).findByDeviceIdAndTypeAndStatus(
                any(), eq(AlertType.DEVICE_LOW_BATTERY), any());
        verify(alertRepository, never()).findByDeviceIdAndTypeAndStatus(
                any(), eq(AlertType.DEVICE_CLOCK_ABNORMAL), any());
        verify(suppressionService, never()).clearDeviceScopes(any(), any(), any());
    }

    // ── Task 4: dismissed → recovered → re-alerts (all three types) ─────

    private static Alert lowBatteryAlert(Device device) {
        return new Alert(5L, 3L, null, device.getId(),
                AlertType.DEVICE_LOW_BATTERY, Severity.WARNING, "low battery");
    }

    @Test
    void lowBattery_dismissed_thenRecovered_thenReAlerts() {
        Device device = assignedTrackerWithBattery(15); // persisted previous value
        // The ranch dismissed the low-battery alert: no ACTIVE row, live
        // suppression. After recovery the suppression is gone.
        when(alertRepository.findByDeviceIdAndTypeAndStatus(
                7L, AlertType.DEVICE_LOW_BATTERY, AlertStatus.ACTIVE))
                .thenReturn(List.of());
        when(suppressionService.shouldSuppressDeviceAlert(5L, 7L,
                AlertType.DEVICE_LOW_BATTERY)).thenReturn(true, true, false);

        // Frame 1: condition persists — suppressed, nothing written.
        service.ingest(7L, Map.of("battery", 15),
                Instant.parse("2026-12-16T12:00:00Z"), TelemetrySource.AGENTIC_PLATFORM);
        verify(alertRepository, never()).save(any());

        // Frame 2: 15 → 25 jump — recovery clears the silence (no row to
        // resolve, the suppression itself is the reason the clear must run).
        service.ingest(7L, Map.of("battery", 25),
                Instant.parse("2026-12-16T12:00:01Z"), TelemetrySource.AGENTIC_PLATFORM);
        verify(suppressionService).clearDeviceScopes(7L, AlertType.DEVICE_LOW_BATTERY,
                com.smartlivestock.ranch.application.service.AlertSuppressionService
                        .REASON_BATTERY_RECOVERED);

        // Frame 3: battery drops again 25 → 10 — the alert is re-created.
        when(alertRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        service.ingest(7L, Map.of("battery", 10),
                Instant.parse("2026-12-16T12:00:02Z"), TelemetrySource.AGENTIC_PLATFORM);
        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(AlertType.DEVICE_LOW_BATTERY);
        assertThat(captor.getValue().getStatus()).isEqualTo(AlertStatus.ACTIVE);
    }

    @Test
    void tamper_dismissed_thenRecovered_thenReAlerts() {
        assignedTrackerWithBattery(50);
        when(alertRepository.findByDeviceIdAndTypeAndStatus(
                7L, AlertType.DEVICE_TAMPER, AlertStatus.ACTIVE))
                .thenReturn(List.of());
        when(suppressionService.shouldSuppressDeviceAlert(5L, 7L,
                AlertType.DEVICE_TAMPER)).thenReturn(true, true, false);

        // Frame 1: tamper persists — suppressed.
        service.ingest(7L, Map.of("antiDisassemblyStatus", 1),
                Instant.parse("2026-12-16T13:00:00Z"), TelemetrySource.AGENTIC_PLATFORM);
        verify(alertRepository, never()).save(any());

        // Frames 2–4: three consecutive zeros — recovery clears the silence.
        for (int i = 1; i <= 3; i++) {
            service.ingest(7L, Map.of("antiDisassemblyStatus", 0),
                    Instant.parse("2026-12-16T13:00:0" + i + "Z"),
                    TelemetrySource.AGENTIC_PLATFORM);
        }
        verify(suppressionService).clearDeviceScopes(7L, AlertType.DEVICE_TAMPER,
                com.smartlivestock.ranch.application.service.AlertSuppressionService
                        .REASON_TAMPER_CLEARED);

        // Frame 5: tamper again — the alert is re-created.
        when(alertRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        service.ingest(7L, Map.of("antiDisassemblyStatus", 1),
                Instant.parse("2026-12-16T13:00:04Z"), TelemetrySource.AGENTIC_PLATFORM);
        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(AlertType.DEVICE_TAMPER);
        assertThat(captor.getValue().getStatus()).isEqualTo(AlertStatus.ACTIVE);
    }

    @Test
    void clock_dismissed_thenRecovered_thenReAlerts() {
        assignedTrackerForClock();
        when(alertRepository.findByDeviceIdAndTypeAndStatus(
                7L, AlertType.DEVICE_CLOCK_ABNORMAL, AlertStatus.ACTIVE))
                .thenReturn(List.of());
        when(suppressionService.shouldSuppressDeviceAlert(5L, 7L,
                AlertType.DEVICE_CLOCK_ABNORMAL)).thenReturn(true, true, false);

        Instant base = Instant.now();
        // Frames 1–3: future-stamped (creation threshold) — suppressed.
        for (int i = 0; i < 3; i++) {
            service.ingest(7L, Map.of("battery", 50), base.plusSeconds(700 + i),
                    TelemetrySource.AGENTIC_PLATFORM);
        }
        verify(alertRepository, never()).save(any());

        // Frames 4–6: three normal stamps — recovery clears the silence.
        for (int i = 0; i < 3; i++) {
            service.ingest(7L, Map.of("battery", 50), base.minusSeconds(100 - i),
                    TelemetrySource.AGENTIC_PLATFORM);
        }
        verify(suppressionService).clearDeviceScopes(7L, AlertType.DEVICE_CLOCK_ABNORMAL,
                com.smartlivestock.ranch.application.service.AlertSuppressionService
                        .REASON_CLOCK_SYNCED);

        // Frames 7–9: future-stamped again — the alert is re-created. In this
        // compressed test both rejection rounds land inside one real 5-minute
        // rejection window, so every frame of the second round already passes
        // the window threshold (in production the rounds are far apart and
        // the window has expired). Assert: at least one re-created ACTIVE row.
        when(alertRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        for (int i = 0; i < 3; i++) {
            service.ingest(7L, Map.of("battery", 50), base.plusSeconds(800 + i),
                    TelemetrySource.AGENTIC_PLATFORM);
        }
        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        assertThat(captor.getAllValues()).allSatisfy(a -> {
            assertThat(a.getType()).isEqualTo(AlertType.DEVICE_CLOCK_ABNORMAL);
            assertThat(a.getStatus()).isEqualTo(AlertStatus.ACTIVE);
        });
    }

    private void stubFarmAssignment(Long deviceId) {
        Installation installation = mock(Installation.class);
        when(installation.getLivestockId()).thenReturn(3L);
        when(installationRepository.findActiveByDeviceId(deviceId)).thenReturn(Optional.of(installation));
        when(ranchQueryPort.findLivestockById(3L)).thenReturn(Optional.of(
                new LivestockInfo(3L, 5L, "ST-3", "F", null, null)));
    }

    @Test
    void ingest_unassignedDeviceFault_skipsAlertInsteadOfFailing() {
        // alerts.farm_id is NOT NULL: an unassigned device must not abort ingestion
        // nor create an alert (found live 2026-09-15 with a real capsule).
        Device device = createTrackerDevice(9L);
        device.setDeviceCode("TRK-9");
        when(deviceRepository.findById(9L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(9L)).thenReturn(Optional.empty());

        service.ingest(9L, Map.of("antiDisassemblyStatus", 1),
                Instant.now(), TelemetrySource.AGENTIC_PLATFORM);

        verify(alertRepository, never()).save(any());
    }

    @Test
    void ingest_thingsboard_stampsLastTelemetrySyncedAtWithReportTime() {
        // issue #30: TB devices previously left lastTelemetrySyncedAt empty,
        // so the app had no "last data report time" to display. The field
        // must carry the frame's reportTime (not Instant.now()), same
        // semantics as AGENTIC_PLATFORM.
        Device device = createTrackerDevice(12L);

        when(deviceRepository.findById(12L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(12L)).thenReturn(Optional.empty());

        Instant reportTime = Instant.parse("2026-11-26T09:21:00Z");

        service.ingest(12L, Map.of(
                "battery", 76,
                "latitude", 28.23,
                "longitude", 112.94
        ), reportTime, TelemetrySource.THINGSBOARD);

        assertEquals(reportTime, device.getLastTelemetrySyncedAt());
        verify(deviceRepository, atLeastOnce()).save(device);
    }

    @Test
    void ingest_agenticPlatform_updatesSnapshotAndWritesSource() {
        Device device = createTrackerDevice(8L);

        when(deviceRepository.findById(8L)).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(8L)).thenReturn(Optional.empty());

        Instant recordedAt = Instant.parse("2026-07-28T10:00:00Z");
        Map<String, Object> readings = new java.util.HashMap<>(Map.of(
                "battery", 80,
                "latitude", new BigDecimal("28.23"),
                "longitude", new BigDecimal("112.94")
        ));

        service.ingest(8L, readings, recordedAt, TelemetrySource.AGENTIC_PLATFORM);

        // Snapshot still updated for live sources
        assertEquals(80, device.getBatteryLevel());
        assertNotNull(device.getLastOnlineAt());
        verify(deviceRepository, atLeastOnce()).save(device);
        // Sync cursor advanced only for AGENTIC_PLATFORM
        assertEquals(recordedAt, device.getLastTelemetrySyncedAt());

        ArgumentCaptor<DeviceTelemetryLog> logCaptor = ArgumentCaptor.forClass(DeviceTelemetryLog.class);
        verify(deviceTelemetryLogRepository).save(logCaptor.capture());
        assertEquals(TelemetrySource.AGENTIC_PLATFORM, logCaptor.getValue().getSource());
        assertEquals(80, logCaptor.getValue().getBatteryLevel());

        ArgumentCaptor<GpsIngestionTask> taskCaptor = ArgumentCaptor.forClass(GpsIngestionTask.class);
        verify(gpsIngestionTaskRepository).enqueue(taskCaptor.capture());
        assertEquals(TelemetrySource.AGENTIC_PLATFORM, taskCaptor.getValue().getSource());
        assertEquals(recordedAt, taskCaptor.getValue().getRecordedAt());
    }

    // --- Issue #121: future-stamp defense ---

    private void stubFarmContext(Device device) {
        Installation installation = createInstallation(device.getId(), 10L);
        LivestockInfo livestockInfo = new LivestockInfo(10L, 1L, "C001", "FEMALE",
                new BigDecimal("28.2312"), new BigDecimal("112.9412"));
        when(deviceRepository.findById(device.getId())).thenReturn(Optional.of(device));
        when(installationRepository.findActiveByDeviceId(device.getId()))
                .thenReturn(Optional.of(installation));
        when(ranchQueryPort.findLivestockById(10L)).thenReturn(Optional.of(livestockInfo));
    }

    @Test
    void ingest_futureStampedFrame_rejectedWithoutAnyWrite() {
        Device device = createTrackerDevice(21L);
        stubFarmContext(device);
        Instant future = Instant.now().plusSeconds(601); // beyond +5min tolerance

        service.ingest(21L, new java.util.HashMap<>(Map.of(
                "battery", 80,
                "latitude", new BigDecimal("28.23"),
                "longitude", new BigDecimal("112.94")
        )), future, TelemetrySource.AGENTIC_PLATFORM);

        // No telemetry row, no GPS outbox entry, no event, no device save.
        verify(deviceTelemetryLogRepository, never()).save(any());
        verify(gpsIngestionTaskRepository, never()).enqueue(any());
        verify(eventPublisher, never()).publishEvent(any());
        verify(deviceRepository, never()).save(any());
    }

    @Test
    void ingest_threeFutureFramesInWindow_raisesDeviceClockAbnormalAlert() {
        Device device = createTrackerDevice(22L);
        device.setDeviceCode("DEV-CLOCK");
        stubFarmContext(device);
        Instant future = Instant.now().plusSeconds(700);

        when(alertRepository.findByDeviceIdAndTypeAndStatus(22L,
                com.smartlivestock.ranch.domain.model.AlertType.DEVICE_CLOCK_ABNORMAL,
                com.smartlivestock.ranch.domain.model.AlertStatus.ACTIVE))
                .thenReturn(List.of());

        for (int i = 0; i < 3; i++) {
            service.ingest(22L, new java.util.HashMap<>(Map.of(
                    "latitude", new BigDecimal("28.23"),
                    "longitude", new BigDecimal("112.94")
            )), future.plusSeconds(i), TelemetrySource.AGENTIC_PLATFORM);
        }

        ArgumentCaptor<com.smartlivestock.ranch.domain.model.Alert> alertCaptor =
                ArgumentCaptor.forClass(com.smartlivestock.ranch.domain.model.Alert.class);
        verify(alertRepository).save(alertCaptor.capture());
        assertEquals(com.smartlivestock.ranch.domain.model.AlertType.DEVICE_CLOCK_ABNORMAL,
                alertCaptor.getValue().getType());
        assertEquals("alert.device.clockAbnormal", alertCaptor.getValue().getMessageKey());
    }

    @Test
    void ingest_normalFrame_stillIngestedAlongsideRejections() {
        Device device = createTrackerDevice(23L);
        stubFarmContext(device);
        Instant future = Instant.now().plusSeconds(700);
        Instant normal = Instant.now().minusSeconds(60);

        service.ingest(23L, new java.util.HashMap<>(Map.of(
                "latitude", new BigDecimal("28.23"),
                "longitude", new BigDecimal("112.94")
        )), future, TelemetrySource.AGENTIC_PLATFORM);
        service.ingest(23L, new java.util.HashMap<>(Map.of(
                "latitude", new BigDecimal("28.23"),
                "longitude", new BigDecimal("112.94")
        )), normal, TelemetrySource.AGENTIC_PLATFORM);

        verify(deviceTelemetryLogRepository).save(any(DeviceTelemetryLog.class));
        verify(gpsIngestionTaskRepository).enqueue(any(GpsIngestionTask.class));
        verify(alertRepository, never()).save(any());
    }
}
