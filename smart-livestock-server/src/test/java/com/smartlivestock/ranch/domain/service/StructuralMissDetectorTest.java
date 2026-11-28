package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.TrackDraftPoint;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Structural-miss attribution (spec §6.5): a MISS is structural only when the
 * animal was observed inside a *different* active fence during the pairing
 * window. The site fence is excluded, inactive fences never count.
 */
@ExtendWith(MockitoExtension.class)
class StructuralMissDetectorTest {

    private static final Long FARM_ID = 7L;
    private static final Long SITE_FENCE_ID = 11L;
    private static final Long OTHER_FENCE_ID = 12L;
    private static final Long LIVESTOCK_ID = 2101L;
    private static final Instant FROM = Instant.parse("2026-11-27T06:00:00Z");
    private static final Instant TO = FROM.plusSeconds(90);

    @Mock
    private FenceRepository fenceRepository;
    @Mock
    private IoTQueryPort iotQueryPort;

    private StructuralMissDetector detector;

    @BeforeEach
    void setUp() {
        detector = new StructuralMissDetector(fenceRepository, iotQueryPort);
    }

    @Test
    void gpsPointInsideAnotherActiveFenceMakesTheMissStructural() {
        when(fenceRepository.findByFarmId(FARM_ID))
                .thenReturn(List.of(siteFence(), otherFence(true)));
        when(iotQueryPort.findGpsPointsByLivestockId(LIVESTOCK_ID, FROM, TO))
                .thenReturn(List.of(point(30.0105, 120.0105)));

        assertThat(detector.isStructuralMiss(session(), event())).isTrue();
    }

    @Test
    void gpsPointOnlyInsideTheSiteFenceStaysAnAlgorithmMiss() {
        when(fenceRepository.findByFarmId(FARM_ID))
                .thenReturn(List.of(siteFence(), farAwayFence()));
        // Same coordinates as the site fence: excluded from the structural test.
        when(iotQueryPort.findGpsPointsByLivestockId(LIVESTOCK_ID, FROM, TO))
                .thenReturn(List.of(point(30.0005, 120.0005)));

        assertThat(detector.isStructuralMiss(session(), event())).isFalse();
    }

    @Test
    void gpsPointOutsideEveryFenceStaysAnAlgorithmMiss() {
        when(fenceRepository.findByFarmId(FARM_ID))
                .thenReturn(List.of(siteFence(), otherFence(true)));
        when(iotQueryPort.findGpsPointsByLivestockId(LIVESTOCK_ID, FROM, TO))
                .thenReturn(List.of(point(30.5000, 120.5000)));

        assertThat(detector.isStructuralMiss(session(), event())).isFalse();
    }

    @Test
    void inactiveNeighbourFenceNeverCounts() {
        when(fenceRepository.findByFarmId(FARM_ID))
                .thenReturn(List.of(siteFence(), otherFence(false)));

        assertThat(detector.isStructuralMiss(session(), event())).isFalse();

        verify(iotQueryPort, never()).findGpsPointsByLivestockId(anyLong(), any(), any());
    }

    @Test
    void noGpsPointsMeansNoStructuralEvidence() {
        when(fenceRepository.findByFarmId(FARM_ID))
                .thenReturn(List.of(siteFence(), otherFence(true)));
        when(iotQueryPort.findGpsPointsByLivestockId(LIVESTOCK_ID, FROM, TO))
                .thenReturn(List.of());

        assertThat(detector.isStructuralMiss(session(), event())).isFalse();
    }

    @Test
    void nullCoordinatesAreSkipped() {
        TrackDraftPoint broken = new TrackDraftPoint(null, null, null, FROM);
        when(fenceRepository.findByFarmId(FARM_ID))
                .thenReturn(List.of(siteFence(), otherFence(true)));
        when(iotQueryPort.findGpsPointsByLivestockId(LIVESTOCK_ID, FROM, TO))
                .thenReturn(List.of(broken));

        assertThat(detector.isStructuralMiss(session(), event())).isFalse();
    }

    @Test
    void missingInputsAreNeverStructural() {
        assertThat(detector.isStructuralMiss(null, event())).isFalse();
        assertThat(detector.isStructuralMiss(session(), null)).isFalse();

        FenceValidationEvent brokenWindow = event();
        brokenWindow.setWindowEndAt(FROM.minusSeconds(1));
        assertThat(detector.isStructuralMiss(session(), brokenWindow)).isFalse();
    }

    // ── fixtures ─────────────────────────────────────────────────────────────

    private FenceValidationSession session() {
        FenceValidationSession session = new FenceValidationSession();
        session.setId(21L);
        session.setFarmId(FARM_ID);
        session.setSiteFenceId(SITE_FENCE_ID);
        session.setParticipantLivestockIds(List.of(LIVESTOCK_ID));
        return session;
    }

    private FenceValidationEvent event() {
        FenceValidationEvent event = new FenceValidationEvent();
        event.setId(41L);
        event.setSessionId(21L);
        event.setLivestockId(LIVESTOCK_ID);
        event.setOccurredAt(FROM);
        event.setWindowEndAt(TO);
        return event;
    }

    private Fence siteFence() {
        return square(SITE_FENCE_ID, true, 30.0000, 120.0000);
    }

    private Fence otherFence(boolean active) {
        return square(OTHER_FENCE_ID, active, 30.0100, 120.0100);
    }

    private Fence farAwayFence() {
        Fence fence = new Fence();
        fence.setId(OTHER_FENCE_ID);
        fence.setFarmId(FARM_ID);
        fence.enable();
        fence.setVertices(List.of(
                coordinate(31.0000, 121.0000),
                coordinate(31.0000, 121.0010),
                coordinate(31.0010, 121.0010),
                coordinate(31.0010, 121.0000)));
        return fence;
    }

    private Fence square(Long id, boolean active, double latBase, double lngBase) {
        Fence fence = new Fence();
        fence.setId(id);
        fence.setFarmId(FARM_ID);
        if (active) {
            fence.enable();
        } else {
            fence.disable();
        }
        fence.setVertices(List.of(
                coordinate(latBase, lngBase),
                coordinate(latBase, lngBase + 0.0010),
                coordinate(latBase + 0.0010, lngBase + 0.0010),
                coordinate(latBase + 0.0010, lngBase)));
        return fence;
    }

    private GpsCoordinate coordinate(double lat, double lng) {
        return new GpsCoordinate(BigDecimal.valueOf(lat), BigDecimal.valueOf(lng));
    }

    private TrackDraftPoint point(double lat, double lng) {
        return new TrackDraftPoint(
                BigDecimal.valueOf(lat), BigDecimal.valueOf(lng), 5.0, FROM.plusSeconds(30));
    }
}
