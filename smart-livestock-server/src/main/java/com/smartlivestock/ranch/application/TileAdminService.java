package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.dto.FarmTileAssignmentDto;
import com.smartlivestock.ranch.application.dto.FarmTileStatusDto;
import com.smartlivestock.ranch.application.dto.TileGenerationTaskDto;
import com.smartlivestock.ranch.application.dto.TileRegionDto;
import com.smartlivestock.ranch.application.dto.TileSourceDto;
import com.smartlivestock.ranch.domain.model.FarmTileTask;
import com.smartlivestock.ranch.domain.model.TileGenerationTask;
import com.smartlivestock.ranch.domain.model.TileRegion;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.ranch.domain.repository.FarmTileTaskRepository;
import com.smartlivestock.ranch.domain.repository.TileGenerationTaskRepository;
import com.smartlivestock.ranch.domain.repository.TileDownloadLogRepository;
import com.smartlivestock.ranch.domain.repository.TileRegionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TileAdminService {

    private final TileRegionRepository tileRegionRepository;
    private final TileGenerationTaskRepository tileGenerationTaskRepository;
    private final FarmTileTaskRepository farmTileTaskRepository;
    private final TileDownloadLogRepository tileDownloadLogRepository;
    private final IdentityQueryPort identityQueryPort;

    @Value("${app.tile-server.base-url:http://172.22.1.123:18080}")
    private String tileServerBaseUrl;

    @Transactional(readOnly = true)
    public List<TileRegionDto> listRegions() {
        return tileRegionRepository.findAll().stream().map(TileRegionDto::from).toList();
    }

    @Transactional(readOnly = true)
    public List<TileGenerationTaskDto> listTasks(String status) {
        List<TileGenerationTask> tasks = status != null
                ? tileGenerationTaskRepository.findByStatus(status)
                : tileGenerationTaskRepository.findAll();
        return tasks.stream().map(TileGenerationTaskDto::from).toList();
    }

    @Transactional(readOnly = true)
    public TileGenerationTaskDto getTask(Long id) {
        return tileGenerationTaskRepository.findById(id)
                .map(TileGenerationTaskDto::from)
                .orElseThrow(() -> new com.smartlivestock.shared.common.ApiException(
                        com.smartlivestock.shared.common.ErrorCode.RESOURCE_NOT_FOUND, "任务不存在: " + id));
    }

    @Transactional
    public TileGenerationTaskDto createTask(String regionName, double minLon, double minLat,
                                             double maxLon, double maxLat, int minZoom, int maxZoom,
                                             Double coverageRatio, boolean customRegion) {
        TileGenerationTask task = new TileGenerationTask(regionName, minLon, minLat, maxLon, maxLat, minZoom, maxZoom);
        task.setCoverageRatio(coverageRatio);
        task.setCustomRegion(customRegion);
        TileGenerationTask saved = tileGenerationTaskRepository.save(task);
        return TileGenerationTaskDto.from(saved);
    }

    @Transactional
    public TileGenerationTaskDto updateTaskStatus(Long id, String status, Integer tileCount,
                                                    Double fileSizeMb, String errorMessage, String progress) {
        TileGenerationTask task = tileGenerationTaskRepository.findById(id)
                .orElseThrow(() -> new com.smartlivestock.shared.common.ApiException(
                        com.smartlivestock.shared.common.ErrorCode.RESOURCE_NOT_FOUND, "任务不存在: " + id));
        task.setStatus(status);
        if (tileCount != null) task.setTileCount(tileCount);
        if (fileSizeMb != null) task.setFileSizeMb(fileSizeMb);
        if (errorMessage != null) task.setErrorMessage(errorMessage);
        if (progress != null) task.setProgress(progress);
        if ("running".equals(status)) task.setStartedAt(Instant.now());
        if ("done".equals(status) || "failed".equals(status)) task.setFinishedAt(Instant.now());

        if ("done".equals(status)) {
            advanceFarmTileTasks(task);
        }

        TileGenerationTask saved = tileGenerationTaskRepository.save(task);
        return TileGenerationTaskDto.from(saved);
    }

    @Transactional
    public FarmTileStatusDto handleFarmTileDetection(Long farmId, double[] bbox, double coverageRatio) {
        List<TileRegion> intersecting = tileRegionRepository.findIntersecting(
                bbox[0], bbox[1], bbox[2], bbox[3]);

        boolean coverageWarning = coverageRatio >= 0.3 && coverageRatio < 0.5;

        if (intersecting.isEmpty() || coverageRatio < 0.3) {
            TileGenerationTask genTask = new TileGenerationTask(
                    "custom-farm-" + farmId, bbox[0], bbox[1], bbox[2], bbox[3], 11, 15);
            genTask.setCoverageRatio(coverageRatio);
            genTask.setCustomRegion(true);
            tileGenerationTaskRepository.save(genTask);

            List<FarmTileStatusDto.RegionStatus> regions = List.of();
            return new FarmTileStatusDto(farmId, farmNameOf(farmId), regions,
                    coverageRatio, coverageRatio < 0.3);
        }

        for (TileRegion region : intersecting) {
            if (farmTileTaskRepository.findByFarmIdAndRegionId(farmId, region.getId()).isPresent()) {
                continue;
            }
            FarmTileTask farmTask = new FarmTileTask(farmId, region.getId());
            String taskStatus = "ready".equals(region.getStatus()) ? "ready" : "pending";
            farmTask.setStatus(taskStatus);
            farmTileTaskRepository.save(farmTask);
        }

        List<FarmTileStatusDto.RegionStatus> regionStatuses = intersecting.stream()
                .map(r -> new FarmTileStatusDto.RegionStatus(
                        r.getId(), r.getName(), r.getStatus(), r.getFileSize(), r.getFileName(), r.getMd5()))
                .toList();

        return new FarmTileStatusDto(farmId, farmNameOf(farmId), regionStatuses,
                coverageRatio, coverageWarning);
    }

    /**
     * Owner/App 端主动请求离线瓦片：先关联已生成的覆盖区域（修复 custom 生成任务不自动关联
     * 农场的断链——worker 生成完 region 后 farm_tile_task 缺失），无覆盖时去重创建 custom
     * 生成任务（owner 反复触发不堆积 pending）。
     */
    @Transactional
    public FarmTileStatusDto requestFarmTileGeneration(Long farmId, double[] bbox) {
        List<TileRegion> intersecting = tileRegionRepository.findIntersecting(
                bbox[0], bbox[1], bbox[2], bbox[3]);
        if (!intersecting.isEmpty()) {
            // 已有覆盖区域：建立/刷新 farm_tile_task 关联（coverageRatio=1.0 走关联分支）
            return handleFarmTileDetection(farmId, bbox, 1.0);
        }
        String regionName = "custom-farm-" + farmId;
        if (!hasInflightTask(regionName)) {
            TileGenerationTask task = new TileGenerationTask(
                    regionName, bbox[0], bbox[1], bbox[2], bbox[3], 11, 15);
            task.setCustomRegion(true);
            tileGenerationTaskRepository.save(task);
        }
        return getFarmTileStatus(farmId);
    }

    private boolean hasInflightTask(String regionName) {
        return tileGenerationTaskRepository.findByStatus("pending").stream()
                    .anyMatch(t -> regionName.equals(t.getRegionName()))
                || tileGenerationTaskRepository.findByStatus("running").stream()
                    .anyMatch(t -> regionName.equals(t.getRegionName()));
    }

    @Transactional(readOnly = true)
    public FarmTileStatusDto getFarmTileStatus(Long farmId) {
        // App-side listing: every ready region in the tile registry (which
        // mirrors the tileserver volume), so any region is downloadable from
        // any ranch. Regions auto-linked to this farm (bbox intersect) come
        // first, the rest follow alphabetically.
        List<FarmTileTask> tasks = farmTileTaskRepository.findByFarmId(farmId);
        java.util.Map<Long, FarmTileTask> taskByRegion = tasks.stream()
                .collect(java.util.stream.Collectors.toMap(FarmTileTask::getRegionId, t -> t, (a, b) -> a));
        List<TileRegion> regions = tileRegionRepository.findByStatus("ready");
        List<FarmTileStatusDto.RegionStatus> regionStatuses = regions.stream()
                .map(r -> {
                    FarmTileTask task = taskByRegion.get(r.getId());
                    // Linked farms keep their task status; unlinked regions are
                    // directly downloadable, so the registry status is used.
                    String status = task != null ? task.getStatus() : r.getStatus();
                    // file_size must come from the registry: task rows created
                    // before the region was registered carry 0.
                    return new FarmTileStatusDto.RegionStatus(
                            r.getId(),
                            r.getName(),
                            status,
                            r.getFileSize(),
                            r.getFileName(),
                            r.getMd5());
                })
                .sorted(java.util.Comparator
                        .comparing((FarmTileStatusDto.RegionStatus r) ->
                                taskByRegion.containsKey(r.regionId()) ? 0 : 1)
                        .thenComparing(FarmTileStatusDto.RegionStatus::regionName))
                .toList();
        return new FarmTileStatusDto(farmId, farmNameOf(farmId), regionStatuses, 0, false);
    }

    /**
     * 管理端「牧场分配」视图（议题 #113）：farm_tile_task 的扁平明细行——每行一个
     * 牧场×区域瓦片关联，键位（farmName/tileStatus/regionName/lastDownloadAt）直接
     * 对齐前端 tile_admin_api_repository 的顶层解析，页面无需前端配套改动即可渲染。
     */
    @Transactional(readOnly = true)
    public List<FarmTileAssignmentDto> listFarmTileAssignments() {
        List<FarmTileTask> tasks = farmTileTaskRepository.findAll();
        java.util.Map<Long, String> farmNames = tasks.stream()
                .map(FarmTileTask::getFarmId)
                .distinct()
                .collect(java.util.stream.Collectors.toMap(f -> f, this::farmNameOf, (a, b) -> a));
        List<Long> regionIds = tasks.stream().map(FarmTileTask::getRegionId).toList();
        java.util.Map<Long, TileRegion> regionMap = tileRegionRepository.findAllByIds(regionIds).stream()
                .collect(java.util.stream.Collectors.toMap(TileRegion::getId, r -> r));
        return tasks.stream()
                .map(t -> {
                    TileRegion region = regionMap.get(t.getRegionId());
                    return new FarmTileAssignmentDto(
                            t.getFarmId(),
                            farmNames.get(t.getFarmId()),
                            t.getStatus(),
                            region != null ? region.getName() : "unknown",
                            latestDownloadAtOf(t.getId()));
                })
                .sorted(java.util.Comparator
                        .comparing(FarmTileAssignmentDto::farmName,
                                java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()))
                        .thenComparing(FarmTileAssignmentDto::regionName,
                                java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .toList();
    }

    /** 该瓦片关联最近一次下载时间（优先完成时间，中断取开始时间），无日志时 null。 */
    private String latestDownloadAtOf(Long farmTileTaskId) {
        return tileDownloadLogRepository.findByFarmTileTaskId(farmTileTaskId).stream()
                .map(l -> l.getFinishedAt() != null ? l.getFinishedAt() : l.getStartedAt())
                .filter(java.util.Objects::nonNull)
                .max(Instant::compareTo)
                .map(Instant::toString)
                .orElse(null);
    }

    /** 牧场名经 identity ACL 端口查询；牧场已删等缺失场景返回 null，由前端兜底。 */
    private String farmNameOf(Long farmId) {
        return identityQueryPort.findFarmById(farmId)
                .map(FarmInfo::name)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<TileSourceDto> getFarmTileSources(Long farmId) {
        List<FarmTileTask> tasks = farmTileTaskRepository.findByFarmId(farmId).stream()
                .filter(t -> "ready".equals(t.getStatus()) || "downloaded".equals(t.getStatus()))
                .toList();
        List<Long> regionIds = tasks.stream().map(FarmTileTask::getRegionId).toList();
        java.util.Map<Long, TileRegion> regionMap = tileRegionRepository.findAllByIds(regionIds).stream()
                .collect(java.util.stream.Collectors.toMap(TileRegion::getId, r -> r));
        return tasks.stream()
                .map(t -> regionMap.get(t.getRegionId()))
                .filter(java.util.Objects::nonNull)
                .filter(r -> "ready".equals(r.getStatus()))
                .map(r -> new TileSourceDto(r.getName(),
                        tileServerBaseUrl + "/tiles/" + r.getName() + "/{z}/{x}/{y}.png"))
                .toList();
    }

    @Transactional
    public TileRegionDto upsertRegion(String name, double minLon, double minLat, double maxLon, double maxLat,
                                       int minZoom, int maxZoom, String fileName, Long fileSize,
                                       String md5, String status) {
        TileRegion existing = tileRegionRepository.findByName(name).orElse(null);
        if (existing != null) {
            existing.setMinLon(minLon); existing.setMinLat(minLat);
            existing.setMaxLon(maxLon); existing.setMaxLat(maxLat);
            existing.setMinZoom(minZoom); existing.setMaxZoom(maxZoom);
            existing.setFileName(fileName); existing.setFileSize(fileSize);
            existing.setMd5(md5); existing.setStatus(status);
            existing.setGeneratedAt(Instant.now());
            return TileRegionDto.from(tileRegionRepository.save(existing));
        }
        TileRegion region = new TileRegion(name, minLon, minLat, maxLon, maxLat);
        region.setMinZoom(minZoom); region.setMaxZoom(maxZoom);
        region.setFileName(fileName); region.setFileSize(fileSize);
        region.setMd5(md5); region.setStatus(status);
        region.setGeneratedAt(Instant.now());
        return TileRegionDto.from(tileRegionRepository.save(region));
    }

    private void advanceFarmTileTasks(TileGenerationTask task) {
        if (task.getRegionId() != null) {
            List<FarmTileTask> pending = farmTileTaskRepository.findByRegionIdAndStatus(
                    task.getRegionId(), "pending");
            for (FarmTileTask ft : pending) {
                ft.setStatus("ready");
                farmTileTaskRepository.save(ft);
            }
        }
    }
}
