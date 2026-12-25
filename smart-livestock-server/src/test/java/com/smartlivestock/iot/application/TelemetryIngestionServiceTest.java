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
