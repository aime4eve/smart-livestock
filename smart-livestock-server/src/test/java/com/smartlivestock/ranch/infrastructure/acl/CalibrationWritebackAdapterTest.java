package com.smartlivestock.ranch.infrastructure.acl;

import com.smartlivestock.iot.domain.model.GpsLog;
import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.ranch.application.quality.DeviceGpsQualityRecomputeService;
import com.smartlivestock.ranch.application.quality.GpsQualityProperties;
import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Issue #141 Task 9: the admin STATIC check writeback — COMPLETED
 * ADMIN_SESSION row fields, the [5, 50] clamp, the frame gates (≥ 20 frames,
 * ≤ configured radius cut, null coordinates dropped) and the synchronous
 * recompute. Lifecycle plan Task 12 (spec §2.5): the radius cut reads the
 * configured {@code calibration-radius-m} (default 50, was a 100 m
 * compile-time constant).
 */
@ExtendWith(MockitoExtension.class)
class CalibrationWritebackAdapterTest {

    private static final Long DEVICE_ID = 7L;
    private static final Long FARM_ID = 5L;
    private static final Long LIVESTOCK_ID = 33L;
    /** RTK anchor (30.0, 120.0); pure-north displacement round-trips exactly
     *  through haversine (the lng cos-terms cancel for dLng = 0). */
    private static final double RTK_LAT = 30.0;
    private static final double RTK_LNG = 120.0;
    private static final double EARTH_RADIUS = 6_371_000.0;
    private static final double METERS_PER_DEG_LAT = Math.PI * EARTH_RADIUS / 180.0;

    private static final Instant STARTED_AT = Instant.parse("2026-12-18T02:00:00Z");
    private static final Instant ENDED_AT = Instant.parse("2026-12-18T03:00:00Z");

    @Mock
    private GpsLogRepository gpsLogRepository;
    @Mock
    private InstallationRepository installationRepository;
    @Mock
    private LivestockRepository livestockRepository;
    @Mock
    private DeviceCalibrationSessionRepository sessionRepository;
    @Mock
    private DeviceGpsQualityRecomputeService recomputeService;
    /** Plan Task 11: GNSS tiering; Mockito default false = LEGACY — the
     *  unfiltered writeback window every pre-Task-11 test asserts. */
    @Mock
    private com.smartlivestock.ranch.application.quality.GnssLinkTierService gnssLinkTierService;

