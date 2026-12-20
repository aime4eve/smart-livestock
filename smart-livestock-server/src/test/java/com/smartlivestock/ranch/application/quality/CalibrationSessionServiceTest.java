package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.application.dto.CalibrationSessionDto;
import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.ranch.domain.port.dto.TrackDraftPoint;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Issue #141 Task 7: calibration session lifecycle — create gate, lazy TTL /
 * left-anchor rulings, finish completeness and the synchronous recompute.
 * Lifecycle plan 2026-12-19 Task 4 extends the create gate: unbound ACTIVE
 * devices may calibrate (OQ1 option A) and cross-tenant devices answer 404
 * (review ISS-08).
 */
@ExtendWith(MockitoExtension.class)
class CalibrationSessionServiceTest {

    private static final Long SESSION_ID = 99L;
    private static final Long DEVICE_ID = 7L;
    private static final Long FARM_ID = 5L;
    private static final Long TENANT_ID = 42L;
    /** Anchor: (30.0, 120.0). 0.0002 deg lat ≈ 22 m; 0.0005 deg ≈ 56 m. */
    private static final double ANCHOR_LAT = 30.0;
    private static final double ANCHOR_LNG = 120.0;

    @Mock
    private DeviceCalibrationSessionRepository sessionRepository;
    @Mock
    private IoTQueryPort iotQueryPort;
    @Mock
    private DeviceGpsQualityRecomputeService recomputeService;
    @Mock
    private IdentityQueryPort identityQueryPort;
    /** Plan Task 11: GNSS tiering; Mockito default false = LEGACY session —
     *  the unfiltered liveStats read every pre-Task-11 test asserts. */
    @Mock
    private GnssLinkTierService gnssLinkTierService;

    // ── create ────────────────────────────────────────────────────────────

    @Test
    void create_happyPath_persistsInProgressRancherSession() {
        stubTenantAffinity(TENANT_ID);
        when(iotQueryPort.findDeviceLifecycleStatus(DEVICE_ID))
                .thenReturn(Optional.of("ACTIVE"));
        when(sessionRepository.findTopByDeviceIdAndStatusOrderByStartedAtDesc(
                DEVICE_ID, "IN_PROGRESS")).thenReturn(Optional.empty());
        when(sessionRepository.save(any())).thenAnswer(inv -> {
            DeviceCalibrationSession saved = inv.getArgument(0);
            saved.setId(SESSION_ID);
            return saved;
        });

        CalibrationSessionDto dto = service().create(
                FARM_ID, DEVICE_ID,
                BigDecimal.valueOf(ANCHOR_LAT), BigDecimal.valueOf(ANCHOR_LNG), 11L);

        assertThat(dto.id()).isEqualTo(SESSION_ID);
        assertThat(dto.status()).isEqualTo("IN_PROGRESS");
        assertThat(dto.source()).isEqualTo("RANCHER_SESSION");
        assertThat(dto.farmId()).isEqualTo(FARM_ID);
        assertThat(dto.frameCount()).isZero();
        verify(sessionRepository).save(any(DeviceCalibrationSession.class));
    }

    /**
     * Task 4 / OQ1 option A: an ACTIVE device without any installation is
     * now the intended calibrate-before-bind flow — the session row carries
     * the path farmId and the gate never consults the installation.
     */
    @Test
    void create_unboundActiveDevice_allowedWithFarmIdFromPath() {
        stubTenantAffinity(TENANT_ID);
        when(iotQueryPort.findDeviceLifecycleStatus(DEVICE_ID))
                .thenReturn(Optional.of("ACTIVE"));
        when(sessionRepository.findTopByDeviceIdAndStatusOrderByStartedAtDesc(
                DEVICE_ID, "IN_PROGRESS")).thenReturn(Optional.empty());
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CalibrationSessionDto dto = service().create(
                FARM_ID, DEVICE_ID,
                BigDecimal.valueOf(ANCHOR_LAT), BigDecimal.valueOf(ANCHOR_LNG), 11L);

        assertThat(dto.farmId()).isEqualTo(FARM_ID);
        org.mockito.ArgumentCaptor<DeviceCalibrationSession> captor =
                org.mockito.ArgumentCaptor.forClass(DeviceCalibrationSession.class);
        verify(sessionRepository).save(captor.capture());
        assertThat(captor.getValue().getFarmId()).isEqualTo(FARM_ID);
        assertThat(captor.getValue().getDeviceId()).isEqualTo(DEVICE_ID);
        // The release: the gate must not depend on an installation at all.
        verify(iotQueryPort, never()).findActiveInstallation(any());
    }

