package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.dto.FarmTileAssignmentDto;
import com.smartlivestock.ranch.application.dto.FarmTileStatusDto;
import com.smartlivestock.ranch.application.dto.TileSourceDto;
import com.smartlivestock.ranch.domain.model.FarmTileTask;
import com.smartlivestock.ranch.domain.model.TileDownloadLog;
import com.smartlivestock.ranch.domain.model.TileGenerationTask;
import com.smartlivestock.ranch.domain.model.TileRegion;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.ranch.domain.repository.FarmTileTaskRepository;
import com.smartlivestock.ranch.domain.repository.TileGenerationTaskRepository;
import com.smartlivestock.ranch.domain.repository.TileDownloadLogRepository;
import com.smartlivestock.ranch.domain.repository.TileRegionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TileAdminServiceTest {

    @Mock private TileRegionRepository tileRegionRepository;
    @Mock private TileGenerationTaskRepository tileGenerationTaskRepository;
    @Mock private FarmTileTaskRepository farmTileTaskRepository;
    @Mock private TileDownloadLogRepository tileDownloadLogRepository;
    @Mock private IdentityQueryPort identityQueryPort;

    private TileAdminService createService() {
        var svc = new TileAdminService(tileRegionRepository, tileGenerationTaskRepository,
                farmTileTaskRepository, tileDownloadLogRepository, identityQueryPort);
        return svc;
    }

    @Test
    void handleFarmTileDetection_matchingRegion_createsReadyTask() {
        TileRegion region = new TileRegion("changsha", 112.8, 28.1, 113.1, 28.4);
        region.setId(1L);
        region.setStatus("ready");
        when(tileRegionRepository.findIntersecting(112.8, 28.1, 113.1, 28.4))
                .thenReturn(List.of(region));
        when(farmTileTaskRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var svc = createService();
        FarmTileStatusDto result = svc.handleFarmTileDetection(1L,
                new double[]{112.8, 28.1, 113.1, 28.4}, 0.8);

        assertEquals(1, result.regions().size());
        assertFalse(result.coverageWarning());
        verify(farmTileTaskRepository).save(any(FarmTileTask.class));
    }

    @Test
    void handleFarmTileDetection_noCoverage_createsGenerationTask() {
        when(tileRegionRepository.findIntersecting(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(List.of());
        when(tileGenerationTaskRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var svc = createService();
        FarmTileStatusDto result = svc.handleFarmTileDetection(1L,
                new double[]{116.0, 39.5, 116.5, 40.0}, 0.1);

        assertTrue(result.regions().isEmpty());
        verify(tileGenerationTaskRepository).save(any());
    }

    @Test
    void handleFarmTileDetection_lowCoverage_createsCustomRegion() {
        when(tileRegionRepository.findIntersecting(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(List.of());
        when(tileGenerationTaskRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var svc = createService();
        FarmTileStatusDto result = svc.handleFarmTileDetection(1L,
                new double[]{112.9, 28.15, 113.05, 28.2}, 0.2);

        assertTrue(result.regions().isEmpty());
        verify(tileGenerationTaskRepository).save(any());
    }

    @Test
    void getFarmTileSources_returnsReadySources() {
        FarmTileTask task = new FarmTileTask(1L, 10L);
        task.setStatus("ready");
        when(farmTileTaskRepository.findByFarmId(1L)).thenReturn(List.of(task));

        TileRegion region = new TileRegion("changsha", 112.8, 28.1, 113.1, 28.4);
        region.setId(10L);
        region.setStatus("ready");
        when(tileRegionRepository.findAllByIds(List.of(10L))).thenReturn(List.of(region));

        var svc = createService();
        List<TileSourceDto> sources = svc.getFarmTileSources(1L);

        assertEquals(1, sources.size());
        assertEquals("changsha", sources.get(0).sourceName());
        assertTrue(sources.get(0).tileUrl().contains("/tiles/changsha/"));
    }

    @Test
    void requestFarmTileGeneration_withReadyRegion_linksFarmTileTask() {
        TileRegion region = new TileRegion("custom-farm-1", 112.8, 28.1, 113.1, 28.4);
        region.setId(10L);
        region.setStatus("ready");
        when(tileRegionRepository.findIntersecting(112.8, 28.1, 113.1, 28.4))
                .thenReturn(List.of(region));
        when(farmTileTaskRepository.findByFarmIdAndRegionId(1L, 10L))
                .thenReturn(Optional.empty());
        when(farmTileTaskRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var svc = createService();
        FarmTileStatusDto result = svc.requestFarmTileGeneration(1L,
                new double[]{112.8, 28.1, 113.1, 28.4});

        assertEquals(1, result.regions().size());
        verify(farmTileTaskRepository).save(any(FarmTileTask.class));
        verify(tileGenerationTaskRepository, never()).save(any());
    }

    @Test
    void requestFarmTileGeneration_noCoverage_createsTaskOnce() {
        when(tileRegionRepository.findIntersecting(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(List.of());
        when(tileGenerationTaskRepository.findByStatus("pending")).thenReturn(List.of());
        when(tileGenerationTaskRepository.findByStatus("running")).thenReturn(List.of());
        when(tileGenerationTaskRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(farmTileTaskRepository.findByFarmId(1L)).thenReturn(List.of());

        var svc = createService();
        FarmTileStatusDto result = svc.requestFarmTileGeneration(1L,
                new double[]{116.0, 39.5, 116.5, 40.0});

        assertTrue(result.regions().isEmpty());
        verify(tileGenerationTaskRepository).save(any(TileGenerationTask.class));
    }

    @Test
    void requestFarmTileGeneration_inflightTask_doesNotDuplicate() {
        when(tileRegionRepository.findIntersecting(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(List.of());
        TileGenerationTask inflight = new TileGenerationTask(
                "custom-farm-1", 116.0, 39.5, 116.5, 40.0, 11, 15);
        when(tileGenerationTaskRepository.findByStatus("pending")).thenReturn(List.of(inflight));
        when(farmTileTaskRepository.findByFarmId(1L)).thenReturn(List.of());

        var svc = createService();
        svc.requestFarmTileGeneration(1L, new double[]{116.0, 39.5, 116.5, 40.0});

        verify(tileGenerationTaskRepository, never()).save(any());
    }

    /**
     * 议题 #113：FarmTileStatusDto 组装必须从 identity 端口补出 farmName，
     * 且与牧场数据一致（App 端嵌套结构消费方不受影响）。
     */
    @Test
    void getFarmTileStatus_fillsFarmNameFromIdentityPort() {
        when(farmTileTaskRepository.findByFarmId(1L)).thenReturn(List.of());
        when(tileRegionRepository.findByStatus("ready")).thenReturn(List.of());
        when(identityQueryPort.findFarmById(1L)).thenReturn(Optional.of(
                new FarmInfo(1L, 1L, "牧场甲", null, null)));

        var svc = createService();
        FarmTileStatusDto result = svc.getFarmTileStatus(1L);

        assertNotNull(result.farmName());
        assertEquals("牧场甲", result.farmName());
    }

    /**
     * 议题 #113：farm-tasks 扁平明细行——每行一个 farm×region 关联，farmName
     * 与牧场一致，tileStatus/regionName/lastDownloadAt 全部在顶层键位下发
     * （对齐前端 tile_admin_api_repository._parseFarmStatus 的解析）。
     */
    @Test
    void listFarmTileAssignments_flattensFarmRegionRowsWithNames() {
        FarmTileTask task1 = new FarmTileTask(1L, 10L);
        task1.setId(100L);
        task1.setStatus("ready");
        FarmTileTask task2 = new FarmTileTask(2L, 11L);
        task2.setId(200L);
        task2.setStatus("pending");
        when(farmTileTaskRepository.findAll()).thenReturn(List.of(task1, task2));

        TileRegion r10 = new TileRegion("changsha", 112.8, 28.1, 113.1, 28.4);
        r10.setId(10L);
        TileRegion r11 = new TileRegion("zhuzhou", 113.0, 27.8, 113.4, 28.1);
        r11.setId(11L);
        when(tileRegionRepository.findAllByIds(List.of(10L, 11L))).thenReturn(List.of(r10, r11));

        when(identityQueryPort.findFarmById(1L)).thenReturn(Optional.of(
                new FarmInfo(1L, 1L, "牧场甲", null, null)));
        when(identityQueryPort.findFarmById(2L)).thenReturn(Optional.of(
                new FarmInfo(2L, 1L, "牧场乙", null, null)));

        TileDownloadLog log = new TileDownloadLog(100L, 9L);
        log.setFinishedAt(Instant.parse("2026-12-14T04:47:58Z"));
        when(tileDownloadLogRepository.findByFarmTileTaskId(100L)).thenReturn(List.of(log));

        var svc = createService();
        List<FarmTileAssignmentDto> rows = svc.listFarmTileAssignments();

        assertEquals(2, rows.size());
        FarmTileAssignmentDto row1 = rows.stream()
                .filter(r -> r.farmId().equals(1L)).findFirst().orElseThrow();
        assertEquals("牧场甲", row1.farmName());
        assertEquals("ready", row1.tileStatus());
        assertEquals("changsha", row1.regionName());
        assertEquals("2026-12-14T04:47:58Z", row1.lastDownloadAt());
        FarmTileAssignmentDto row2 = rows.stream()
                .filter(r -> r.farmId().equals(2L)).findFirst().orElseThrow();
        assertEquals("牧场乙", row2.farmName());
        assertEquals("pending", row2.tileStatus());
        assertEquals("zhuzhou", row2.regionName());
        assertNull(row2.lastDownloadAt());
    }
}