    private CalibrationWritebackAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = adapter(new GpsQualityProperties());
    }

    private CalibrationWritebackAdapter adapter(GpsQualityProperties properties) {
        return new CalibrationWritebackAdapter(gpsLogRepository,
                installationRepository, livestockRepository, sessionRepository,
                recomputeService, properties, gnssLinkTierService);
    }

    /** The plan M-E rollback radius: today's tuned 50 m configured back to
     *  100 m (the former compile-time constant value). */
    private static GpsQualityProperties rollbackRadius100() {
        GpsQualityProperties properties = new GpsQualityProperties();
        properties.setCalibrationRadiusM(100.0);
        return properties;
    }

    // ── helpers ───────────────────────────────────────────────────────────

    /** Frame at exactly {@code distanceMeters} due north of the RTK point. */
    private static GpsLog frameAt(double distanceMeters) {
        BigDecimal lat = BigDecimal.valueOf(
                RTK_LAT + distanceMeters / METERS_PER_DEG_LAT);
        return new GpsLog(DEVICE_ID, lat, BigDecimal.valueOf(RTK_LNG),
                null, Instant.parse("2026-12-18T02:30:00Z"));
    }

    /** Same placement, but carrying hdop (a new-link / GNSS-tier frame). */
    private static GpsLog gnssFrameAt(double distanceMeters) {
        GpsLog frame = frameAt(distanceMeters);
        frame.setHdop(new BigDecimal("0.9"));
        return frame;
    }

    private static List<GpsLog> framesAt(double distanceMeters, int count) {
        List<GpsLog> frames = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            frames.add(frameAt(distanceMeters));
        }
        return frames;
    }

    private void givenFarmResolvable() {
        Installation installation = new Installation(DEVICE_ID, LIVESTOCK_ID, null);
        installation.setId(1L);
        when(installationRepository.findActiveByDeviceId(DEVICE_ID))
                .thenReturn(Optional.of(installation));
        Livestock livestock = new Livestock();
        livestock.setFarmId(FARM_ID);
        when(livestockRepository.findById(LIVESTOCK_ID))
                .thenReturn(Optional.of(livestock));
    }

    private DeviceCalibrationSession savedSession() {
        ArgumentCaptor<DeviceCalibrationSession> captor =
                ArgumentCaptor.forClass(DeviceCalibrationSession.class);
        verify(sessionRepository).save(captor.capture());
        return captor.getValue();
    }

    // ── happy path ────────────────────────────────────────────────────────

    @Nested
    class HappyPath {

        @Test
        void writesCompletedAdminSession_withRtkAsAnchorAndBasis_andRecomputes() {
            givenFarmResolvable();
            // 19 frames at 10 m + 1 at 30 m → sorted [10×19, 30],
            // nearest-rank P90: rank = ceil(0.9·20) = 18 → 18th value = 10.
            List<GpsLog> frames = new ArrayList<>(framesAt(10.0, 19));
            frames.add(frameAt(30.0));
            when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(
                    DEVICE_ID, STARTED_AT, ENDED_AT)).thenReturn(frames);
            when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            adapter.writeAdminStaticSession(DEVICE_ID,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    STARTED_AT, ENDED_AT);

            DeviceCalibrationSession session = savedSession();
            assertThat(session.getDeviceId()).isEqualTo(DEVICE_ID);
            assertThat(session.getFarmId()).isEqualTo(FARM_ID);
            assertThat(session.getAnchorLat()).isEqualByComparingTo(BigDecimal.valueOf(RTK_LAT));
            assertThat(session.getAnchorLng()).isEqualByComparingTo(BigDecimal.valueOf(RTK_LNG));
            // Admin anchor-ruler identity: the surveyed point IS the basis.
            assertThat(session.getBasisLat()).isEqualByComparingTo(BigDecimal.valueOf(RTK_LAT));
            assertThat(session.getBasisLng()).isEqualByComparingTo(BigDecimal.valueOf(RTK_LNG));
            assertThat(session.getStartedAt()).isEqualTo(STARTED_AT);
            // Retrospective: ended_at is the check window end, not write time.
            assertThat(session.getEndedAt()).isEqualTo(ENDED_AT);
            assertThat(session.getStatus()).isEqualTo("COMPLETED");
            assertThat(session.getSource()).isEqualTo("ADMIN_SESSION");
            assertThat(session.getFrameCount()).isEqualTo(20);
            assertThat(session.getEP90M()).isEqualByComparingTo(BigDecimal.valueOf(10.00));
            assertThat(session.getAbortReason()).isNull();
            verify(recomputeService).recompute(DEVICE_ID);
        }

        @Test
        void p90IsNearestRank_notInterpolated() {
            givenFarmResolvable();
            // 20 distinct-ish values: 10 × 9 m + 9 × 12 m + 1 × 45 m — all
            // inside the tuned 50 m radius. sorted: [9×10, 12×9, 45];
            // rank = ceil(0.9·20) = 18 → 12. Linear interpolation would
            // give 12 + ... up towards 45 at p95+ — this pins the method.
            List<GpsLog> frames = new ArrayList<>();
            frames.addAll(framesAt(9.0, 10));
            frames.addAll(framesAt(12.0, 9));
            frames.add(frameAt(45.0));
            when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(
                    DEVICE_ID, STARTED_AT, ENDED_AT)).thenReturn(frames);
            when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            adapter.writeAdminStaticSession(DEVICE_ID,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    STARTED_AT, ENDED_AT);

            assertThat(savedSession().getEP90M())
                    .isEqualByComparingTo(BigDecimal.valueOf(12.00));
        }
    }

    // ── Task 11 · GNSS-only writeback window (lifecycle spec §2.4) ────────

    @Nested
    class GnssOnlyWindow {

        /**
         * A GNSS-tier device's check window keeps hdop-bearing frames only —
         * hdop-less old-link frames are dropped BEFORE the near-point count,
         * so they can neither inflate the frame count nor the spread. The
         * tier is judged over the check window itself; no effective_since
         * bound applies (spec §2.6: the session window is its own evidence).
         */
        @Test
        void gnssTierDeviceWritesBackHdopFramesOnly() {
            givenFarmResolvable();
            when(gnssLinkTierService.filterAppliesOverGpsLogs(
                    eq(DEVICE_ID), eq(STARTED_AT), eq(ENDED_AT))).thenReturn(true);
            // 21 GNSS frames at 10 m pass; 10 hdop-less frames at 10 m are
            // dropped — frameCount proves the gate ran (31 unfiltered).
            List<GpsLog> frames = new ArrayList<>(framesAt(10.0, 10));
            frames.addAll(framesAt(10.0, 21).stream()
                    .map(f -> gnssFrameAt(10.0))
                    .toList());
            when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(
                    DEVICE_ID, STARTED_AT, ENDED_AT)).thenReturn(frames);
            when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            adapter.writeAdminStaticSession(DEVICE_ID,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    STARTED_AT, ENDED_AT);

            DeviceCalibrationSession session = savedSession();
            assertThat(session.getFrameCount()).isEqualTo(21);
            assertThat(session.getEP90M()).isEqualByComparingTo(BigDecimal.valueOf(10.00));
            verify(recomputeService).recompute(DEVICE_ID);
        }

        /** A LEGACY device (0 hdop frames in the check window — old firmware)
         * keeps every frame: the admin writeback is byte-for-byte intact. */
        @Test
        void legacyDeviceWritesBackEveryWindowFrame() {
            givenFarmResolvable();
            // Mockito default tier verdict: false (LEGACY). Mixed frame set
            // with none carrying hdop — exactly the old-firmware shape.
            List<GpsLog> frames = framesAt(10.0, 21);
            frames.addAll(framesAt(12.0, 9));
            when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(
                    DEVICE_ID, STARTED_AT, ENDED_AT)).thenReturn(frames);
            when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            adapter.writeAdminStaticSession(DEVICE_ID,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    STARTED_AT, ENDED_AT);

            assertThat(savedSession().getFrameCount()).isEqualTo(30);
            // Nearest-rank P90 of [10×21, 12×9]: rank = ceil(0.9·30) = 27 → 12.
            assertThat(savedSession().getEP90M())
                    .isEqualByComparingTo(BigDecimal.valueOf(12.00));
        }
    }

    // ── clamp [5, 50] ─────────────────────────────────────────────────────

    @Nested
    class Clamp {

        @Test
        void clampsBelowFiveUp_toFive() {
            givenFarmResolvable();
            when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(
                    DEVICE_ID, STARTED_AT, ENDED_AT)).thenReturn(framesAt(3.0, 20));
            when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            adapter.writeAdminStaticSession(DEVICE_ID,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    STARTED_AT, ENDED_AT);

            assertThat(savedSession().getEP90M())
                    .isEqualByComparingTo(BigDecimal.valueOf(5.00));
        }

        @Test
        void clampsAboveFiftyDown_toFifty() {
            givenFarmResolvable();
            // 80 m frames exceed the clamp ceiling but sit between the two
            // radii — collecting them needs the 100 m rollback radius
            // (lifecycle plan Task 12: the tuned default 50 m would cut
            // them before the clamp ever sees them).
            when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(
                    DEVICE_ID, STARTED_AT, ENDED_AT)).thenReturn(framesAt(80.0, 20));
            when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            adapter(rollbackRadius100()).writeAdminStaticSession(DEVICE_ID,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    STARTED_AT, ENDED_AT);

            assertThat(savedSession().getEP90M())
                    .isEqualByComparingTo(BigDecimal.valueOf(50.00));
        }
    }

    // ── frame gates ───────────────────────────────────────────────────────

    @Nested
    class FrameGates {

        @Test
        void fewerThanMinFrames_skipsWriteAndRecompute() {
            givenFarmResolvable();
            when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(
                    DEVICE_ID, STARTED_AT, ENDED_AT)).thenReturn(framesAt(10.0, 19));

            adapter.writeAdminStaticSession(DEVICE_ID,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    STARTED_AT, ENDED_AT);

            verify(sessionRepository, never()).save(any());
            verify(recomputeService, never()).recompute(any());
        }

        @Test
        void framesBeyondRadius_excludedFromCountAndSpread() {
            givenFarmResolvable();
            // 19 inside + 5 far outside even the 100 m rollback radius →
            // only 19 usable → skip.
            List<GpsLog> frames = new ArrayList<>(framesAt(10.0, 19));
            frames.addAll(framesAt(200.0, 5));
            when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(
                    DEVICE_ID, STARTED_AT, ENDED_AT)).thenReturn(frames);

            adapter.writeAdminStaticSession(DEVICE_ID,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    STARTED_AT, ENDED_AT);

            verify(sessionRepository, never()).save(any());
            verify(recomputeService, never()).recompute(any());
        }

        @Test
        void farFramesDoNotCountInWrittenFrameCount() {
            givenFarmResolvable();
            // 20 inside + 5 far → written with exactly the in-radius count.
            List<GpsLog> frames = new ArrayList<>(framesAt(10.0, 20));
            frames.addAll(framesAt(200.0, 5));
            when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(
                    DEVICE_ID, STARTED_AT, ENDED_AT)).thenReturn(frames);
            when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            adapter.writeAdminStaticSession(DEVICE_ID,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    STARTED_AT, ENDED_AT);

            assertThat(savedSession().getFrameCount()).isEqualTo(20);
        }

        @Test
        void nullCoordinateFrames_excluded() {
            givenFarmResolvable();
            List<GpsLog> frames = new ArrayList<>(framesAt(10.0, 20));
            frames.add(new GpsLog(DEVICE_ID, null, null, null,
                    Instant.parse("2026-12-18T02:40:00Z")));
            when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(
                    DEVICE_ID, STARTED_AT, ENDED_AT)).thenReturn(frames);
            when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            adapter.writeAdminStaticSession(DEVICE_ID,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    STARTED_AT, ENDED_AT);

            assertThat(savedSession().getFrameCount()).isEqualTo(20);
        }
    }

    // ── Task 12 · writeback radius reads the configured value (spec §2.5) ──

    /**
     * Acceptance 10 (admin-writeback leg, review P-j), the radius variable
     * isolated: a FIXED check window — same frames, same timestamps, 12 at
     * ~34.43 m (the grazing contamination distance from the field report)
     * and 12 at ~60 m, between the two radii. The 100 m rollback radius
     * collects all 24 frames into the spread.
     */
    @Test
    void rollbackRadius100CollectsEveryWindowFrame() {
        givenFarmResolvable();
        when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(
                DEVICE_ID, STARTED_AT, ENDED_AT)).thenReturn(mixedRadiusFixture());
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        adapter(rollbackRadius100()).writeAdminStaticSession(DEVICE_ID,
                BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                STARTED_AT, ENDED_AT);

        assertThat(savedSession().getFrameCount()).isEqualTo(24);
        verify(recomputeService).recompute(DEVICE_ID);
    }

    /** The identical window at the tuned default 50 m: the 60 m frames
     *  leave the near-point set — 12 &lt; 20 → the writeback skips. */
    @Test
    void defaultRadius50DropsTheBetweenRadiusFrames() {
        givenFarmResolvable();
        when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(
                DEVICE_ID, STARTED_AT, ENDED_AT)).thenReturn(mixedRadiusFixture());

        adapter.writeAdminStaticSession(DEVICE_ID,
                BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                STARTED_AT, ENDED_AT);

        verify(sessionRepository, never()).save(any());
        verify(recomputeService, never()).recompute(any());
    }

    /** The frozen radius-isolation window: 12 × ~34.43 m + 12 × ~60 m. */
    private static List<GpsLog> mixedRadiusFixture() {
        List<GpsLog> frames = new ArrayList<>(framesAt(34.43, 12));
        frames.addAll(framesAt(60.0, 12));
        return frames;
    }

    /**
     * The 34.43 m contamination point sits INSIDE the tuned 50 m radius —
     * the radius cut alone cannot remove it (plan acceptance-10 note). 20
     * such frames still write back at the default radius; weeding them out
     * is the sliding-window/time-window business (Task 9), out of scope
     * here.
     */
    @Test
    void contaminationInsideTheDefaultRadiusStillWritesBack() {
        givenFarmResolvable();
        when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(
                DEVICE_ID, STARTED_AT, ENDED_AT)).thenReturn(framesAt(34.43, 20));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        adapter.writeAdminStaticSession(DEVICE_ID,
                BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                STARTED_AT, ENDED_AT);

        assertThat(savedSession().getFrameCount()).isEqualTo(20);
        verify(recomputeService).recompute(DEVICE_ID);
    }

    // ── skips ─────────────────────────────────────────────────────────────

    @Nested
    class Skips {

        @Test
        void noActiveInstallation_skipsWrite() {
            when(installationRepository.findActiveByDeviceId(DEVICE_ID))
                    .thenReturn(Optional.empty());

            adapter.writeAdminStaticSession(DEVICE_ID,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    STARTED_AT, ENDED_AT);

            // Farm resolution precedes the frame query — no window read.
            verify(gpsLogRepository, never()).findByDeviceIdAndRecordedAtBetween(
                    any(), any(), any());
            verify(sessionRepository, never()).save(any());
            verify(recomputeService, never()).recompute(any());
        }

        @Test
        void livestockMissing_skipsWrite() {
            Installation installation = new Installation(DEVICE_ID, LIVESTOCK_ID, null);
            installation.setId(1L);
            when(installationRepository.findActiveByDeviceId(DEVICE_ID))
                    .thenReturn(Optional.of(installation));
            when(livestockRepository.findById(LIVESTOCK_ID)).thenReturn(Optional.empty());

            adapter.writeAdminStaticSession(DEVICE_ID,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    STARTED_AT, ENDED_AT);

            verify(gpsLogRepository, never()).findByDeviceIdAndRecordedAtBetween(
                    any(), any(), any());
            verify(sessionRepository, never()).save(any());
            verify(recomputeService, never()).recompute(any());
        }

        @Test
        void degenerateWindow_skipsWithoutQuerying() {
            adapter.writeAdminStaticSession(DEVICE_ID,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    ENDED_AT, STARTED_AT); // inverted window

            verify(sessionRepository, never()).save(any());
            verify(recomputeService, never()).recompute(any());
            verify(gpsLogRepository, never()).findByDeviceIdAndRecordedAtBetween(
                    any(), any(), any());
        }

        @Test
        void nullDevice_skips() {
            adapter.writeAdminStaticSession(null,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    STARTED_AT, ENDED_AT);

            verify(sessionRepository, never()).save(any());
            verify(recomputeService, never()).recompute(any());
        }

        @Test
        void emptyWindow_skipsWrite() {
            givenFarmResolvable();
            when(gpsLogRepository.findByDeviceIdAndRecordedAtBetween(
                    eq(DEVICE_ID), eq(STARTED_AT), eq(ENDED_AT))).thenReturn(List.of());

            adapter.writeAdminStaticSession(DEVICE_ID,
                    BigDecimal.valueOf(RTK_LAT), BigDecimal.valueOf(RTK_LNG),
                    STARTED_AT, ENDED_AT);

            verify(sessionRepository, never()).save(any());
            verify(recomputeService, never()).recompute(any());
        }
    }
}
