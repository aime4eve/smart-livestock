package com.smartlivestock.ranch.infrastructure.acl;

import com.smartlivestock.iot.domain.model.GpsLog;
import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.model.TelemetrySource;
import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.ranch.domain.port.dto.GpsFixSample;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Issue #140 location evidence: the ranch ACL resolves the livestock's
 * installations and reads each device's fixes only over the overlap of the
 * evidence window with the wearing period, so a re-bound collar keeps the
 * animal's history under its previous collar while a new animal never
 * inherits the old one's rows.
 */
@ExtendWith(MockitoExtension.class)
class RanchIoTQueryPortImplGpsFixesTest {

    private static final BigDecimal LAT_MIN = new BigDecimal("28.2000000");
    private static final BigDecimal LAT_MAX = new BigDecimal("28.3000000");
    private static final BigDecimal LNG_MIN = new BigDecimal("113.0000000");
    private static final BigDecimal LNG_MAX = new BigDecimal("113.1000000");

    @Mock
    private InstallationRepository installationRepository;

    @Mock
    private GpsLogRepository gpsLogRepository;

    @InjectMocks
    private IoTQueryPortImpl port;

    @Test
    void nullArgumentOrInvertedWindowReturnsEmptyWithoutQueries() {
        Instant from = Instant.parse("2026-12-20T00:00:00Z");
        Instant to = from.plusSeconds(3600);

        assertThat(port.findGpsFixesInBoxForLivestock(
                null, from, to, LAT_MIN, LAT_MAX, LNG_MIN, LNG_MAX)).isEmpty();
        assertThat(port.findGpsFixesInBoxForLivestock(
                10L, null, to, LAT_MIN, LAT_MAX, LNG_MIN, LNG_MAX)).isEmpty();
        assertThat(port.findGpsFixesInBoxForLivestock(
                10L, from, null, LAT_MIN, LAT_MAX, LNG_MIN, LNG_MAX)).isEmpty();
        assertThat(port.findGpsFixesInBoxForLivestock(
                10L, from, to, null, LAT_MAX, LNG_MIN, LNG_MAX)).isEmpty();
        assertThat(port.findGpsFixesInBoxForLivestock(
                10L, from, to, LAT_MIN, null, LNG_MIN, LNG_MAX)).isEmpty();
        assertThat(port.findGpsFixesInBoxForLivestock(
                10L, from, to, LAT_MIN, LAT_MAX, null, LNG_MAX)).isEmpty();
        assertThat(port.findGpsFixesInBoxForLivestock(
                10L, from, to, LAT_MIN, LAT_MAX, LNG_MIN, null)).isEmpty();
        assertThat(port.findGpsFixesInBoxForLivestock(
                10L, to, from, LAT_MIN, LAT_MAX, LNG_MIN, LNG_MAX)).isEmpty();

        verifyNoInteractions(installationRepository, gpsLogRepository);
    }

    @Test
    void activeInstallationReadsTheWholeWindowAndMapsFields() {
        Instant from = Instant.parse("2026-12-20T00:00:00Z");
        Instant to = from.plusSeconds(3600);
        Instant recordedAt = from.plusSeconds(60);
        when(installationRepository.findByLivestockId(10L))
                .thenReturn(List.of(installation(5L, 10L, null, null)));
        when(gpsLogRepository.findByDeviceIdAndRecordedAtBetweenInBox(
                5L, from, to, LAT_MIN, LAT_MAX, LNG_MIN, LNG_MAX))
                .thenReturn(List.of(
                        fix(5L, recordedAt, new BigDecimal("4.20"), new BigDecimal("1.2"), 12),
                        fix(5L, recordedAt.plusSeconds(10), null, null, null)));

        List<GpsFixSample> fixes = port.findGpsFixesInBoxForLivestock(
                10L, from, to, LAT_MIN, LAT_MAX, LNG_MIN, LNG_MAX);

        assertThat(fixes).hasSize(2);
        GpsFixSample full = fixes.get(0);
        assertThat(full.lat()).isEqualByComparingTo("28.2400000");
        assertThat(full.lng()).isEqualByComparingTo("113.0000000");
        assertThat(full.accuracyM()).isEqualTo(4.20);
        assertThat(full.hdop()).isEqualByComparingTo("1.2");
        assertThat(full.satelliteCount()).isEqualTo(12);
        assertThat(full.recordedAt()).isEqualTo(recordedAt);
        // Accuracy-less row keeps null through the mapping.
        assertThat(fixes.get(1).accuracyM()).isNull();
        assertThat(fixes.get(1).hdop()).isNull();
        assertThat(fixes.get(1).satelliteCount()).isNull();
    }

