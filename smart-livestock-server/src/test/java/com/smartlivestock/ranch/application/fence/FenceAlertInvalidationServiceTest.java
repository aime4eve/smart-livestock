package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceStateClassifier;
import com.smartlivestock.ranch.domain.service.LocalMetricProjection;
import com.smartlivestock.ranch.domain.service.SignedDistanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * P2 T9–T12 review H2: a geometry change resolves only the rows the new
 * geometry invalidates; a still-valid zone row must survive, otherwise the
 * stateless engine never re-creates it (from == to on the next fix).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FenceAlertInvalidationServiceTest {

    private static final double LAT = 28.240;
    private static final double LNG = 112.840;

    @Mock private AlertRepository alertRepository;
    @Mock private LivestockRepository livestockRepository;
    @Mock private FenceAlertLifecycleService lifecycleService;
    @Mock private com.smartlivestock.ranch.application.service.AlertSuppressionService
            suppressionService;

    private FenceAlertInvalidationService service;
    private Fence fence;

    @BeforeEach
    void setUp() {
        service = new FenceAlertInvalidationService(
                alertRepository, livestockRepository, new SignedDistanceService(),
                new FenceStateClassifier(), lifecycleService, suppressionService);
        fence = square(100L, 100);
        when(alertRepository.findByFenceIdAndStatus(100L, AlertStatus.ACTIVE))
                .thenReturn(List.of());
    }

    @Test
    void keepsAZoneRowWhosePhaseStillHolds() {
        Alert alert = alert(200L, FenceState.JUST_LEFT, "alert.fence.zoneExit");
        givenAlerts(alert);
        givenAnimalPosition(60); // 10 m outside the east edge → still JUST_LEFT

        int resolved = service.invalidateGeometry(fence);

        assertThat(resolved).isZero();
        verify(lifecycleService, never()).resolveWithReason(any(), any());
    }

    @Test
    void resolvesAZoneRowWhosePhaseChanged() {
        Alert alert = alert(200L, FenceState.JUST_LEFT, "alert.fence.zoneExit");
        givenAlerts(alert);
        givenAnimalPosition(120); // beyond the 50 m band → FAR

        int resolved = service.invalidateGeometry(fence);

        assertThat(resolved).isEqualTo(1);
        verify(lifecycleService).resolveWithReason(alert, "GEOMETRY_CHANGED");
    }

    @Test
    void resolvesAggregateRowsForRebuildOnTheNextFix() {
        Alert alert = alert(100L, FenceState.FAR, "alert.fence.escape");
        givenAlerts(alert);
        givenAnimalPosition(80);

        int resolved = service.invalidateGeometry(fence);

        assertThat(resolved).isEqualTo(1);
        verify(lifecycleService).resolveWithReason(eq(alert), any());
    }

    @Test
    void keepsAZoneFarRowOnAZoneGeometryChange() {
        // The zone row shares alert.fence.escape with the aggregate key, but it
        // is a zone episode and must be compared by phase (N2).
        Fence zone = square(200L, 100);
        zone.setFenceType("sub");
        Alert alert = alert(200L, FenceState.FAR, "alert.fence.escape");
        when(alertRepository.findByFenceIdAndStatus(200L, AlertStatus.ACTIVE))
                .thenReturn(List.of(alert));
        givenAnimalPosition(120);

        int resolved = service.invalidateGeometry(zone);

        assertThat(resolved).isZero();
        verify(lifecycleService, never()).resolveWithReason(any(), any());
    }

    @Test
    void resolvesWhenTheAnimalHasNoCrediblePosition() {
        Alert alert = alert(200L, FenceState.JUST_LEFT, "alert.fence.zoneExit");
        givenAlerts(alert);
        Livestock animal = animal(null);
        when(livestockRepository.findById(10L)).thenReturn(Optional.of(animal));

        int resolved = service.invalidateGeometry(fence);

        assertThat(resolved).isEqualTo(1);
    }

    // ── dismiss = silence clears (plan Task 4, spec §2.2) ────────────────

    @Test
    void geometryChangeClearsTheSuppressionsEvenWithNoActiveRows() {
        // Every row of the fence was dismissed, so the resolve loop below is
        // empty — the clear must still fire. This is exactly why the clear
        // hangs at METHOD level instead of the per-row resolve.
        givenAlerts(); // no ACTIVE rows at all

        service.invalidateGeometry(fence);

        verify(suppressionService).clearFenceScopes(100L,
                com.smartlivestock.ranch.application.service.AlertSuppressionService
                        .REASON_FENCE_CHANGED);
    }

    @Test
    void resolveAllClearsTheSuppressionsToo() {
        givenAlerts(); // nothing active — a dismissed fence must still clear

        service.resolveAll(100L, "FENCE_DISABLED");

        verify(suppressionService).clearFenceScopes(100L,
                com.smartlivestock.ranch.application.service.AlertSuppressionService
                        .REASON_FENCE_CHANGED);
    }

    @Test
    void livestockSiteChangeClearsItsSuppressionsAcrossAllFences() {
        when(alertRepository.findActiveFenceAlerts(10L)).thenReturn(List.of());

        service.invalidateLivestockSiteChange(10L);

        verify(suppressionService).clearLivestockFenceScopes(10L,
                com.smartlivestock.ranch.application.service.AlertSuppressionService
                        .REASON_LIVESTOCK_SITE_CHANGED);
    }

    private void givenAlerts(Alert... alerts) {
        when(alertRepository.findByFenceIdAndStatus(100L, AlertStatus.ACTIVE))
                .thenReturn(List.of(alerts));
    }

    private void givenAnimalPosition(double eastMeters) {
        when(livestockRepository.findById(10L)).thenReturn(Optional.of(animal(eastMeters)));
    }

    private static Livestock animal(Double eastMeters) {
        Livestock animal = new Livestock(1L, "C001", "ANGUS", "FEMALE", null, null);
        animal.setId(10L);
        if (eastMeters != null) {
            double lng = LNG + eastMeters / (LocalMetricProjection.METERS_PER_DEGREE_LAT
                    * Math.cos(Math.toRadians(LAT)));
            animal.reconstitutePosition(BigDecimal.valueOf(LAT), BigDecimal.valueOf(lng),
                    Instant.now());
        }
        return animal;
    }

    private static Alert alert(long fenceId, FenceState phase, String key) {
        Alert alert = new Alert(1L, 10L, fenceId, AlertType.FENCE_APPROACH,
                Severity.WARNING, "msg");
        alert.setId(500L);
        alert.setPhase(phase.name());
        alert.setMessageKey(key);
        return alert;
    }

    private static Fence square(long id, double sizeM) {
        double half = sizeM / 2 / LocalMetricProjection.METERS_PER_DEGREE_LAT;
        double halfLng = sizeM / 2 / (LocalMetricProjection.METERS_PER_DEGREE_LAT
                * Math.cos(Math.toRadians(LAT)));
        Fence fence = new Fence();
        fence.setId(id);
        fence.setFarmId(1L);
        fence.setSiteId(1L);
        fence.setFenceType("boundary");
        fence.setName("boundary");
        fence.setVertices(List.of(
                point(LAT - half, LNG - halfLng),
                point(LAT - half, LNG + halfLng),
                point(LAT + half, LNG + halfLng),
                point(LAT + half, LNG - halfLng)));
        fence.setBufferDistance(50);
        fence.enable();
        return fence;
    }

    private static GpsCoordinate point(double lat, double lng) {
        return new GpsCoordinate(BigDecimal.valueOf(lat), BigDecimal.valueOf(lng));
    }
}
