package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.application.command.CreateFenceCommand;
import com.smartlivestock.ranch.application.command.UpdateFenceCommand;
import com.smartlivestock.ranch.application.dto.FenceDto;
import com.smartlivestock.ranch.application.signal.SignalEventType;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.FenceZoneRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.BufferPolygonCalculator;
import com.smartlivestock.ranch.domain.service.FenceLivestockCounter;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FenceApplicationServiceTest {

    private static final long FENCE_ID = 1L;

    @Mock private FenceRepository fenceRepository;
    @Mock private AlertRepository alertRepository;
    @Mock private FenceZoneRepository fenceZoneRepository;
    @Mock private LivestockRepository livestockRepository;
    @Mock private com.smartlivestock.ranch.domain.repository.SiteRepository siteRepository;
    @Mock private BufferPolygonCalculator bufferPolygonCalculator;
    @Mock private SignalRevisionService signalRevisionService;
    @Mock private com.smartlivestock.ranch.application.fence.FenceAlertInvalidationService
            fenceAlertInvalidationService;
    @Mock private com.smartlivestock.ranch.domain.port.IdentityQueryPort identityQueryPort;
    @Mock private com.smartlivestock.ranch.application.service.FenceValidationApplicationService
            fenceValidationApplicationService;
    @Mock private com.smartlivestock.ranch.application.service.AlertSuppressionService
            suppressionService;

    private FenceApplicationService service;

    @BeforeEach
    void setUp() {
        service = new FenceApplicationService(
                fenceRepository, alertRepository, fenceZoneRepository, livestockRepository,
                siteRepository,
                bufferPolygonCalculator, new FenceLivestockCounter(java.time.Clock.systemUTC()),
                signalRevisionService, fenceValidationApplicationService,
                new com.smartlivestock.ranch.domain.service.SignedDistanceService(),
                fenceAlertInvalidationService, new com.smartlivestock.ranch.application.service.FenceGeometryValidator(),
                new com.smartlivestock.ranch.application.fence.FenceAssociationService(
                        new com.smartlivestock.ranch.domain.service.SignedDistanceService(),
                        new com.smartlivestock.ranch.domain.service.FenceStateClassifier()),
                org.mockito.Mockito.mock(com.smartlivestock.ranch.domain.repository.FenceLivestockAssociationRepository.class),
                suppressionService,
                org.mockito.Mockito.mock(com.smartlivestock.ranch.infrastructure.persistence.LivestockLocationSnapshotJpaRepository.class),
                identityQueryPort);
        com.smartlivestock.ranch.domain.model.Site defaultSite =
                new com.smartlivestock.ranch.domain.model.Site(1L, "Main Ranch");
        defaultSite.setId(1L);
        lenient().when(siteRepository.findByFarmIdAndStatus(1L, "ACTIVE"))
                .thenReturn(List.of(defaultSite));
        lenient().when(siteRepository.findById(1L)).thenReturn(Optional.of(defaultSite));
    }

    @Test
    void listByFarm_withLivestockExposesLiveSignedDistance() {
        double lat = 28.24;
        double lng = 112.84;
        double half = 50.0 / com.smartlivestock.ranch.domain.service.LocalMetricProjection.METERS_PER_DEGREE_LAT;
        double halfLng = 50.0 / (com.smartlivestock.ranch.domain.service.LocalMetricProjection.METERS_PER_DEGREE_LAT
                * Math.cos(Math.toRadians(lat)));
        Fence fence = new Fence(1L, "north", List.of(
                new GpsCoordinate(BigDecimal.valueOf(lat - half), BigDecimal.valueOf(lng - halfLng)),
                new GpsCoordinate(BigDecimal.valueOf(lat - half), BigDecimal.valueOf(lng + halfLng)),
                new GpsCoordinate(BigDecimal.valueOf(lat + half), BigDecimal.valueOf(lng + halfLng)),
                new GpsCoordinate(BigDecimal.valueOf(lat + half), BigDecimal.valueOf(lng - halfLng))), "#000");
        fence.setId(FENCE_ID);
        when(fenceRepository.findByFarmId(1L)).thenReturn(List.of(fence));

        com.smartlivestock.ranch.domain.model.Livestock cow =
                new com.smartlivestock.ranch.domain.model.Livestock(
                        1L, "C001", "ANGUS", "FEMALE", null, null);
        cow.setId(10L);
        // 10 m east of the fence's east edge.
        double east = lng + (60.0 / (com.smartlivestock.ranch.domain.service.LocalMetricProjection.METERS_PER_DEGREE_LAT
                * Math.cos(Math.toRadians(lat))));
        cow.reconstitutePosition(BigDecimal.valueOf(lat), BigDecimal.valueOf(east), java.time.Instant.now());
        when(livestockRepository.findByFarmId(1L)).thenReturn(List.of(cow));
        when(livestockRepository.findById(10L)).thenReturn(Optional.of(cow));

        FenceDto dto = service.listByFarm(1L, 10L).get(0);

        assertEquals(10.0, dto.realtimeSignedDistanceM(), 0.5);
    }

    @Test
    void deleteFence_withAlerts_deletesReadStatusAlertsZonesAndFence() {
        Fence existing = new Fence(1L, "test", java.util.List.of(), "#FF0000");
        existing.setId(FENCE_ID);
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(existing));
        when(alertRepository.deleteByFenceId(FENCE_ID)).thenReturn(664);
        when(fenceValidationApplicationService.abortSessionsForFenceDeletion(1L, FENCE_ID))
                .thenReturn(2);

        com.smartlivestock.ranch.application.dto.FenceDeletionResult result =
                service.deleteFence(FENCE_ID, true);

        assertEquals(664, result.deletedAlerts());
        assertEquals(2, result.abortedSessions());
        var inOrder = inOrder(alertRepository, fenceZoneRepository, fenceRepository);
        // read_status must go first: it holds a non-cascading FK on alerts.id
        inOrder.verify(alertRepository).deleteReadStatusByFenceId(FENCE_ID);
        inOrder.verify(alertRepository).deleteByFenceId(FENCE_ID);
        inOrder.verify(fenceZoneRepository).deleteByFenceId(FENCE_ID);
        inOrder.verify(fenceRepository).deleteById(FENCE_ID);
        inOrder.verify(fenceRepository).flush();
        verify(alertRepository, never()).clearFenceReference(anyLong());
        verify(signalRevisionService).bumpStatus(
                1L, SignalEventType.FENCE_SIGNAL_CHANGED, "FENCE", FENCE_ID);
        verify(signalRevisionService).bumpFenceGeometry(
                1L, SignalEventType.FENCE_GEOMETRY_CHANGED, "FENCE", FENCE_ID);
    }

    @Test
    void deleteFence_keepAlerts_detachesReferencesInsteadOfDeleting() {
        Fence existing = new Fence();
        existing.setId(FENCE_ID);
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(existing));
        when(alertRepository.clearFenceReference(FENCE_ID)).thenReturn(12);

        com.smartlivestock.ranch.application.dto.FenceDeletionResult result =
                service.deleteFence(FENCE_ID, false);

        assertEquals(0, result.deletedAlerts());
        assertEquals(0, result.abortedSessions());
        verify(alertRepository).clearFenceReference(FENCE_ID);
        verify(alertRepository, never()).deleteByFenceId(anyLong());
        verify(alertRepository, never()).deleteReadStatusByFenceId(anyLong());
        verify(fenceZoneRepository).deleteByFenceId(FENCE_ID);
        verify(fenceRepository).deleteById(FENCE_ID);
        verify(fenceRepository).flush();
        // No farm row in the identity mock → LEGACY → invalidation must not run.
        verifyNoInteractions(fenceAlertInvalidationService);
    }

    @Test
    void deleteFence_missingFence_throwsNotFoundWithoutSideEffects() {
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class,
                () -> service.deleteFence(FENCE_ID, true));

        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, ex.getCode());
        verifyNoInteractions(alertRepository, fenceZoneRepository,
                fenceValidationApplicationService);
        verify(fenceRepository, never()).deleteById(anyLong());
    }

    @Test
    void deleteFence_clearsTheSuppressionsInBothAlertBranches() {
        // Task 4: the fence is going away — its suppressions must not outlive
        // it. The delete-alerts branch removes rows outright and the legacy
        // keep-alerts branch never reaches resolveAll, so the clear sits in
        // doDelete itself and must fire in BOTH branches.
        Fence existing = new Fence(1L, "test", java.util.List.of(), "#FF0000");
        existing.setId(FENCE_ID);
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(existing));
        when(alertRepository.deleteByFenceId(FENCE_ID)).thenReturn(3);
        when(fenceValidationApplicationService.abortSessionsForFenceDeletion(1L, FENCE_ID))
                .thenReturn(0);

        service.deleteFence(FENCE_ID, true);

        verify(suppressionService).clearFenceScopes(FENCE_ID,
                com.smartlivestock.ranch.application.service.AlertSuppressionService
                        .REASON_FENCE_CHANGED);

        service.deleteFence(FENCE_ID, false);

        verify(suppressionService, times(2)).clearFenceScopes(FENCE_ID,
                com.smartlivestock.ranch.application.service.AlertSuppressionService
                        .REASON_FENCE_CHANGED);
    }

    private static final List<GpsCoordinate> TRIANGLE = List.of(
            new GpsCoordinate(new BigDecimal("28.1"), new BigDecimal("112.9")),
            new GpsCoordinate(new BigDecimal("28.2"), new BigDecimal("112.9")),
            new GpsCoordinate(new BigDecimal("28.2"), new BigDecimal("113.0")));

    @Test
    void createFence_withGenerationMetadata_serializesJsonOntoFence() throws Exception {
        when(fenceRepository.save(any(Fence.class))).thenAnswer(inv -> inv.getArgument(0));
        Map<String, Object> metadata = Map.of(
                "method", "DEVICE_TRACK",
                "deviceIds", List.of(101, 102),
                "usedPoints", 7412);

        FenceDto dto = service.createFence(new CreateFenceCommand(
                1L, "test", TRIANGLE, "#FF0000", null, null, metadata));

        ArgumentCaptor<Fence> captor = ArgumentCaptor.forClass(Fence.class);
        verify(fenceRepository).save(captor.capture());
        // Map.of iteration order is unspecified, so compare after a
        // JSON round-trip instead of asserting the raw string.
        Map<?, ?> stored = new com.fasterxml.jackson.databind.ObjectMapper()
                .readValue(captor.getValue().getGenerationMetadata(), Map.class);
        assertEquals(metadata, stored);
        // DTO echoes the metadata back as a Map.
        assertEquals(metadata, dto.generationMetadata());
    }

    @Test
    void createFence_withoutGenerationMetadata_staysNull() {
        when(fenceRepository.save(any(Fence.class))).thenAnswer(inv -> inv.getArgument(0));

        FenceDto dto = service.createFence(new CreateFenceCommand(
                1L, "test", TRIANGLE, "#FF0000", null, null, null));

        ArgumentCaptor<Fence> captor = ArgumentCaptor.forClass(Fence.class);
        verify(fenceRepository).save(captor.capture());
        assertNull(captor.getValue().getGenerationMetadata());
        assertNull(dto.generationMetadata());
    }

    // ── NIX-410: shape persistence + closed value domains ────────────

    @Test
    void createFence_withShape_persistsShapeAndEchoesItBack() {
        when(fenceRepository.save(any(Fence.class))).thenAnswer(inv -> inv.getArgument(0));

        FenceDto dto = service.createFence(new CreateFenceCommand(
                1L, "test", TRIANGLE, "#FF0000", null, "rectangle", null));

        ArgumentCaptor<Fence> captor = ArgumentCaptor.forClass(Fence.class);
        verify(fenceRepository).save(captor.capture());
        assertEquals("rectangle", captor.getValue().getShape());
        assertEquals("rectangle", dto.shape());
        // The role column keeps its default when untouched.
        assertEquals("sub", captor.getValue().getFenceType());
    }

    @Test
    void createFence_withoutShape_defaultsToPolygon() {
        when(fenceRepository.save(any(Fence.class))).thenAnswer(inv -> inv.getArgument(0));

        FenceDto dto = service.createFence(new CreateFenceCommand(
                1L, "test", TRIANGLE, "#FF0000", null, null, null));

        ArgumentCaptor<Fence> captor = ArgumentCaptor.forClass(Fence.class);
        verify(fenceRepository).save(captor.capture());
        assertEquals("polygon", captor.getValue().getShape());
        assertEquals("polygon", dto.shape());
    }

    @Test
    void createFence_withUnknownShape_throwsValidation() {
        ApiException ex = assertThrows(ApiException.class,
                () -> service.createFence(new CreateFenceCommand(
                        1L, "test", TRIANGLE, "#FF0000", null, "GRASS", null)));

        assertEquals(ErrorCode.VALIDATION_ERROR, ex.getCode());
        verify(fenceRepository, never()).save(any());
    }

    @Test
    void createFence_withUnknownFenceRole_throwsValidation() {
        ApiException ex = assertThrows(ApiException.class,
                () -> service.createFence(new CreateFenceCommand(
                        1L, "test", TRIANGLE, "#FF0000", "GRASS", null, null)));

        assertEquals(ErrorCode.VALIDATION_ERROR, ex.getCode());
        verify(fenceRepository, never()).save(any());
    }

    @Test
    void createFence_withBoundaryRole_persistsRole() {
        when(fenceRepository.save(any(Fence.class))).thenAnswer(inv -> inv.getArgument(0));

        service.createFence(new CreateFenceCommand(
                1L, "boundary", TRIANGLE, "#FF0000", "boundary", "polygon", null));

        ArgumentCaptor<Fence> captor = ArgumentCaptor.forClass(Fence.class);
        verify(fenceRepository).save(captor.capture());
        assertEquals("boundary", captor.getValue().getFenceType());
    }

    @Test
    void createFence_assignsTheFarmDefaultSite() {
        when(fenceRepository.save(any(Fence.class))).thenAnswer(inv -> inv.getArgument(0));

        service.createFence(new CreateFenceCommand(
                1L, "test", TRIANGLE, "#FF0000", null, null, null));

        ArgumentCaptor<Fence> captor = ArgumentCaptor.forClass(Fence.class);
        verify(fenceRepository).save(captor.capture());
        // Regression: fences.site_id is NOT NULL since the #78 migration; the
        // create path used to leave it null and every POST /fences returned 409.
        assertEquals(1L, captor.getValue().getSiteId());
    }

    @Test
    void createFence_rejectsAlertOnExitForBoundary() {
        assertThrows(ApiException.class,
                () -> service.createFence(new CreateFenceCommand(
                        1L, "边界", TRIANGLE, "#123456", "boundary", "polygon", null, 1L, true)));
    }

    @Test
    void createFence_rejectsZoneOutsideSiteBoundary() {
        com.smartlivestock.ranch.domain.model.Fence boundary =
                new com.smartlivestock.ranch.domain.model.Fence(1L, "边界",
                        List.of(new com.smartlivestock.ranch.domain.model.GpsCoordinate("37.0", "122.0"),
                                new com.smartlivestock.ranch.domain.model.GpsCoordinate("37.0", "122.001"),
                                new com.smartlivestock.ranch.domain.model.GpsCoordinate("37.001", "122.001"),
                                new com.smartlivestock.ranch.domain.model.GpsCoordinate("37.001", "122.0")),
                        "#123456");
        boundary.setId(9L);
        boundary.setFarmId(1L);
        boundary.setSiteId(1L);
        boundary.setFenceType("boundary");
        when(fenceRepository.findByFarmId(1L)).thenReturn(List.of(boundary));

        assertThrows(ApiException.class,
                () -> service.createFence(new CreateFenceCommand(
                        1L, "区域", List.of(
                                new com.smartlivestock.ranch.domain.model.GpsCoordinate("38.0", "123.0"),
                                new com.smartlivestock.ranch.domain.model.GpsCoordinate("38.0", "123.001"),
                                new com.smartlivestock.ranch.domain.model.GpsCoordinate("38.001", "123.001")),
                        "#123456", "sub", "polygon", null, 1L, true)));
    }

    @Test
    void createFence_rejectsASecondActiveBoundaryInTheSameSite() {
        Fence existing = new Fence(1L, "old boundary", TRIANGLE, "#FF0000");
        existing.setSiteId(1L);
        existing.setFenceType("boundary");
        when(fenceRepository.findByFarmId(1L)).thenReturn(List.of(existing));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.createFence(new CreateFenceCommand(
                        1L, "new boundary", TRIANGLE, "#FF0000", "boundary", "polygon", null)));

        assertEquals(ErrorCode.STATE_CONFLICT, ex.getCode());
        verify(fenceRepository, never()).save(any());
    }

    @Test
    void createFence_rejectsASiteFromAnotherFarm() {
        com.smartlivestock.ranch.domain.model.Site other =
                new com.smartlivestock.ranch.domain.model.Site(2L, "other");
        other.setId(9L);
        when(siteRepository.findById(9L)).thenReturn(Optional.of(other));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.createFence(new CreateFenceCommand(
                        1L, "test", TRIANGLE, "#FF0000", null, null, null, 9L)));

        assertEquals(ErrorCode.VALIDATION_ERROR, ex.getCode());
        verify(fenceRepository, never()).save(any());
    }

    @Test
    void updateFence_withShape_updatesStoredShape() {
        Fence existing = new Fence(1L, "test", TRIANGLE, "#FF0000");
        existing.setId(FENCE_ID);
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(existing));
        when(fenceRepository.save(any(Fence.class))).thenAnswer(inv -> inv.getArgument(0));

        service.updateFence(FENCE_ID, new UpdateFenceCommand(
                "test", TRIANGLE, "#FF0000", "circle", null));

        ArgumentCaptor<Fence> captor = ArgumentCaptor.forClass(Fence.class);
        verify(fenceRepository).save(captor.capture());
        assertEquals("circle", captor.getValue().getShape());
    }

    @Test
    void updateFence_onThreeLevelFarmRecomputesInvalidatedAlerts() {
        when(identityQueryPort.findFarmById(1L)).thenReturn(Optional.of(
                new com.smartlivestock.ranch.domain.port.dto.FarmInfo(
                        1L, 1L, "farm", null, null, "THREE_LEVEL")));
        Fence existing = new Fence(1L, "test", TRIANGLE, "#FF0000");
        existing.setId(FENCE_ID);
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(existing));
        when(fenceRepository.save(any(Fence.class))).thenAnswer(inv -> inv.getArgument(0));

        service.updateFence(FENCE_ID, new UpdateFenceCommand(
                "test", TRIANGLE, "#FF0000", null, null));

        verify(fenceAlertInvalidationService).invalidateGeometry(any(Fence.class));
    }

    @Test
    void deleteFenceOnThreeLevelFarmResolvesActiveAlertsBeforeDetaching() {
        when(identityQueryPort.findFarmById(1L)).thenReturn(Optional.of(
                new com.smartlivestock.ranch.domain.port.dto.FarmInfo(
                        1L, 1L, "farm", null, null, "THREE_LEVEL")));
        Fence fence = new Fence(1L, "test", TRIANGLE, "#FF0000");
        fence.setId(FENCE_ID);
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(fence));
        when(fenceValidationApplicationService.abortSessionsForFenceDeletion(1L, FENCE_ID))
                .thenReturn(0);

        service.deleteFence(FENCE_ID, false);

        verify(fenceAlertInvalidationService).resolveAll(FENCE_ID, "ZONE_DELETED");
        verify(alertRepository).clearFenceReference(FENCE_ID);
    }

    @Test
    void updateFence_onLegacyFarmKeepsTheOldAlertBehaviour() {
        when(identityQueryPort.findFarmById(1L)).thenReturn(Optional.of(
                new com.smartlivestock.ranch.domain.port.dto.FarmInfo(
                        1L, 1L, "farm", null, null, "LEGACY")));
        Fence existing = new Fence(1L, "test", TRIANGLE, "#FF0000");
        existing.setId(FENCE_ID);
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(existing));
        when(fenceRepository.save(any(Fence.class))).thenAnswer(inv -> inv.getArgument(0));

        service.updateFence(FENCE_ID, new UpdateFenceCommand(
                "test", TRIANGLE, "#FF0000", null, null));

        verifyNoInteractions(fenceAlertInvalidationService);
    }

    @Test
    void updateFence_withoutShape_keepsStoredShape() {
        Fence existing = new Fence(1L, "test", TRIANGLE, "#FF0000");
        existing.setId(FENCE_ID);
        existing.setShape("rectangle");
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(existing));
        when(fenceRepository.save(any(Fence.class))).thenAnswer(inv -> inv.getArgument(0));

        service.updateFence(FENCE_ID, new UpdateFenceCommand(
                "test", TRIANGLE, "#FF0000", null, null));

        ArgumentCaptor<Fence> captor = ArgumentCaptor.forClass(Fence.class);
        verify(fenceRepository).save(captor.capture());
        assertEquals("rectangle", captor.getValue().getShape());
    }

    @Test
    void updateFence_withUnknownShape_throwsValidation() {
        Fence existing = new Fence(1L, "test", TRIANGLE, "#FF0000");
        existing.setId(FENCE_ID);
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(existing));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.updateFence(FENCE_ID, new UpdateFenceCommand(
                        "test", TRIANGLE, "#FF0000", "hexagon", null)));

        assertEquals(ErrorCode.VALIDATION_ERROR, ex.getCode());
        verify(fenceRepository, never()).save(any());
    }

    @Test
    void updateFence_shrinkingBoundaryRejectsZoneLeftOutside() {
        Fence boundary = new Fence(1L, "boundary", rect(28.0, 28.2, 112.0, 112.2), "#FF0000");
        boundary.setId(FENCE_ID);
        boundary.setFarmId(1L);
        boundary.setSiteId(1L);
        boundary.setFenceType("boundary");
        Fence zone = new Fence(1L, "zone", rect(28.10, 28.15, 112.10, 112.15), "#00FF00");
        zone.setId(2L);
        zone.setFarmId(1L);
        zone.setSiteId(1L);
        zone.setFenceType("sub");
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(boundary));
        when(fenceRepository.findByFarmId(1L)).thenReturn(List.of(boundary, zone));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.updateFence(FENCE_ID, new UpdateFenceCommand(
                        "boundary", rect(28.0, 28.05, 112.0, 112.05), "#FF0000", null, null)));

        assertEquals("error.boundary.zonesOutside", ex.getMessage());
        verify(fenceRepository, never()).save(any());
    }

    @Test
    void updateSite_movesZoneIntoAnotherSite() {
        Fence zone = new Fence(1L, "zone", rect(28.05, 28.10, 112.05, 112.10), "#00FF00");
        zone.setId(FENCE_ID);
        zone.setFarmId(1L);
        zone.setSiteId(1L);
        zone.setFenceType("sub");
        com.smartlivestock.ranch.domain.model.Site target =
                new com.smartlivestock.ranch.domain.model.Site(1L, "target");
        target.setId(2L);
        Fence targetBoundary =
                new Fence(1L, "boundary", rect(28.0, 28.2, 112.0, 112.2), "#FF0000");
        targetBoundary.setId(3L);
        targetBoundary.setFarmId(1L);
        targetBoundary.setSiteId(2L);
        targetBoundary.setFenceType("boundary");
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(zone));
        when(siteRepository.findById(2L)).thenReturn(Optional.of(target));
        when(fenceRepository.findByFarmId(1L)).thenReturn(List.of(targetBoundary, zone));
        when(fenceRepository.save(any(Fence.class))).thenAnswer(inv -> inv.getArgument(0));

        FenceDto result = service.updateSite(1L, FENCE_ID, 2L, null);

        assertEquals(2L, result.siteId());
        verify(signalRevisionService).bumpFenceGeometry(1L, SignalEventType.FENCE_GEOMETRY_CHANGED, "FENCE", FENCE_ID);
    }

    @Test
    void updateSite_rejectsZoneOutsideTargetBoundary() {
        Fence zone = new Fence(1L, "zone", rect(28.50, 28.55, 112.50, 112.55), "#00FF00");
        zone.setId(FENCE_ID);
        zone.setFarmId(1L);
        zone.setSiteId(1L);
        zone.setFenceType("sub");
        com.smartlivestock.ranch.domain.model.Site target =
                new com.smartlivestock.ranch.domain.model.Site(1L, "target");
        target.setId(2L);
        Fence targetBoundary =
                new Fence(1L, "boundary", rect(28.0, 28.2, 112.0, 112.2), "#FF0000");
        targetBoundary.setId(3L);
        targetBoundary.setFarmId(1L);
        targetBoundary.setSiteId(2L);
        targetBoundary.setFenceType("boundary");
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(zone));
        when(siteRepository.findById(2L)).thenReturn(Optional.of(target));
        when(fenceRepository.findByFarmId(1L)).thenReturn(List.of(targetBoundary, zone));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.updateSite(1L, FENCE_ID, 2L, null));

        assertEquals("error.zone.outsideBoundary", ex.getMessage());
        verify(fenceRepository, never()).save(any());
    }

    private static List<GpsCoordinate> rect(double latMin, double latMax,
                                            double lngMin, double lngMax) {
        return List.of(
                new GpsCoordinate(BigDecimal.valueOf(latMin), BigDecimal.valueOf(lngMin)),
                new GpsCoordinate(BigDecimal.valueOf(latMin), BigDecimal.valueOf(lngMax)),
                new GpsCoordinate(BigDecimal.valueOf(latMax), BigDecimal.valueOf(lngMax)),
                new GpsCoordinate(BigDecimal.valueOf(latMax), BigDecimal.valueOf(lngMin)));
    }
}
