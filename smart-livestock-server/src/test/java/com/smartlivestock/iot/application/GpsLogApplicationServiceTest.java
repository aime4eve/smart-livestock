package com.smartlivestock.iot.application;

import com.smartlivestock.iot.application.dto.TrajectoryPointDto;
import com.smartlivestock.iot.domain.model.GpsLog;
import com.smartlivestock.iot.domain.model.TelemetrySource;
import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import com.smartlivestock.shared.domain.LivestockSpecies;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Trajectory read paths of the GPS log service (GitLab issue #122): which
 * repository read each request mode maps to, and that the marked trajectory
 * always comes back oldest first.
 */
@ExtendWith(MockitoExtension.class)
class GpsLogApplicationServiceTest {

    private static final long DEVICE_ID = 7L;
    private static final Instant FROM = Instant.parse("2026-12-14T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-12-14T02:00:00Z");
    private static final double RULER = LivestockSpecies.CATTLE.normalMaxSpeedMps();

    @Mock
    private GpsLogRepository gpsLogRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Spy
    private TrajectoryTrustService trajectoryTrustService = new TrajectoryTrustService();

    @InjectMocks
    private GpsLogApplicationService service;

    @Test
    void getRecentTrustedTrajectory_returnsNewestFixesOldestFirst() {
        // The repository reads newest first; the trajectory must come back ascending.
        when(gpsLogRepository.findRecentByDeviceId(DEVICE_ID, 500)).thenReturn(List.of(
                fix(FROM.plusSeconds(120)), fix(FROM.plusSeconds(60)), fix(FROM)));

        List<TrajectoryPointDto> marked = service.getRecentTrustedTrajectory(DEVICE_ID, 500, RULER);

        assertThat(marked).extracting(TrajectoryPointDto::recordedAt)
                .containsExactly(FROM, FROM.plusSeconds(60), FROM.plusSeconds(120));
        assertThat(marked).allMatch(TrajectoryPointDto::trusted);
    }

    @Test
    void getTrustedTrajectory_windowWithSampling_readsOnlyTheSample() {
        when(gpsLogRepository.countByDeviceIdAndRecordedAtBetween(DEVICE_ID, FROM, TO))
                .thenReturn(1_200L);
        when(gpsLogRepository.sampleByDeviceIdAndTimeRange(DEVICE_ID, FROM, TO, 2L))
                .thenReturn(List.of(fix(FROM.plusSeconds(60)), fix(FROM)));

        List<TrajectoryPointDto> marked = service.getTrustedTrajectory(DEVICE_ID, FROM, TO, 600, RULER);

        assertThat(marked).extracting(TrajectoryPointDto::recordedAt)
                .containsExactly(FROM, FROM.plusSeconds(60));
        verify(gpsLogRepository, never()).findByDeviceIdAndRecordedAtBetween(anyLong(), any(), any());
    }

    @Test
    void getTrustedTrajectory_windowWithinBudget_loadsEveryFix() {
        when(gpsLogRepository.countByDeviceIdAndRecordedAtBetween(DEVICE_ID, FROM, TO)).thenReturn(480L);
        when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(DEVICE_ID, FROM, TO))
                .thenReturn(List.of(fix(FROM.plusSeconds(60)), fix(FROM)));

        List<TrajectoryPointDto> marked = service.getTrustedTrajectory(DEVICE_ID, FROM, TO, 500, RULER);

        assertThat(marked).hasSize(2);
        verify(gpsLogRepository, never()).sampleByDeviceIdAndTimeRange(anyLong(), any(), any(), anyLong());
    }

    @Test
    void getTrustedTrajectory_windowWithoutSampling_loadsWholeWindow() {
        when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(DEVICE_ID, FROM, TO))
                .thenReturn(List.of(fix(FROM)));

        service.getTrustedTrajectory(DEVICE_ID, FROM, TO, null, RULER);

        verify(gpsLogRepository, never()).countByDeviceIdAndRecordedAtBetween(anyLong(), any(), any());
    }

    @Test
    void getTrustedTrajectory_withoutWindow_loadsWholeDevice() {
        when(gpsLogRepository.findByDeviceId(DEVICE_ID)).thenReturn(List.of(fix(FROM)));

        service.getTrustedTrajectory(DEVICE_ID, null, null, null, RULER);

        verify(gpsLogRepository, never()).findByDeviceIdAndRecordedAtBetween(anyLong(), any(), any());
    }

    // ------------------------------------------------------------------
    // T2: cross-source dedup for the same physical frame (THINGSBOARD vs
    // AGENTIC_PLATFORM). First arrival wins; the other source is dropped
    // before persistence and before the downstream GpsLogUpdatedEvent.
    // ------------------------------------------------------------------

    @Test
    void logGps_sameFrameFromSecondSourceWithinWindowIsDroppedBeforeSaving() {
        Instant recordedAt = FROM.plusSeconds(30);
        BigDecimal lat = new BigDecimal("28.2400000");
        BigDecimal lng = new BigDecimal("113.0000000");
        when(gpsLogRepository.existsCrossSourceNearDuplicate(
                DEVICE_ID, recordedAt.minusSeconds(2), recordedAt.plusSeconds(2),
                TelemetrySource.THINGSBOARD, lat, lng)).thenReturn(true);

        assertThat(service.logGps(DEVICE_ID, lat, lng, new BigDecimal("5.00"),
                new BigDecimal("0.90"), 10, recordedAt, TelemetrySource.THINGSBOARD)).isNull();

        verify(gpsLogRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
        assertThat(service.getCrossSourceDuplicatesDropped()).isEqualTo(1);
    }

    @Test
    void logGps_firstArrivalIsPersistedAndPublishesEvent() {
        Instant recordedAt = FROM.plusSeconds(30);
        BigDecimal lat = new BigDecimal("28.2400000");
        BigDecimal lng = new BigDecimal("113.0000000");
        when(gpsLogRepository.existsCrossSourceNearDuplicate(
                DEVICE_ID, recordedAt.minusSeconds(2), recordedAt.plusSeconds(2),
                TelemetrySource.AGENTIC_PLATFORM, lat, lng)).thenReturn(false);
        when(gpsLogRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.logGps(DEVICE_ID, lat, lng, new BigDecimal("5.00"),
                new BigDecimal("0.90"), 10, recordedAt, TelemetrySource.AGENTIC_PLATFORM)).isNotNull();

        verify(gpsLogRepository).save(any());
        verify(eventPublisher).publishEvent(any(Object.class));
        assertThat(service.getCrossSourceDuplicatesDropped()).isZero();
    }

    @Test
    void logGps_manualImportNeverTakesPartInCrossSourceDedup() {
        Instant recordedAt = FROM.plusSeconds(30);
        BigDecimal lat = new BigDecimal("28.2400000");
        BigDecimal lng = new BigDecimal("113.0000000");
        when(gpsLogRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.logGps(DEVICE_ID, lat, lng, new BigDecimal("5.00"),
                new BigDecimal("0.90"), 10, recordedAt, TelemetrySource.MANUAL_IMPORT)).isNotNull();

        verify(gpsLogRepository, never()).existsCrossSourceNearDuplicate(
                anyLong(), any(), any(), any(), any(), any());
    }

    private static GpsLog fix(Instant at) {
        return new GpsLog(DEVICE_ID, new BigDecimal("28.2400000"), new BigDecimal("113.0000000"),
                new BigDecimal("5.00"), at);
    }
}