    @Test
    void wearingPeriodClampsTheReadWindow() {
        Instant from = Instant.parse("2026-12-20T00:00:00Z");
        Instant to = from.plusSeconds(3600);
        Instant installedAt = from.plusSeconds(600);
        Instant removedAt = to.minusSeconds(600);
        when(installationRepository.findByLivestockId(10L))
                .thenReturn(List.of(installation(5L, 10L, installedAt, removedAt)));
        when(gpsLogRepository.findByDeviceIdAndRecordedAtBetweenInBox(
                5L, installedAt, removedAt, LAT_MIN, LAT_MAX, LNG_MIN, LNG_MAX))
                .thenReturn(List.of());

        List<GpsFixSample> fixes = port.findGpsFixesInBoxForLivestock(
                10L, from, to, LAT_MIN, LAT_MAX, LNG_MIN, LNG_MAX);

        assertThat(fixes).isEmpty();
        verify(gpsLogRepository).findByDeviceIdAndRecordedAtBetweenInBox(
                eq(5L), eq(installedAt), eq(removedAt), eq(LAT_MIN), eq(LAT_MAX), eq(LNG_MIN), eq(LNG_MAX));
    }

    @Test
    void disjointWearingPeriodsTouchNoDeviceQuery() {
        Instant from = Instant.parse("2026-12-20T00:00:00Z");
        Instant to = from.plusSeconds(3600);
        when(installationRepository.findByLivestockId(10L))
                .thenReturn(List.of(
                        // Removed before the window opened.
                        installation(5L, 10L, from.minusSeconds(7200), from.minusSeconds(3600)),
                        // Installed after the window closed.
                        installation(6L, 10L, to.plusSeconds(3600), null)));

        List<GpsFixSample> fixes = port.findGpsFixesInBoxForLivestock(
                10L, from, to, LAT_MIN, LAT_MAX, LNG_MIN, LNG_MAX);

        assertThat(fixes).isEmpty();
        verify(gpsLogRepository, never()).findByDeviceIdAndRecordedAtBetweenInBox(
                any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void reboundCollarQueriesBothDevicesAndMergesResults() {
        Instant from = Instant.parse("2026-12-20T00:00:00Z");
        Instant to = from.plusSeconds(3600);
        Instant swapAt = from.plusSeconds(1800);
        when(installationRepository.findByLivestockId(10L))
                .thenReturn(List.of(
                        installation(5L, 10L, null, swapAt),
                        installation(6L, 10L, swapAt, null)));
        when(gpsLogRepository.findByDeviceIdAndRecordedAtBetweenInBox(
                5L, from, swapAt, LAT_MIN, LAT_MAX, LNG_MIN, LNG_MAX))
                .thenReturn(List.of(fix(5L, from.plusSeconds(60), null, null, null)));
        when(gpsLogRepository.findByDeviceIdAndRecordedAtBetweenInBox(
                6L, swapAt, to, LAT_MIN, LAT_MAX, LNG_MIN, LNG_MAX))
                .thenReturn(List.of(fix(6L, swapAt.plusSeconds(60), null, null, null)));

        List<GpsFixSample> fixes = port.findGpsFixesInBoxForLivestock(
                10L, from, to, LAT_MIN, LAT_MAX, LNG_MIN, LNG_MAX);

        assertThat(fixes).extracting(GpsFixSample::recordedAt)
                .containsExactly(from.plusSeconds(60), swapAt.plusSeconds(60));
        verify(gpsLogRepository).findByDeviceIdAndRecordedAtBetweenInBox(
                eq(5L), eq(from), eq(swapAt), eq(LAT_MIN), eq(LAT_MAX), eq(LNG_MIN), eq(LNG_MAX));
        verify(gpsLogRepository).findByDeviceIdAndRecordedAtBetweenInBox(
                eq(6L), eq(swapAt), eq(to), eq(LAT_MIN), eq(LAT_MAX), eq(LNG_MIN), eq(LNG_MAX));
    }

    private static Installation installation(Long deviceId, Long livestockId,
                                             Instant installedAt, Instant removedAt) {
        Installation installation = new Installation(deviceId, livestockId, 100L);
        installation.reconstituteInstalledAt(installedAt);
        installation.reconstituteRemovedAt(removedAt);
        return installation;
    }

    private static GpsLog fix(Long deviceId, Instant recordedAt, BigDecimal accuracy,
                              BigDecimal hdop, Integer satelliteCount) {
        return new GpsLog(deviceId, new BigDecimal("28.2400000"), new BigDecimal("113.0000000"),
                accuracy, hdop, satelliteCount, recordedAt, TelemetrySource.AGENTIC_PLATFORM);
    }
}
