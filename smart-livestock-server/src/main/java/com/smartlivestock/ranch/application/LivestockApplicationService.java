package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.dto.LivestockDto;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.Site;
import com.smartlivestock.shared.domain.LivestockSpecies;
import com.smartlivestock.ranch.domain.port.HealthQueryPort;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.IoTCommandPort;
import com.smartlivestock.ranch.domain.port.dto.DeviceBrief;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
import com.smartlivestock.ranch.application.command.CreateLivestockCommand;
import com.smartlivestock.ranch.application.command.UpdateLivestockCommand;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.application.signal.SignalEventType;
import com.smartlivestock.ranch.application.signal.SignalLocationProjectionService;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LivestockApplicationService {

    private final LivestockRepository livestockRepository;
    private final SiteRepository siteRepository;
    private final HealthQueryPort healthQueryPort;
    private final IoTQueryPort iotQueryPort;
    private final IoTCommandPort iotCommandPort;
    private final SignalRevisionService signalRevisionService;
    private final SignalLocationProjectionService signalLocationProjectionService;

    @Transactional
    public LivestockDto createLivestock(CreateLivestockCommand command) {
        if (livestockRepository.findByLivestockCode(command.livestockCode()).isPresent()) {
            throw new ApiException(ErrorCode.DUPLICATE_RESOURCE,
                    "error.livestockCodeDuplicate", new Object[]{command.livestockCode()});
        }
        Livestock livestock = new Livestock();
        livestock.setFarmId(command.farmId());
        livestock.setLivestockCode(command.livestockCode());
        livestock.setBreed(LivestockAttributes.normalizeBreed(command.breed()));
        livestock.setGender(LivestockAttributes.normalizeGender(command.gender()));
        livestock.setBirthDate(command.birthDate());
        livestock.setWeight(command.weight());
        livestock.setSpecies(LivestockSpecies.fromCode(command.species()));
        Livestock saved = livestockRepository.save(livestock);
        signalRevisionService.bumpStatus(
                command.farmId(), SignalEventType.LIVESTOCK_CHANGED,
                "LIVESTOCK", saved.getId());
        return withSiteName(LivestockDto.from(saved));
    }

    @Transactional(readOnly = true)
    public LivestockDto getLivestock(Long id) {
        Livestock livestock = livestockRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "error.livestockNotFound", new Object[]{id}));
        HealthQueryPort.LivestockHealthState health = healthQueryPort.findHealthByLivestockId(id).orElse(null);
        LivestockDto dto = LivestockDto.detail(livestock, health);
        List<DeviceBrief> devices = iotQueryPort.findActiveDevicesByLivestockIds(List.of(id))
                .getOrDefault(id, List.of());
        // Nullable epidemic mark state for the detail page's mark-diseased
        // entry (plan Task 6): absent state renders as the unmarked branch.
        HealthQueryPort.MarkedSourceState markedSource =
                healthQueryPort.findMarkedSourceByLivestockId(id).orElse(null);
        return withSiteName(dto.withDevices(devices).withMarkedSource(markedSource));
    }

    @Transactional(readOnly = true)
    public List<LivestockDto> listByFarm(Long farmId) {
        List<Livestock> livestock = livestockRepository.findByFarmId(farmId);
        // NIX-198: derive health from the same snapshots the map markers use
        // — the static health_status column is a registration default with
        // no business writer (dashboard counts and map points consume this
        // list too, so all surfaces share one vocabulary).
        Map<Long, HealthQueryPort.LivestockHealthState> healthByLivestockId =
                healthQueryPort.findHealthByFarmId(farmId).stream()
                        .collect(Collectors.toMap(
                                HealthQueryPort.LivestockHealthState::livestockId,
                                h -> h, (a, b) -> a));
        return withSiteNames(livestock.stream()
                .map(l -> LivestockDto.from(l, healthByLivestockId.get(l.getId())))
                .toList());
    }

    @Transactional
    public void updatePosition(Long id, BigDecimal lat, BigDecimal lng) {
        Livestock livestock = livestockRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "error.livestockNotFound", new Object[]{id}));
        Long deviceId = iotQueryPort.findActiveDevicesByLivestockIds(List.of(id))
                .getOrDefault(id, List.of())
                .stream()
                .findFirst()
                .map(com.smartlivestock.ranch.domain.port.dto.DeviceBrief::deviceId)
                .orElse(null);
        if (deviceId == null) {
            throw new ApiException(ErrorCode.STATE_CONFLICT,
                    "error.deviceNotFound", new Object[]{id});
        }
        signalLocationProjectionService.projectCurrentFix(
                livestock.getId(),
                livestock.getFarmId(),
                deviceId,
                lat,
                lng,
                null,
                Instant.now(),
                "HTTP"
        );
        signalRevisionService.bumpStatus(
                livestock.getFarmId(), SignalEventType.LIVESTOCK_CHANGED,
                "LIVESTOCK", livestock.getId());
    }

    @Transactional
    public LivestockDto updateLivestock(Long id, UpdateLivestockCommand command) {
        Livestock livestock = livestockRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "error.livestockNotFound", new Object[]{id}));
        if (command.livestockCode() != null && !command.livestockCode().equals(livestock.getLivestockCode())) {
            livestockRepository.findByLivestockCode(command.livestockCode())
                    .ifPresent(existing -> {
                        if (!existing.getId().equals(id)) {
                            throw new ApiException(ErrorCode.DUPLICATE_RESOURCE,
                                    "error.livestockCodeDuplicate", new Object[]{command.livestockCode()});
                        }
                    });
        }
        String breed = command.breed() != null
                ? LivestockAttributes.normalizeBreed(command.breed())
                : livestock.getBreed();
        String gender = command.gender() != null
                ? LivestockAttributes.normalizeGender(command.gender())
                : livestock.getGender();
        livestock.updateInfo(
                command.livestockCode() != null ? command.livestockCode() : livestock.getLivestockCode(),
                breed, gender, command.birthDate(), command.weight());
        Livestock saved = livestockRepository.save(livestock);
        signalRevisionService.bumpStatus(
                livestock.getFarmId(), SignalEventType.LIVESTOCK_CHANGED,
                "LIVESTOCK", saved.getId());
        return withSiteName(LivestockDto.from(saved));
    }

    @Transactional
    public void deleteLivestock(Long id) {
        Livestock livestock = livestockRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "error.livestockNotFound", new Object[]{id}));
        // Cascade: uninstall all active devices before deleting
        iotCommandPort.removeAllActiveInstallations(id);
        livestockRepository.deleteById(id);
        signalRevisionService.bumpStatus(
                livestock.getFarmId(), SignalEventType.LIVESTOCK_CHANGED,
                "LIVESTOCK", livestock.getId());
    }

    /**
     * Paginated livestock query with optional keyword search.
     */
    @Transactional(readOnly = true)
    public LivestockPage listByFarm(Long farmId, String keyword, int page, int pageSize) {
        String kw = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;
        int safePage = Math.max(1, page);
        int offset = (safePage - 1) * pageSize;
        // NIX-198: same snapshot-derived health as the unpaginated list —
        // the management list page must not disagree with the map markers.
        Map<Long, HealthQueryPort.LivestockHealthState> healthByLivestockId =
                healthQueryPort.findHealthByFarmId(farmId).stream()
                        .collect(Collectors.toMap(
                                HealthQueryPort.LivestockHealthState::livestockId,
                                h -> h, (a, b) -> a));
       List<LivestockDto> items;
        long total;
        if (kw != null) {
            // The breed column holds canonical codes, while the app shows
            // localized breed names; resolve the keyword to canonical codes so
            // searching a visible name (安格斯) finds those animals. The
            // sentinel keeps the IN clause valid when no breed matches.
            List<String> breedCodes = LivestockAttributes.resolveBreedCodes(kw);
            if (breedCodes.isEmpty()) {
                breedCodes = List.of("__NO_BREED__");
            }
            items = livestockRepository.findByFarmIdAndKeyword(farmId, kw, breedCodes, offset, pageSize)
                    .stream()
                    .map(l -> LivestockDto.from(l, healthByLivestockId.get(l.getId())))
                    .toList();
            total = livestockRepository.countByFarmIdAndKeyword(farmId, kw, breedCodes);
        } else {
           items = livestockRepository.findByFarmIdPaged(farmId, offset, pageSize)
                   .stream()
                   .map(l -> LivestockDto.from(l, healthByLivestockId.get(l.getId())))
                   .toList();
            total = livestockRepository.countByFarmIdPaged(farmId);
        }
        // Enrich with device info
        List<Long> livestockIds = items.stream().map(LivestockDto::id).toList();
        Map<Long, List<DeviceBrief>> deviceMap = iotQueryPort.findActiveDevicesByLivestockIds(livestockIds);
        items = items.stream()
                .map(dto -> dto.withDevices(deviceMap.getOrDefault(dto.id(), List.of())))
                .toList();
        items = withSiteNames(items);
        return new LivestockPage(items, page, pageSize, total);
    }

    public record LivestockPage(List<LivestockDto> items, int page, int pageSize, long total) {}

    /** Issue #131: resolve one animal's site name (no lookup when unassigned). */
    private LivestockDto withSiteName(LivestockDto dto) {
        if (dto.siteId() == null) {
            return dto;
        }
        return siteRepository.findById(dto.siteId())
                .map(site -> dto.withSiteName(site.getName()))
                .orElse(dto);
    }

    /** Issue #131: batch-resolve site names with one query to avoid N+1. */
    private List<LivestockDto> withSiteNames(List<LivestockDto> dtos) {
        List<Long> siteIds = dtos.stream()
                .map(LivestockDto::siteId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (siteIds.isEmpty()) {
            return dtos;
        }
        Map<Long, String> names = siteRepository.findAllById(siteIds).stream()
                .collect(Collectors.toMap(Site::getId, Site::getName));
        return dtos.stream()
                .map(dto -> dto.siteId() == null ? dto
                        : dto.withSiteName(names.get(dto.siteId())))
                .toList();
    }
}
