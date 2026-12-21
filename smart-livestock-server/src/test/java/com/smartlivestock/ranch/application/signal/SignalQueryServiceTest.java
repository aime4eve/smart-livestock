package com.smartlivestock.ranch.application.signal;

import com.smartlivestock.health.domain.model.HealthSnapshot;
import com.smartlivestock.health.domain.model.TempStatus;
import com.smartlivestock.health.domain.repository.HealthSnapshotRepository;
import com.smartlivestock.health.infrastructure.persistence.jpa.AnomalyScoreJpaRepository;
import com.smartlivestock.ranch.application.signal.SignalDtos.LivestockSignal;
import com.smartlivestock.ranch.application.signal.SignalDtos.LivestockSignalResponse;
import com.smartlivestock.ranch.application.signal.SignalDtos.MapFenceSignal;
import com.smartlivestock.ranch.application.signal.SignalRevisionService.FarmSignalRevision;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.DeviceBrief;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceLivestockCounter;
import com.smartlivestock.ranch.infrastructure.persistence.LivestockLocationSnapshotJpaRepository;
import com.smartlivestock.ranch.infrastructure.persistence.SpringDataAlertRepository;
import com.smartlivestock.ranch.infrastructure.persistence.entity.AlertJpaEntity;
import com.smartlivestock.ranch.infrastructure.persistence.entity.LivestockLocationSnapshotJpaEntity;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SignalQueryServiceTest {

    @Mock
    private SignalRevisionService revisionService;
    @Mock
    private LivestockRepository livestockRepository;
    @Mock
    private LivestockLocationSnapshotJpaRepository locationRepository;
    @Mock
    private HealthSnapshotRepository healthSnapshotRepository;
    @Mock
    private AnomalyScoreJpaRepository anomalyScoreRepository;
    @Mock
    private SpringDataAlertRepository alertRepository;
    @Mock
    private FenceRepository fenceRepository;
    @Mock
    private IoTQueryPort ioTQueryPort;
    @Mock
    private com.smartlivestock.ranch.domain.port.IdentityQueryPort identityQueryPort;
    @Mock
    private SignalFarmAccessPolicy farmAccessPolicy;

    private SignalQueryService service;

    @BeforeEach
    void setUp() {
        service = new SignalQueryService(
                revisionService,
                livestockRepository,
                locationRepository,
                healthSnapshotRepository,
                anomalyScoreRepository,
                alertRepository,
                fenceRepository,
                ioTQueryPort,
                identityQueryPort,
                farmAccessPolicy,
                // Real counter: the live frame must agree with the overview
                // by construction, not by parallel reimplementation.
                new FenceLivestockCounter(Clock.systemUTC())
        );
    }

    @Test
    void accessRefusalPropagatesOnBothSignalEndpoints() {
        // The policy owns who may read farm signals (farm membership or a
        // super-admin switched context); the service must not soften its refusal.
        doThrow(SignalFarmAccessPolicy.forbidden())
                .when(farmAccessPolicy).requireFarmAccess(1L, 9L);

        assertThatThrownBy(() -> service.getLivestockSignals(
                1L, List.of(14L), "0", 9L
        ))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("code", ErrorCode.AUTH_FORBIDDEN);
        assertThatThrownBy(() -> service.getMapSignals(
                1L, "0:0:0", true, 9L
        ))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("code", ErrorCode.AUTH_FORBIDDEN);

        verify(revisionService, never()).ensureFarm(any());
    }

    @Test
    void cursorZeroPerformsInitialFullSyncWithNestedMetrics() {
        mockRevision(0L, 0L, 0L);
        mockOneLivestockWithAiTemperatureAlert();

        LivestockSignalResponse response = service.getLivestockSignals(
                1L, List.of(14L), "0", 9L
        );

        assertThat(response.changed()).isTrue();
        assertThat(response.items()).hasSize(1);
        LivestockSignal signal = response.items().get(0);
        assertThat(signal.health().metrics().rumenTemperature().value()).isEqualTo(39.4);
        assertThat(signal.ai().status()).isEqualTo("ALERT");
        assertThat(signal.alerts().unreadCount()).isEqualTo(1);
    }

    @Test
    void returnHomeStaysOutOfHealthAndBecomesPresenceSignal() {
        mockRevision(0L, 0L, 0L);

        Livestock livestock = new Livestock();
        livestock.setId(14L);
        livestock.setFarmId(1L);
        livestock.setLivestockCode("HKT14");
        when(livestockRepository.findByFarmId(1L)).thenReturn(List.of(livestock));

        AlertJpaEntity alert = org.mockito.Mockito.mock(AlertJpaEntity.class);
        when(alert.getFarmId()).thenReturn(1L);
        when(alert.getLivestockId()).thenReturn(14L);
        when(alert.getFenceId()).thenReturn(null);
        when(alert.getDeviceId()).thenReturn(null);
        when(alert.getType()).thenReturn(com.smartlivestock.ranch.domain.model.AlertType.RETURN_HOME.name());
        when(alert.getSeverity()).thenReturn(com.smartlivestock.ranch.domain.model.Severity.WARNING.name());
        when(alert.getMessage()).thenReturn("Return home");
        when(alert.getId()).thenReturn(42L);
        when(alert.getSource()).thenReturn("AGENTIC_PLATFORM");
        when(alertRepository.findByFarmIdAndStatus(1L, "ACTIVE")).thenReturn(List.of(alert));
        when(alertRepository.countActiveUnreadByLivestock(1L, 9L)).thenReturn(List.of());
        when(healthSnapshotRepository.findByFarmId(1L)).thenReturn(List.of());
        when(fenceRepository.findByFarmId(1L)).thenReturn(List.of());
        when(ioTQueryPort.findActiveDevicesByLivestockIds(any())).thenReturn(Map.of());

        LivestockSignal signal = service.getLivestockSignals(
                1L, List.of(14L), "0", 9L
        ).items().get(0);

        assertThat(signal.health().status()).isEqualTo("NORMAL");
        assertThat(signal.health().activeAlertTypes()).isEmpty();
        assertThat(signal.presence().status()).isEqualTo("RETURN_HOME");
        assertThat(signal.presence().activeAlertTypes()).containsExactly("RETURN_HOME");
        assertThat(signal.alerts().activeCount()).isEqualTo(1);
    }

    // ── Health channel whitelist: device/fence alerts must not tint health ──

    @Test
    void deviceAlertsStayOutOfHealthChannel() {
        LivestockSignal signal = signalForLivestock14(List.of(
                jpaAlert(51L, AlertType.DEVICE_OFFLINE, Severity.WARNING),
                jpaAlert(52L, AlertType.LINK_QUALITY, Severity.WARNING)));

        // Non-clinical alerts must not flip the health status to WATCH.
        assertThat(signal.health().status()).isEqualTo("NORMAL");
        assertThat(signal.health().activeAlertTypes()).isEmpty();
        // The device channel keeps carrying the offline state for its own UI.
        assertThat(signal.device().status()).isEqualTo("OFFLINE");
        assertThat(signal.device().faultTypes()).containsExactly("DEVICE_OFFLINE");
        // The alert summary still counts every ACTIVE alert.
        assertThat(signal.alerts().activeCount()).isEqualTo(2);
    }

    @Test
    void fenceApproachStaysOutOfHealthChannel() {
        LivestockSignal signal = signalForLivestock14(List.of(
                jpaAlert(53L, AlertType.FENCE_APPROACH, Severity.WARNING)));

        assertThat(signal.health().status()).isEqualTo("NORMAL");
        assertThat(signal.health().activeAlertTypes()).isEmpty();
        // The fence channel keeps carrying the approach state.
        assertThat(signal.fence().status()).isEqualTo("APPROACH");
    }

    @Test
    void clinicalWarningAlertStillDrivesWatchStatus() {
        LivestockSignal signal = signalForLivestock14(List.of(
                jpaAlert(54L, AlertType.DIGESTIVE_ABNORMAL, Severity.WARNING)));

        assertThat(signal.health().status()).isEqualTo("WATCH");
        assertThat(signal.health().activeAlertTypes())
                .containsExactly("DIGESTIVE_ABNORMAL");
    }

    @Test
    void criticalClinicalAlertStillDrivesCriticalStatus() {
        // No health snapshot: the CRITICAL status can only come from the
        // whitelisted alert, proving the alert path survives the whitelist.
        LivestockSignal signal = signalForLivestock14(List.of(
                jpaAlert(55L, AlertType.ESTRUS, Severity.CRITICAL)));

        assertThat(signal.health().status()).isEqualTo("CRITICAL");
        assertThat(signal.health().activeAlertTypes()).containsExactly("ESTRUS");
    }

    @Test
    void unchangedCursorDoesNotBuildMapPayload() {
        FarmSignalRevision revision = mockRevision(5L, 6L, 7L);
        when(revisionService.validateMapCursor(revision, "5:6:7"))
                .thenReturn(new SignalRevisionService.MapCursor(5L, 6L, 7L));

        var response = service.getMapSignals(1L, "5:6:7", true, 9L);

        // The caller's user id must reach the access policy as-is.
        verify(farmAccessPolicy).requireFarmAccess(1L, 9L);
        assertThat(response.changed()).isFalse();
        assertThat(response.cursor()).isEqualTo("5:6:7");
        assertThat(response.fences()).isEmpty();
        assertThat(response.livestockSignals()).isEmpty();
        assertThat(response.positionUpdates()).isEmpty();
        verify(livestockRepository, never()).findByFarmId(1L);
    }

    @Test
    void aheadCursorUsesDedicatedErrorCode() {
        mockRevision(2L, 2L, 2L);
        org.mockito.Mockito.doThrow(new SignalCursorInvalidException("cursor ahead"))
                .when(revisionService).validateListCursor(revisionService.ensureFarm(1L), 3L);
        assertThatThrownBy(() -> service.getLivestockSignals(
                1L, List.of(14L), "3", 9L
        ))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("code", ErrorCode.SIGNAL_CURSOR_INVALID);
    }

    @Test
    void malformedMapCursorUsesDedicatedErrorCode() {
        // Issue #61: cursor "0" has no three components, so the map endpoint
        // must convert it to the dedicated code like the list endpoint does
        // instead of leaking a raw exception to the generic 500.
        FarmSignalRevision revision = mockRevision(5L, 6L, 7L);
        doThrow(new SignalCursorInvalidException(
                "cursor must be statusRevision:positionRevision:fenceGeometryRevision"))
                .when(revisionService).validateMapCursor(revision, "0");
        assertThatThrownBy(() -> service.getMapSignals(1L, "0", false, 9L))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("code", ErrorCode.SIGNAL_CURSOR_INVALID);
    }

    // ── Fence-signal counting rule unification (GitLab issue #35) ──

    @Test
    void fenceSignalsCountOnlyFreshTrackerFixesInsideActiveFences() {
        mockRevision(0L, 0L, 0L);
        when(revisionService.validateMapCursor(revisionService.ensureFarm(1L), "0:0:0"))
                .thenReturn(new SignalRevisionService.MapCursor(0L, 0L, 0L));
        when(livestockRepository.findByFarmId(1L)).thenReturn(List.of());
        when(alertRepository.findByFarmIdAndStatus(1L, "ACTIVE")).thenReturn(List.of());
        when(alertRepository.countActiveUnreadByLivestock(1L, 9L)).thenReturn(List.of());
        when(healthSnapshotRepository.findByFarmId(1L)).thenReturn(List.of());
        when(anomalyScoreRepository.findLatestByLivestockIds(any(), any())).thenReturn(List.of());

        Fence active = polygon("东区", 10L);
        Fence inactive = polygon("西区", 11L);
        inactive.disable();
        when(fenceRepository.findByFarmId(1L)).thenReturn(List.of(active, inactive));

        Instant now = Instant.now();
        // (a/b/c fixture): tracker+fresh inside, tracker+stale inside,
        // non-tracker fresh inside — only the first may count.
        when(locationRepository.findByFarmId(1L)).thenReturn(List.of(
                snapshot(1L, 28.05, 112.05, now.minus(Duration.ofMinutes(5))),
                snapshot(2L, 28.06, 112.05,
                        now.minus(FenceLivestockCounter.POSITION_MAX_AGE).minus(Duration.ofHours(1))),
                snapshot(3L, 28.07, 112.05, now.minus(Duration.ofMinutes(5)))
        ));
        when(ioTQueryPort.findActiveDevicesByLivestockIds(any())).thenReturn(Map.of(
                1L, List.of(new DeviceBrief(101L, "GPS-1", null, "TRACKER")),
                2L, List.of(new DeviceBrief(102L, "GPS-2", null, "TRACKER")),
                // Livestock 3 wears a non-TRACKER device only.
                3L, List.of(new DeviceBrief(103L, "COLLAR-3", null, "COLLAR"))
        ));

        var response = service.getMapSignals(1L, "0:0:0", false, 9L);

        MapFenceSignal activeSignal = fenceSignal(response, 10L);
        MapFenceSignal inactiveSignal = fenceSignal(response, 11L);
        // (a) inactive fences report zero on the live frame, like the overview.
        assertThat(inactiveSignal.livestockCount()).isZero();
        // (b) non-TRACKER snapshots are not counted on the live frame.
        // (c) fixes beyond the freshness window are not counted.
        assertThat(activeSignal.livestockCount()).isEqualTo(1);
        // (d) same input, same output as the shared counter on the
        // overview-shaped aggregate list.
        Livestock overviewShaped = new Livestock();
        overviewShaped.setId(1L);
        overviewShaped.reconstitutePosition(
                BigDecimal.valueOf(28.05), BigDecimal.valueOf(112.05),
                now.minus(Duration.ofMinutes(5)));
        int overviewShapedCount = new FenceLivestockCounter(Clock.systemUTC())
                .countInFence(List.of(overviewShaped), active);
        assertThat(activeSignal.livestockCount()).isEqualTo(overviewShapedCount);
    }

    private Fence polygon(String name, long id) {
        Fence fence = new Fence(1L, name, List.of(
                new GpsCoordinate("28.0", "112.0"),
                new GpsCoordinate("28.1", "112.0"),
                new GpsCoordinate("28.1", "112.1"),
                new GpsCoordinate("28.0", "112.1")
        ), "#4CAF50");
        fence.setId(id);
        return fence;
    }

    private LivestockLocationSnapshotJpaEntity snapshot(
            long livestockId, double lat, double lng, Instant recordedAt) {
        LivestockLocationSnapshotJpaEntity entity = new LivestockLocationSnapshotJpaEntity();
        entity.setLivestockId(livestockId);
        entity.setFarmId(1L);
        entity.setDeviceId(100L + livestockId);
        entity.setLatitude(lat);
        entity.setLongitude(lng);
        entity.setRecordedAt(recordedAt);
        entity.setSource("AGENTIC_PLATFORM");
        entity.setPositionRevision(1L);
        entity.setUpdatedAt(recordedAt);
        return entity;
    }

    private MapFenceSignal fenceSignal(
            com.smartlivestock.ranch.application.signal.SignalDtos.MapSignalResponse response,
            long fenceId) {
        return response.fences().stream()
                .filter(fence -> fence.fenceId().equals(fenceId))
                .findFirst()
                .orElseThrow();
    }

    private FarmSignalRevision mockRevision(long status, long position, long geometry) {
        FarmSignalRevision revision = new FarmSignalRevision(
                1L, status, position, geometry, Instant.now()
        );
        when(revisionService.ensureFarm(1L)).thenReturn(revision);
        return revision;
    }

    /** Livestock 14 on farm 1 driven only by the given ACTIVE alerts. */
    private LivestockSignal signalForLivestock14(List<AlertJpaEntity> alerts) {
        mockRevision(0L, 0L, 0L);
        Livestock livestock = new Livestock();
        livestock.setId(14L);
        livestock.setFarmId(1L);
        livestock.setLivestockCode("HKT14");
        when(livestockRepository.findByFarmId(1L)).thenReturn(List.of(livestock));
        when(alertRepository.findByFarmIdAndStatus(1L, "ACTIVE")).thenReturn(alerts);
        when(alertRepository.countActiveUnreadByLivestock(1L, 9L)).thenReturn(List.of());
        when(healthSnapshotRepository.findByFarmId(1L)).thenReturn(List.of());
        when(fenceRepository.findByFarmId(1L)).thenReturn(List.of());
        when(ioTQueryPort.findActiveDevicesByLivestockIds(any())).thenReturn(Map.of());
        return service.getLivestockSignals(1L, List.of(14L), "0", 9L).items().get(0);
    }

    private AlertJpaEntity jpaAlert(
            long id, AlertType type, Severity severity) {
        AlertJpaEntity alert = org.mockito.Mockito.mock(AlertJpaEntity.class);
        when(alert.getFarmId()).thenReturn(1L);
        when(alert.getLivestockId()).thenReturn(14L);
        when(alert.getFenceId()).thenReturn(null);
        when(alert.getDeviceId()).thenReturn(null);
        when(alert.getType()).thenReturn(type.name());
        when(alert.getSeverity()).thenReturn(severity.name());
        when(alert.getMessage()).thenReturn(type.name() + " alert");
        when(alert.getId()).thenReturn(id);
        when(alert.getSource()).thenReturn("AGENTIC_PLATFORM");
        return alert;
    }

    private void mockOneLivestockWithAiTemperatureAlert() {
        Livestock livestock = new Livestock();
        livestock.setId(14L);
        livestock.setFarmId(1L);
        livestock.setLivestockCode("HKT14");
        when(livestockRepository.findByFarmId(1L)).thenReturn(List.of(livestock));

        AlertJpaEntity alert = org.mockito.Mockito.mock(AlertJpaEntity.class);
        when(alert.getFarmId()).thenReturn(1L);
        when(alert.getLivestockId()).thenReturn(14L);
        when(alert.getFenceId()).thenReturn(null);
        when(alert.getDeviceId()).thenReturn(null);
        when(alert.getType()).thenReturn(com.smartlivestock.ranch.domain.model.AlertType.TEMPERATURE_ABNORMAL.name());
        when(alert.getSeverity()).thenReturn(com.smartlivestock.ranch.domain.model.Severity.CRITICAL.name());
        when(alert.getMessage()).thenReturn("AI temperature anomaly");
        when(alert.getId()).thenReturn(31L);
        when(alert.getSource()).thenReturn("AI");
        when(alertRepository.findByFarmIdAndStatus(1L, "ACTIVE")).thenReturn(List.of(alert));
        when(alertRepository.countActiveUnreadByLivestock(1L, 9L)).thenReturn(List.of(
                new SpringDataAlertRepository.LivestockUnreadCountProjection() {
                    @Override public Long getLivestockId() { return 14L; }
                    @Override public long getCnt() { return 1L; }
                }
        ));

        HealthSnapshot snapshot = new HealthSnapshot();
        snapshot.setLivestockId(14L);
        snapshot.setFarmId(1L);
        snapshot.setCurrentTemp(new BigDecimal("39.4"));
        snapshot.setTempStatus(TempStatus.CRITICAL);
        snapshot.setCurrentTempRecordedAt(Instant.now());
        snapshot.setCurrentTempSource("AGENTIC_PLATFORM");
        snapshot.setCurrentMotility(new BigDecimal("2.1"));
        snapshot.setMotilityStatus(com.smartlivestock.health.domain.model.MotilityStatus.NORMAL);
        snapshot.setCurrentMotilityRecordedAt(Instant.now());
        snapshot.setCurrentMotilitySource("AGENTIC_PLATFORM");
        snapshot.setAiAnomalyScore(new BigDecimal("0.820"));
        snapshot.setAiAnomalyType("circadian_disruption");
        snapshot.setAiAssessedAt(Instant.now());
        when(healthSnapshotRepository.findByFarmId(1L)).thenReturn(List.of(snapshot));

        when(fenceRepository.findByFarmId(1L)).thenReturn(List.of());
        when(ioTQueryPort.findActiveDevicesByLivestockIds(any())).thenReturn(Map.of());
    }
}
