package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.command.CreateSiteCommand;
import com.smartlivestock.ranch.application.dto.SiteDetailDto;
import com.smartlivestock.ranch.application.dto.SiteSummaryDto;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Site;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.repository.SiteAdjacencyRepository;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
import com.smartlivestock.ranch.domain.port.FenceQuotaPort;
import com.smartlivestock.ranch.application.fence.FenceAlertInvalidationService;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SiteApplicationServiceTest {

    private static final long FARM_ID = 10L;
    private static final long SITE_ID = 7L;

    @Mock private SiteRepository siteRepository;
    @Mock private FenceRepository fenceRepository;
    @Mock private LivestockRepository livestockRepository;
    @Mock private AlertRepository alertRepository;
    @Mock private SiteAdjacencyRepository siteAdjacencyRepository;
    @Mock private FenceApplicationService fenceApplicationService;
    @Mock private FenceParticipationService fenceParticipationService;
    @Mock private FenceQuotaPort fenceQuotaPort;
    @Mock private FenceAlertInvalidationService fenceAlertInvalidationService;
    @Mock private com.smartlivestock.ranch.application.service.SiteDeviceQualityService siteDeviceQualityService;
    @Mock private com.smartlivestock.ranch.application.service.ZoneClipService zoneClipService;

    private SiteApplicationService service;

    @BeforeEach
    void setUp() {
        service = new SiteApplicationService(siteRepository, fenceRepository,
                livestockRepository, alertRepository, siteAdjacencyRepository,
                fenceApplicationService, fenceParticipationService, fenceQuotaPort,
                fenceAlertInvalidationService, siteDeviceQualityService, zoneClipService);
    }

    @Test
    void listSitesProjectsBoundaryZonesLivestockAndAlerts() {
        Site site = site(SITE_ID, "主放牧区");
        Fence boundary = fence(100L, "boundary", true, true);
        Fence alertingZone = fence(101L, "sub", true, true);
        Fence statusZone = fence(102L, "sub", true, false);
        Alert active = new Alert();
        active.setFenceId(101L);
        active.setStatus(AlertStatus.ACTIVE);
        Alert resolved = new Alert();
        resolved.setFenceId(101L);
        resolved.setStatus(AlertStatus.AUTO_RESOLVED);

        when(siteRepository.findByFarmId(FARM_ID)).thenReturn(List.of(site));
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of(boundary, alertingZone, statusZone));
        when(livestockRepository.countByFarmIdAndSiteId(FARM_ID, SITE_ID)).thenReturn(12L);
        when(alertRepository.findByFarmId(FARM_ID)).thenReturn(List.of(active, resolved));
        when(siteAdjacencyRepository.findAdjacentSiteIds(FARM_ID, SITE_ID)).thenReturn(Set.of(8L));

        SiteSummaryDto dto = service.listSites(FARM_ID).get(0);

        assertThat(dto.id()).isEqualTo(SITE_ID);
        assertThat(dto.zoneCount()).isEqualTo(2);
        assertThat(dto.participatingZoneCount()).isEqualTo(1);
        assertThat(dto.livestockCount()).isEqualTo(12);
        assertThat(dto.activeAlertCount()).isEqualTo(1);
        assertThat(dto.hasAdjacency()).isTrue();
        assertThat(dto.boundaryAreaHectares()).isGreaterThan(0);
    }

    @Test
    void addAdjacencyRejectsSelfAndDuplicate() {
        when(siteRepository.findById(SITE_ID)).thenReturn(Optional.of(site(SITE_ID, "A")));
        assertThatThrownBy(() -> service.addAdjacency(FARM_ID, SITE_ID, SITE_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));

        when(siteRepository.findById(8L)).thenReturn(Optional.of(site(8L, "B")));
        when(siteAdjacencyRepository.findAdjacentSiteIds(FARM_ID, SITE_ID)).thenReturn(Set.of(8L));
        assertThatThrownBy(() -> service.addAdjacency(FARM_ID, SITE_ID, 8L))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.STATE_CONFLICT));
    }

    @Test
    void addAndRemoveAdjacencyDelegateToRepository() {
        when(siteRepository.findById(SITE_ID)).thenReturn(Optional.of(site(SITE_ID, "A")));
        when(siteRepository.findById(8L)).thenReturn(Optional.of(site(8L, "B")));
        when(siteAdjacencyRepository.findAdjacentSiteIds(FARM_ID, SITE_ID)).thenReturn(Set.of());

        service.addAdjacency(FARM_ID, SITE_ID, 8L);
        service.removeAdjacency(FARM_ID, SITE_ID, 8L);

        org.mockito.Mockito.verify(siteAdjacencyRepository)
                .add(FARM_ID, SITE_ID, 8L);
        org.mockito.Mockito.verify(siteAdjacencyRepository)
                .remove(FARM_ID, SITE_ID, 8L);
    }

    @Test
    void adjacentSitesReturnsOnlyListedSites() {
        when(siteRepository.findById(SITE_ID)).thenReturn(Optional.of(site(SITE_ID, "A")));
        when(siteRepository.findByFarmId(FARM_ID)).thenReturn(List.of(
                site(SITE_ID, "A"), site(8L, "B"), site(9L, "C")));
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of());
        when(livestockRepository.countByFarmIdAndSiteId(any(), any())).thenReturn(0L);
        org.mockito.Mockito.lenient().when(siteAdjacencyRepository.findAdjacentSiteIds(any(), any()))
                .thenReturn(Set.of(8L));

        assertThat(service.adjacentSites(FARM_ID, SITE_ID)).extracting(SiteSummaryDto::id)
                .containsExactly(8L);
    }

    @Test
    void disableSiteResolvesAlertsClearsLivestockAndKeepsAdjacency() {
        Site site = site(SITE_ID, "主放牧区");
        Fence boundary = fence(100L, "boundary", true, true);
        when(siteRepository.findById(SITE_ID)).thenReturn(Optional.of(site));
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of(boundary));
        when(siteRepository.save(any(Site.class))).thenAnswer(inv -> inv.getArgument(0));
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of(boundary));
        when(livestockRepository.countByFarmIdAndSiteId(FARM_ID, SITE_ID)).thenReturn(0L);
        when(alertRepository.findByFarmId(FARM_ID)).thenReturn(List.of());
        when(siteAdjacencyRepository.findAdjacentSiteIds(FARM_ID, SITE_ID)).thenReturn(Set.of(8L));

        service.updateStatus(FARM_ID, SITE_ID, "DISABLED");

        assertThat(site.getStatus()).isEqualTo("DISABLED");
        org.mockito.Mockito.verify(fenceAlertInvalidationService)
                .resolveAll(100L, "SITE_DISABLED");
        org.mockito.Mockito.verify(livestockRepository).clearSiteId(SITE_ID);
    }

    @Test
    void deleteSiteRejectsZones() {
        Site site = site(SITE_ID, "主放牧区");
        Fence zone = fence(101L, "sub", true, true);
        when(siteRepository.findById(SITE_ID)).thenReturn(Optional.of(site));
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of(zone));
        when(livestockRepository.countByFarmIdAndSiteId(FARM_ID, SITE_ID)).thenReturn(0L);

        assertThatThrownBy(() -> service.deleteSite(FARM_ID, SITE_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.STATE_CONFLICT));
    }

    @Test
    void deleteEmptySiteRemovesBoundaryAndAdjacency() {
        Site site = site(SITE_ID, "空区");
        Fence boundary = fence(100L, "boundary", true, true);
        when(siteRepository.findById(SITE_ID)).thenReturn(Optional.of(site));
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of(boundary));
        when(livestockRepository.countByFarmIdAndSiteId(FARM_ID, SITE_ID)).thenReturn(0L);

        service.deleteSite(FARM_ID, SITE_ID);

        org.mockito.Mockito.verify(fenceApplicationService).deleteBoundary(100L);
        org.mockito.Mockito.verify(siteAdjacencyRepository).deleteBySiteId(SITE_ID);
        org.mockito.Mockito.verify(siteRepository).deleteById(SITE_ID);
    }

    @Test
    void createSiteCreatesBoundaryAndZonesAtomically() {
        Site saved = site(SITE_ID, "新区域");
        when(siteRepository.findByFarmIdAndNameAndStatus(FARM_ID, "新区域", "ACTIVE"))
                .thenReturn(Optional.empty());
        when(fenceQuotaPort.resolveFenceManagementLimitForCurrentTenant()).thenReturn(10);
        when(fenceRepository.countByFarmId(FARM_ID)).thenReturn(2L);
        when(siteRepository.save(any(Site.class))).thenReturn(saved);
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of());
        when(livestockRepository.countByFarmIdAndSiteId(FARM_ID, SITE_ID)).thenReturn(0L);
        when(siteAdjacencyRepository.findAdjacentSiteIds(FARM_ID, SITE_ID)).thenReturn(Set.of());

        service.createSite(new CreateSiteCommand(FARM_ID, " 新区域 ", null,
                new CreateSiteCommand.BoundaryInput(List.of(
                        new GpsCoordinate("37.000", "122.000"),
                        new GpsCoordinate("37.000", "122.010"),
                        new GpsCoordinate("37.010", "122.010"),
                        new GpsCoordinate("37.010", "122.000")), "device"),
                List.of(new CreateSiteCommand.ZoneInput("3号", List.of(
                        new GpsCoordinate("37.001", "122.001"),
                        new GpsCoordinate("37.001", "122.005"),
                        new GpsCoordinate("37.005", "122.005"),
                        new GpsCoordinate("37.005", "122.001")), "manual", "ALERTS"))));

        org.mockito.ArgumentCaptor<com.smartlivestock.ranch.application.command.CreateFenceCommand> captor =
                org.mockito.ArgumentCaptor.forClass(com.smartlivestock.ranch.application.command.CreateFenceCommand.class);
        verify(fenceApplicationService, org.mockito.Mockito.times(2)).createFence(captor.capture());
        assertThat(captor.getAllValues().get(0).fenceType()).isEqualTo("boundary");
        assertThat(captor.getAllValues().get(0).alertOnExit()).isFalse();
        assertThat(captor.getAllValues().get(1).fenceType()).isEqualTo("sub");
        assertThat(captor.getAllValues().get(1).alertOnExit()).isTrue();
        assertThat(captor.getAllValues().get(1).siteId()).isEqualTo(SITE_ID);
    }

    @Test
    void createSiteRejectsQuotaOverflowBeforeSaving() {
        when(siteRepository.findByFarmIdAndNameAndStatus(FARM_ID, "新区域", "ACTIVE"))
                .thenReturn(Optional.empty());
        when(fenceQuotaPort.resolveFenceManagementLimitForCurrentTenant()).thenReturn(2);
        when(fenceRepository.countByFarmId(FARM_ID)).thenReturn(2L);

        assertThatThrownBy(() -> service.createSite(new CreateSiteCommand(FARM_ID, "新区域", null,
                new CreateSiteCommand.BoundaryInput(List.of(), "device"), List.of())))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.STATE_CONFLICT));
        verify(siteRepository, org.mockito.Mockito.never()).save(any(Site.class));
    }

    @Test
    void getSiteReturnsBoundaryAndZones() {
        Site site = site(SITE_ID, "主放牧区");
        Fence boundary = fence(100L, "boundary", true, true);
        Fence zone = fence(101L, "sub", true, true);
        when(siteRepository.findById(SITE_ID)).thenReturn(Optional.of(site));
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of(boundary, zone));
        when(livestockRepository.countByFarmIdAndSiteId(FARM_ID, SITE_ID)).thenReturn(0L);
        when(alertRepository.findByFarmId(FARM_ID)).thenReturn(List.of());
        when(siteAdjacencyRepository.findAdjacentSiteIds(FARM_ID, SITE_ID)).thenReturn(Set.of());

        SiteDetailDto dto = service.getSite(FARM_ID, SITE_ID);

        assertThat(dto.boundary()).isNotNull();
        assertThat(dto.boundary().id()).isEqualTo(100L);
        assertThat(dto.zones()).extracting(z -> z.id()).containsExactly(101L);
    }

    @Test
    void renameTrimsAndSaves() {
        Site site = site(SITE_ID, "旧名");
        when(siteRepository.findById(SITE_ID)).thenReturn(Optional.of(site));
        when(siteRepository.findByFarmIdAndNameAndStatus(FARM_ID, "新名", "ACTIVE"))
                .thenReturn(Optional.empty());
        when(siteRepository.save(any(Site.class))).thenAnswer(inv -> inv.getArgument(0));
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of());
        when(livestockRepository.countByFarmIdAndSiteId(FARM_ID, SITE_ID)).thenReturn(0L);
        when(siteAdjacencyRepository.findAdjacentSiteIds(FARM_ID, SITE_ID)).thenReturn(Set.of());

        SiteDetailDto dto = service.renameSite(FARM_ID, SITE_ID, "  新名  ");

        assertThat(dto.name()).isEqualTo("新名");
        assertThat(site.getName()).isEqualTo("新名");
    }

    @Test
    void renameRejectsBlankName() {
        when(siteRepository.findById(SITE_ID)).thenReturn(Optional.of(site(SITE_ID, "旧名")));

        assertThatThrownBy(() -> service.renameSite(FARM_ID, SITE_ID, "  "))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void renameRejectsDuplicateActiveName() {
        Site current = site(SITE_ID, "旧名");
        Site other = site(8L, "重名");
        when(siteRepository.findById(SITE_ID)).thenReturn(Optional.of(current));
        when(siteRepository.findByFarmIdAndNameAndStatus(FARM_ID, "重名", "ACTIVE"))
                .thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.renameSite(FARM_ID, SITE_ID, "重名"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.STATE_CONFLICT));
    }

    @Test
    void getSiteRejectsCrossFarmOrUnknown() {
        Site otherFarm = new Site(99L, "其他农场");
        otherFarm.setId(SITE_ID);
        when(siteRepository.findById(SITE_ID)).thenReturn(Optional.of(otherFarm));
        assertThatThrownBy(() -> service.getSite(FARM_ID, SITE_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode())
                        .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private static Site site(long id, String name) {
        Site site = new Site(FARM_ID, name);
        site.setId(id);
        return site;
    }

    private static Fence fence(long id, String type, boolean active, boolean alertOnExit) {
        Fence fence = new Fence();
        fence.setId(id);
        fence.setFarmId(FARM_ID);
        fence.setSiteId(SITE_ID);
        fence.setFenceType(type);
        fence.setVertices(List.of(
                new GpsCoordinate(new BigDecimal("37.0000"), new BigDecimal("122.0000")),
                new GpsCoordinate(new BigDecimal("37.0000"), new BigDecimal("122.0010")),
                new GpsCoordinate(new BigDecimal("37.0010"), new BigDecimal("122.0010")),
                new GpsCoordinate(new BigDecimal("37.0010"), new BigDecimal("122.0000"))));
        if (!active) {
            fence.disable();
        }
        fence.setAlertOnExit(alertOnExit);
        return fence;
    }
}