    @Test
    void create_deviceNotActive_rejectedWith409Code() {
        stubTenantAffinity(TENANT_ID);
        when(iotQueryPort.findDeviceLifecycleStatus(DEVICE_ID))
                .thenReturn(Optional.of("DISABLED"));

        assertThatThrownBy(() -> service().create(
                FARM_ID, DEVICE_ID,
                BigDecimal.valueOf(ANCHOR_LAT), BigDecimal.valueOf(ANCHOR_LNG), 11L))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo(ErrorCode.DEVICE_NOT_ACTIVE);
                    assertThat(ex.getMessage()).isEqualTo("error.calibrationDeviceInvalid");
                });
        verify(sessionRepository, never()).save(any());
    }

    /**
     * Review ISS-08: a device of another tenant must not get a session row
     * under this farm — 404 like requireDeviceInTenant, no existence leak.
     */
    @Test
    void create_crossTenantDevice_rejectedWith404() {
        stubForeignDevice();
        when(iotQueryPort.findDeviceLifecycleStatus(DEVICE_ID))
                .thenReturn(Optional.of("ACTIVE"));

        assertThatThrownBy(() -> service().create(
                FARM_ID, DEVICE_ID,
                BigDecimal.valueOf(ANCHOR_LAT), BigDecimal.valueOf(ANCHOR_LNG), 11L))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
                    assertThat(ex.getMessage()).isEqualTo("error.deviceNotFound");
                });
        verify(sessionRepository, never()).save(any());
    }

    /**
     * Gate ordering pin: the tenant gate fires BEFORE the ACTIVE gate, so a
     * foreign device never reveals its lifecycle state (it answers the same
     * 404 whether active or not).
     */
    @Test
    void create_crossTenantDisabledDevice_answersSame404() {
        stubForeignDevice();
        when(iotQueryPort.findDeviceLifecycleStatus(DEVICE_ID))
                .thenReturn(Optional.of("DISABLED"));

        assertThatThrownBy(() -> service().create(
                FARM_ID, DEVICE_ID,
                BigDecimal.valueOf(ANCHOR_LAT), BigDecimal.valueOf(ANCHOR_LNG), 11L))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
                    assertThat(ex.getMessage()).isEqualTo("error.deviceNotFound");
                });
        verify(sessionRepository, never()).save(any());
    }

    /** Unknown device keeps the legacy DEVICE_NOT_ACTIVE answer. */
    @Test
    void create_unknownDevice_rejectedAsNotActive() {
        when(iotQueryPort.findDeviceLifecycleStatus(DEVICE_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().create(
                FARM_ID, DEVICE_ID,
                BigDecimal.valueOf(ANCHOR_LAT), BigDecimal.valueOf(ANCHOR_LNG), 11L))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo(ErrorCode.DEVICE_NOT_ACTIVE);
                    assertThat(ex.getMessage()).isEqualTo("error.calibrationDeviceInvalid");
                });
        verify(sessionRepository, never()).save(any());
    }

    @Test
    void create_duplicateInProgress_conflict() {
        stubTenantAffinity(TENANT_ID);
        when(iotQueryPort.findDeviceLifecycleStatus(DEVICE_ID))
                .thenReturn(Optional.of("ACTIVE"));
        when(sessionRepository.findTopByDeviceIdAndStatusOrderByStartedAtDesc(
                DEVICE_ID, "IN_PROGRESS"))
                .thenReturn(Optional.of(session(Instant.now().minusSeconds(60))));

        assertThatThrownBy(() -> service().create(
                FARM_ID, DEVICE_ID,
                BigDecimal.valueOf(ANCHOR_LAT), BigDecimal.valueOf(ANCHOR_LNG), 11L))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                    assertThat(ex.getMessage()).isEqualTo("error.calibrationSessionConflict");
                });
        verify(sessionRepository, never()).save(any());
    }

    // ── getDetail ─────────────────────────────────────────────────────────

    @Test
    void getDetail_inProgress_returnsLiveStatisticsWithoutPersisting() {
        Instant startedAt = Instant.now().minusSeconds(300);
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session(startedAt)));
        when(iotQueryPort.findTrackPoints(eq(DEVICE_ID), any(), any(), eq(false)))
                .thenReturn(frames(21, 0.0002, 0.0, startedAt));

        CalibrationSessionDto dto = service().getDetail(FARM_ID, SESSION_ID);

        assertThat(dto.status()).isEqualTo("IN_PROGRESS");
        assertThat(dto.frameCount()).isEqualTo(21);
        // 0.0002 deg latitude ≈ 22 m from the anchor.
        assertThat(dto.basisLat()).isEqualByComparingTo(BigDecimal.valueOf(30.0002));
        assertThat(dto.anchorDistanceM()).isBetween(20.0, 25.0);
        // Identical frames → zero raw spread.
        assertThat(dto.scatterP90M()).isCloseTo(0.0, org.assertj.core.data.Offset.offset(0.5));
        verify(sessionRepository, never()).save(any());
    }

    /**
     * Lifecycle plan Task 12: the keep-in gauge needs a collect radius
     * STRICTLY beyond it to be reachable — with the tuned default 50 m the
     * radius cut already keeps every collected frame inside the gauge, so
     * this ruling is exercised at the 100 m rollback radius (configurable,
     * plan milestone M-E), where 56 m frames are collected yet drift past
     * the gauge.
     */
    @Test
    void getDetail_medianBeyondAnchorRadius_autoAbandonsWithLeftAnchorRadius() {
        Instant startedAt = Instant.now().minusSeconds(300);
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session(startedAt)));
        // 0.0005 deg ≈ 56 m: collected (≤ the 100 m rollback radius) but
        // median beyond the 50 m gauge.
        when(iotQueryPort.findTrackPoints(eq(DEVICE_ID), any(), any(), eq(false)))
                .thenReturn(frames(21, 0.0005, 0.0, startedAt));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CalibrationSessionDto dto = service(rollbackRadius100()).getDetail(FARM_ID, SESSION_ID);

        assertThat(dto.status()).isEqualTo("ABANDONED");
        assertThat(dto.abortReason()).isEqualTo("LEFT_ANCHOR_RADIUS");
        assertThat(dto.endedAt()).isNotNull();
        assertThat(dto.frameCount()).isEqualTo(21);
        org.mockito.ArgumentCaptor<DeviceCalibrationSession> captor =
                org.mockito.ArgumentCaptor.forClass(DeviceCalibrationSession.class);
        verify(sessionRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo("ABANDONED");
        assertThat(captor.getValue().getAbortReason()).isEqualTo("LEFT_ANCHOR_RADIUS");
    }

    @Test
    void getDetail_ttlExpired_lazyAbandonWithSessionTimeout() {
        Instant startedAt = Instant.now().minusSeconds(25 * 3600);
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session(startedAt)));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CalibrationSessionDto dto = service().getDetail(FARM_ID, SESSION_ID);

        assertThat(dto.status()).isEqualTo("ABANDONED");
        assertThat(dto.abortReason()).isEqualTo("SESSION_TIMEOUT");
        verify(iotQueryPort, never()).findTrackPoints(any(), any(), any(), anyBoolean());
        verify(sessionRepository).save(any(DeviceCalibrationSession.class));
    }

    @Test
    void getDetail_unknownOrForeignSession_notFound() {
        DeviceCalibrationSession foreign = session(Instant.now());
        foreign.setFarmId(6L);
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service().getDetail(FARM_ID, SESSION_ID))
                .isInstanceOf(ApiException.class)
                .hasMessage("error.calibrationSessionNotFound");

        // Unknown id → same answer (no existence leak); the 404 lookup hits
        // Mockito's default empty Optional, no extra stubbing needed.
        assertThatThrownBy(() -> service().getDetail(FARM_ID, 404L))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
    }

    // ── finish ────────────────────────────────────────────────────────────

    @Test
    void finish_enoughFrames_completesClampsP90AndRecomputesSynchronously() {
        Instant startedAt = Instant.now().minusSeconds(300);
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session(startedAt)));
        // Identical frames: raw spread 0 → clamped to the 5 m floor.
        when(iotQueryPort.findTrackPoints(eq(DEVICE_ID), any(), any(), eq(false)))
                .thenReturn(frames(21, 0.0002, 0.0, startedAt));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CalibrationSessionDto dto = service().finish(FARM_ID, SESSION_ID);

        assertThat(dto.status()).isEqualTo("COMPLETED");
        assertThat(dto.frameCount()).isEqualTo(21);
        assertThat(dto.basisLat()).isEqualByComparingTo(BigDecimal.valueOf(30.0002));
        // Clamp floor: raw P90 0 → 5.00.
        assertThat(dto.eP90M()).isEqualByComparingTo(BigDecimal.valueOf(5.00));
        assertThat(dto.endedAt()).isNotNull();
        assertThat(dto.abortReason()).isNull();
        org.mockito.ArgumentCaptor<DeviceCalibrationSession> captor =
                org.mockito.ArgumentCaptor.forClass(DeviceCalibrationSession.class);
        verify(sessionRepository).save(captor.capture());
        assertThat(captor.getValue().getEP90M()).isEqualByComparingTo(BigDecimal.valueOf(5.00));
        // §5.6 single authority: synchronous recompute, same call frame.
        verify(recomputeService).recompute(DEVICE_ID);
    }

    @Test
    void finish_notEnoughFrames_insufficientWithoutRecompute() {
        Instant startedAt = Instant.now().minusSeconds(300);
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session(startedAt)));
        when(iotQueryPort.findTrackPoints(eq(DEVICE_ID), any(), any(), eq(false)))
                .thenReturn(frames(19, 0.0002, 0.0, startedAt));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CalibrationSessionDto dto = service().finish(FARM_ID, SESSION_ID);

        assertThat(dto.status()).isEqualTo("INSUFFICIENT");
        assertThat(dto.abortReason()).isEqualTo("FRAMES_INSUFFICIENT");
        assertThat(dto.eP90M()).isNull();
        assertThat(dto.frameCount()).isEqualTo(19);
        verify(recomputeService, never()).recompute(any());
    }

    /**
     * Task 4 item 3: an unbound device's session finishes through the same
     * carrier — the COMPLETED row is persisted with the clamped e_p90 and
     * the synchronous recompute makes the resolver priority-1 value take
     * effect (no installation dependency anywhere on the finish path).
     */
    @Test
    void finish_unboundDevice_completesAndRecomputes() {
        Instant startedAt = Instant.now().minusSeconds(300);
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session(startedAt)));
        when(iotQueryPort.findTrackPoints(eq(DEVICE_ID), any(), any(), eq(false)))
                .thenReturn(frames(21, 0.0002, 0.0, startedAt));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CalibrationSessionDto dto = service().finish(FARM_ID, SESSION_ID);

        assertThat(dto.status()).isEqualTo("COMPLETED");
        assertThat(dto.eP90M()).isEqualByComparingTo(BigDecimal.valueOf(5.00));
        org.mockito.ArgumentCaptor<DeviceCalibrationSession> captor =
                org.mockito.ArgumentCaptor.forClass(DeviceCalibrationSession.class);
        verify(sessionRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo("COMPLETED");
        assertThat(captor.getValue().getEP90M()).isEqualByComparingTo(BigDecimal.valueOf(5.00));
        // The resolver carrier fires for the unbound device too.
        verify(recomputeService).recompute(DEVICE_ID);
        verify(iotQueryPort, never()).findActiveInstallation(any());
    }

    @Test
    void finish_leftAnchorRadius_beforeFinish_conflict409() {
        Instant startedAt = Instant.now().minusSeconds(300);
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session(startedAt)));
        when(iotQueryPort.findTrackPoints(eq(DEVICE_ID), any(), any(), eq(false)))
                .thenReturn(frames(21, 0.0005, 0.0, startedAt));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Same reachability condition as the getDetail variant above: the
        // gauge ruling runs at the 100 m rollback radius.
        assertThatThrownBy(() -> service(rollbackRadius100()).finish(FARM_ID, SESSION_ID))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                    assertThat(ex.getMessage()).isEqualTo("error.calibrationSessionNotFinishable");
                });
        // The lazy ruling fired first: the row is ABANDONED, never COMPLETED.
        org.mockito.ArgumentCaptor<DeviceCalibrationSession> captor =
                org.mockito.ArgumentCaptor.forClass(DeviceCalibrationSession.class);
        verify(sessionRepository).save(captor.capture());
        assertThat(captor.getValue().getAbortReason()).isEqualTo("LEFT_ANCHOR_RADIUS");
        verify(recomputeService, never()).recompute(any());
    }

    @Test
    void finish_alreadyTerminalSession_conflict409() {
        DeviceCalibrationSession abandoned = session(Instant.now().minusSeconds(60));
        abandoned.setStatus("ABANDONED");
        abandoned.setAbortReason("MANUAL");
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(abandoned));

        assertThatThrownBy(() -> service().finish(FARM_ID, SESSION_ID))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                    assertThat(ex.getMessage()).isEqualTo("error.calibrationSessionNotFinishable");
                });
        verifyNoInteractions(recomputeService);
        verify(sessionRepository, never()).save(any());
    }

    // ── Task 11 · GNSS-only liveStats gating (lifecycle spec §2.4) ────────

    /**
     * A GNSS-tier session (≥1 hdop frame inside the session window, ISS-06)
     * reads its live statistics through the presence gate — the flag rides
     * on the port call so hdop-less old-link frames cannot join the cluster.
     * No effective_since bound is consulted anywhere (spec §2.6: the session
     * window is its own trust evidence).
     */
    @Test
    void gnssTierSessionReadsLiveStatsThroughTheHdopGate() {
        Instant startedAt = Instant.now().minusSeconds(300);
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session(startedAt)));
        when(gnssLinkTierService.filterAppliesOverGpsLogs(
                eq(DEVICE_ID), eq(startedAt), any())).thenReturn(true);
        when(iotQueryPort.findTrackPoints(eq(DEVICE_ID), any(), any(), eq(true)))
                .thenReturn(frames(21, 0.0002, 0.0, startedAt));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CalibrationSessionDto dto = service().finish(FARM_ID, SESSION_ID);

        assertThat(dto.status()).isEqualTo("COMPLETED");
        assertThat(dto.frameCount()).isEqualTo(21);
        verify(iotQueryPort).findTrackPoints(eq(DEVICE_ID), any(), any(), eq(true));
        verify(iotQueryPort, never()).findTrackPoints(eq(DEVICE_ID), any(), any(), eq(false));
    }

    /**
     * 验收 8②（老固件会话豁免）: a LEGACY session — zero hdop frames in the
     * window, old firmware — passes {@code gnssOnlyFrames=false} and the
     * whole finish chain (cluster, clamp, synchronous recompute) runs
     * byte-for-byte as before. Calibration never depends on hdop.
     */
    @Test
    void legacyFirmwareSessionCalibratesUninterruptedWithoutHdop() {
        Instant startedAt = Instant.now().minusSeconds(300);
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session(startedAt)));
        // Mockito default tier verdict: false (LEGACY). The unfiltered
        // 4-arg read carries the hdop-less old-firmware frames.
        when(iotQueryPort.findTrackPoints(eq(DEVICE_ID), any(), any(), eq(false)))
                .thenReturn(frames(21, 0.0002, 0.0, startedAt));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CalibrationSessionDto dto = service().finish(FARM_ID, SESSION_ID);

        assertThat(dto.status()).isEqualTo("COMPLETED");
        assertThat(dto.frameCount()).isEqualTo(21);
        assertThat(dto.eP90M()).isEqualByComparingTo(BigDecimal.valueOf(5.00));
        verify(iotQueryPort).findTrackPoints(eq(DEVICE_ID), any(), any(), eq(false));
        verify(iotQueryPort, never()).findTrackPoints(eq(DEVICE_ID), any(), any(), eq(true));
        verify(recomputeService).recompute(DEVICE_ID);
    }

    // ── Task 12 · session collect radius reads the configured value ───────

    /**
     * Spec §2.5 / acceptance 10 (session leg, review P-j): the collect
     * radius reads the SAME configured value as the point detector and the
     * admin writeback. Fixed frame set (56 m frames), only the radius moves:
     * default 50 m cuts the frames out of the cluster — the live statistics
     * stay empty instead of auto-abandoning — while the 100 m rollback
     * radius collects them (the gauge ruling above). The 34.43 m grazing
     * contamination distance from the field report sits INSIDE 50 m, so the
     * radius cut alone cannot remove it — that is the sliding-window
     * legibility (Task 9), deliberately not asserted here.
     */
    @Test
    void collectRadiusFollowsTheConfiguredValue() {
        Instant startedAt = Instant.now().minusSeconds(300);
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session(startedAt)));
        when(iotQueryPort.findTrackPoints(eq(DEVICE_ID), any(), any(), eq(false)))
                .thenReturn(frames(21, 0.0005, 0.0, startedAt));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Default radius 50: 56 m frames never join the cluster → empty
        // stats, no gauge ruling, session stays IN_PROGRESS with 0 frames.
        CalibrationSessionDto atDefault = service().getDetail(FARM_ID, SESSION_ID);
        assertThat(atDefault.frameCount()).isZero();
        assertThat(atDefault.basisLat()).isNull();
        assertThat(atDefault.status()).isEqualTo("IN_PROGRESS");

        // Rollback radius 100: the identical frame set is collected.
        CalibrationSessionDto atRollback = service(rollbackRadius100())
                .getDetail(FARM_ID, SESSION_ID);
        assertThat(atRollback.frameCount()).isEqualTo(21);
        assertThat(atRollback.status()).isEqualTo("ABANDONED");
    }

    // ── abandon ───────────────────────────────────────────────────────────

    @Test
    void abandon_inProgress_marksManualWithLiveFrameCount() {
        Instant startedAt = Instant.now().minusSeconds(300);
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session(startedAt)));
        when(iotQueryPort.findTrackPoints(eq(DEVICE_ID), any(), any(), eq(false)))
                .thenReturn(frames(21, 0.0002, 0.0, startedAt));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CalibrationSessionDto dto = service().abandon(FARM_ID, SESSION_ID);

        assertThat(dto.status()).isEqualTo("ABANDONED");
        assertThat(dto.abortReason()).isEqualTo("MANUAL");
        assertThat(dto.endedAt()).isNotNull();
        assertThat(dto.frameCount()).isEqualTo(21);
        verify(recomputeService, never()).recompute(any());
    }

    @Test
    void abandon_afterTtlExpired_keepsSessionTimeoutReason() {
        DeviceCalibrationSession stale = session(Instant.now().minusSeconds(25 * 3600));
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(stale));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CalibrationSessionDto dto = service().abandon(FARM_ID, SESSION_ID);

        // Lazy TTL ruling wins over MANUAL: the row never claimed fresh frames.
        assertThat(dto.abortReason()).isEqualTo("SESSION_TIMEOUT");
        verify(sessionRepository).save(any(DeviceCalibrationSession.class));
    }

    // ── helpers ───────────────────────────────────────────────────────────

    private CalibrationSessionService service() {
        return service(new GpsQualityProperties());
    }

    private CalibrationSessionService service(GpsQualityProperties properties) {
        return new CalibrationSessionService(
                sessionRepository, iotQueryPort, properties,
                recomputeService, identityQueryPort, gnssLinkTierService);
    }

    /** The plan M-E rollback radius: today's tuned 50 m configured back to
     *  100 m — also the only regime where the keep-in gauge is reachable. */
    private static GpsQualityProperties rollbackRadius100() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setCalibrationRadiusM(100.0);
        return properties;
    }

    /** Path farm belongs to {@code tenantId}; the device matches it. */
    private void stubTenantAffinity(Long tenantId) {
        when(iotQueryPort.findDeviceTenantId(DEVICE_ID)).thenReturn(Optional.of(tenantId));
        when(identityQueryPort.findFarmById(FARM_ID)).thenReturn(Optional.of(
                new FarmInfo(FARM_ID, tenantId, "Farm", null, null)));
    }

    /** Device of a different tenant than the path farm (review ISS-08). */
    private void stubForeignDevice() {
        when(iotQueryPort.findDeviceTenantId(DEVICE_ID))
                .thenReturn(Optional.of(TENANT_ID + 1));
        when(identityQueryPort.findFarmById(FARM_ID)).thenReturn(Optional.of(
                new FarmInfo(FARM_ID, TENANT_ID, "Farm", null, null)));
    }

    /** IN_PROGRESS session anchored at (30, 120) belonging to the test farm. */
    private static DeviceCalibrationSession session(Instant startedAt) {
        DeviceCalibrationSession session = new DeviceCalibrationSession();
        session.setId(SESSION_ID);
        session.setDeviceId(DEVICE_ID);
        session.setFarmId(FARM_ID);
        session.setAnchorLat(BigDecimal.valueOf(ANCHOR_LAT));
        session.setAnchorLng(BigDecimal.valueOf(ANCHOR_LNG));
        session.setStartedAt(startedAt);
        session.setStatus("IN_PROGRESS");
        session.setFrameCount(0);
        session.setSource("RANCHER_SESSION");
        session.setCreatedAt(startedAt);
        return session;
    }

    /**
     * {@code count} identical frames offset from the anchor. Identical
     * coordinates keep the median and the spread deterministic.
     */
    private static List<TrackDraftPoint> frames(int count, double latOffset,
                                                double lngOffset, Instant from) {
        List<TrackDraftPoint> points = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            points.add(new TrackDraftPoint(
                    BigDecimal.valueOf(ANCHOR_LAT + latOffset),
                    BigDecimal.valueOf(ANCHOR_LNG + lngOffset),
                    null,
                    from.plusSeconds(i * 60L)));
        }
        return points;
    }
}
