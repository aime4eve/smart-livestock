package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.command.CreateFenceCommand;
import com.smartlivestock.ranch.application.command.CreateSiteCommand;
import com.smartlivestock.ranch.application.dto.FenceDto;
import com.smartlivestock.ranch.application.dto.DeviceQualityItem;
import com.smartlivestock.ranch.application.dto.SiteDetailDto;
import com.smartlivestock.ranch.application.dto.SiteQuotaDto;
import com.smartlivestock.ranch.application.dto.SiteSummaryDto;
import com.smartlivestock.ranch.application.fence.FenceAlertInvalidationService;
import com.smartlivestock.ranch.application.service.SiteDeviceQualityService;
import com.smartlivestock.ranch.application.service.ZoneClipService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.Site;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.repository.SiteAdjacencyRepository;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
import com.smartlivestock.ranch.domain.port.FenceQuotaPort;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * P4 site (fence alert area) read/rename service. Atomic creation and cascade
 * deletion are added by later P4 tasks; this class owns the list/detail shape
 * consumed by S2/S4.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SiteApplicationService {

    private final SiteRepository siteRepository;
    private final FenceRepository fenceRepository;
    private final LivestockRepository livestockRepository;
    private final AlertRepository alertRepository;
    private final SiteAdjacencyRepository siteAdjacencyRepository;
    private final FenceApplicationService fenceApplicationService;
    private final FenceParticipationService fenceParticipationService;
    private final FenceQuotaPort fenceQuotaPort;
    private final FenceAlertInvalidationService fenceAlertInvalidationService;
    private final SiteDeviceQualityService siteDeviceQualityService;
    private final ZoneClipService zoneClipService;

    @Transactional(readOnly = true)
    public List<SiteSummaryDto> listSites(Long farmId) {
        return siteRepository.findByFarmId(farmId).stream()
                .sorted(Comparator.comparing(Site::getId))
                .map(site -> summary(farmId, site))
                .toList();
    }

    /** Persist the wizard geometry source for later edit-time echo. */
    private static Map<String, Object> sourceMetadata(String source) {
        return source == null || source.isBlank() ? null : Map.of("source", source);
    }

    @Transactional(readOnly = true)
    public SiteQuotaDto quota(Long farmId) {
        return new SiteQuotaDto(
                fenceRepository.countByFarmId(farmId),
                fenceQuotaPort.resolveFenceManagementLimitForCurrentTenant());
    }

    @Transactional
    public SiteDetailDto createSite(CreateSiteCommand command) {
        Long farmId = command.farmId();
        String name = command.name() == null ? "" : command.name().trim();
        if (name.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.site.nameRequired");
        }
        siteRepository.findByFarmIdAndNameAndStatus(farmId, name, "ACTIVE")
                .ifPresent(existing -> {
                    throw new ApiException(ErrorCode.STATE_CONFLICT, "error.site.nameExists");
                });
        int additions = (command.boundary() == null ? 0 : 1)
                + (command.zones() == null ? 0 : command.zones().size());
        Integer limit = fenceQuotaPort.resolveFenceManagementLimitForCurrentTenant();
        long current = fenceRepository.countByFarmId(farmId);
        if (limit != null && current + additions > limit) {
            throw new ApiException(ErrorCode.STATE_CONFLICT, "error.site.quotaExceeded");
        }

        Site site = siteRepository.save(new Site(farmId, name));
        log.info("audit.site.create farmId={} siteId={} name={}", farmId, site.getId(), name);
        if (command.boundary() != null) {
            fenceApplicationService.createFence(new CreateFenceCommand(
                    farmId, name, command.boundary().vertices(), null,
                    "boundary", "polygon", sourceMetadata(command.boundary().source()),
                    site.getId(), false));
        }
        if (command.zones() != null) {
            for (CreateSiteCommand.ZoneInput zone : command.zones()) {
                FenceDto created = fenceApplicationService.createFence(new CreateFenceCommand(
                        farmId, zone.name(), zone.vertices(), null,
                        "sub", "polygon", sourceMetadata(zone.source()),
                        site.getId(), "ALERTS".equals(zone.mode())));
                if ("OFF".equals(zone.mode())) {
                    fenceParticipationService.changeMode(farmId, created.id(), "OFF");
                }
            }
        }
        return detail(farmId, site);
    }

    @Transactional
    public SiteDetailDto updateStatus(Long farmId, Long siteId, String status) {
        Site site = requireSite(farmId, siteId);
        String next = status == null ? "" : status.trim().toUpperCase();
        if (!"ACTIVE".equals(next) && !"DISABLED".equals(next)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fence.invalidField");
        }
        if (!next.equals(site.getStatus())) {
            if ("DISABLED".equals(next)) {
                for (Fence fence : siteFences(farmId, siteId)) {
                    fenceAlertInvalidationService.resolveAll(fence.getId(), "SITE_DISABLED");
                }
                livestockRepository.clearSiteId(siteId);
            }
            site.setStatus(next);
            site = siteRepository.save(site);
            log.info("audit.site.{} farmId={} siteId={}", "DISABLED".equals(next) ? "disable" : "enable",
                    farmId, siteId);
        }
        return detail(farmId, site);
    }

    @Transactional
    public void deleteSite(Long farmId, Long siteId) {
        Site site = requireSite(farmId, siteId);
        List<Fence> fences = siteFences(farmId, siteId);
        long livestock = livestockRepository.countByFarmIdAndSiteId(farmId, siteId);
        if (!zonesOf(fences).isEmpty() || livestock > 0) {
            throw new ApiException(ErrorCode.STATE_CONFLICT, "error.site.notEmpty");
        }
        Fence boundary = fences.stream()
                .filter(fence -> "boundary".equals(fence.getFenceType()))
                .findFirst().orElse(null);
        if (boundary != null) {
            fenceApplicationService.deleteBoundary(boundary.getId());
        }
        siteAdjacencyRepository.deleteBySiteId(siteId);
        // Soft-deleted livestock keep their historical row; clear the site FK
        // so the physical site delete cannot trip fk_livestock_site_farm.
        livestockRepository.clearSiteId(siteId);
        siteRepository.deleteById(siteId);
        log.info("audit.site.delete farmId={} siteId={}", farmId, siteId);
    }

    @Transactional(readOnly = true)
    public List<SiteSummaryDto> adjacentSites(Long farmId, Long siteId) {
        requireSite(farmId, siteId);
        Set<Long> ids = siteAdjacencyRepository.findAdjacentSiteIds(farmId, siteId);
        return listSites(farmId).stream().filter(site -> ids.contains(site.id())).toList();
    }

    @Transactional
    public void addAdjacency(Long farmId, Long siteId, Long otherSiteId) {
        requireSite(farmId, siteId);
        if (siteId.equals(otherSiteId)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.adjacency.self");
        }
        requireSite(farmId, otherSiteId);
        if (siteAdjacencyRepository.findAdjacentSiteIds(farmId, siteId).contains(otherSiteId)) {
            throw new ApiException(ErrorCode.STATE_CONFLICT, "error.adjacency.exists");
        }
        siteAdjacencyRepository.add(farmId, siteId, otherSiteId);
        log.info("audit.adjacency.add farmId={} siteId={} otherSiteId={}", farmId, siteId, otherSiteId);
    }

    @Transactional
    public void removeAdjacency(Long farmId, Long siteId, Long otherSiteId) {
        requireSite(farmId, siteId);
        siteAdjacencyRepository.remove(farmId, siteId, otherSiteId);
        log.info("audit.adjacency.remove farmId={} siteId={} otherSiteId={}", farmId, siteId, otherSiteId);
    }

    @Transactional(readOnly = true)
    public SiteDetailDto getSite(Long farmId, Long siteId) {
        Site site = requireSite(farmId, siteId);
        return detail(farmId, site);
    }

    @Transactional
    public SiteDetailDto renameSite(Long farmId, Long siteId, String name) {
        Site site = requireSite(farmId, siteId);
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.site.nameRequired");
        }
        siteRepository.findByFarmIdAndNameAndStatus(farmId, trimmed, "ACTIVE")
                .filter(existing -> !existing.getId().equals(siteId))
                .ifPresent(existing -> {
                    throw new ApiException(ErrorCode.STATE_CONFLICT, "error.site.nameExists");
                });
        site.setName(trimmed);
        Site saved = siteRepository.save(site);
        log.info("audit.site.rename farmId={} siteId={} name={}", farmId, siteId, trimmed);
        return detail(farmId, saved);
    }

    private Site requireSite(Long farmId, Long siteId) {
        return siteRepository.findById(siteId)
                .filter(site -> farmId.equals(site.getFarmId()))
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "error.site.notFound"));
    }

    private SiteSummaryDto summary(Long farmId, Site site) {
        List<Fence> fences = siteFences(farmId, site.getId());
        Fence boundary = boundaryOf(fences);
        List<Fence> zones = zonesOf(fences);
        return new SiteSummaryDto(
                site.getId(),
                site.getName(),
                site.getStatus(),
                boundary == null ? null : FenceDto.from(boundary).areaHectares(),
                zones.size(),
                (int) zones.stream().filter(f -> f.isActive() && f.isAlertOnExit()).count(),
                livestockRepository.countByFarmIdAndSiteId(farmId, site.getId()),
                activeAlertCount(farmId, fences),
                !siteAdjacencyRepository.findAdjacentSiteIds(farmId, site.getId()).isEmpty());
    }

    private SiteDetailDto detail(Long farmId, Site site) {
        List<Fence> fences = siteFences(farmId, site.getId());
        Fence boundary = boundaryOf(fences);
        List<FenceDto> zones = zonesOf(fences).stream()
                .map(fence -> FenceDto.from(fence))
                .toList();
        double maxOverlap = 0;
        String overlapSite = null;
        if (boundary != null) {
            for (Site other : siteRepository.findByFarmId(farmId)) {
                if (other.getId().equals(site.getId())) continue;
                Fence otherBoundary = boundaryOf(siteFences(farmId, other.getId()));
                if (otherBoundary == null) continue;
                double percent = zoneClipService.overlapPercent(
                        boundary.getVertices(), otherBoundary.getVertices());
                if (percent > maxOverlap) {
                    maxOverlap = percent;
                    overlapSite = other.getName();
                }
            }
        }
        return new SiteDetailDto(
                site.getId(),
                site.getName(),
                site.getStatus(),
                boundary == null ? null : FenceDto.from(boundary),
                zones,
                livestockRepository.countByFarmIdAndSiteId(farmId, site.getId()),
                activeAlertCount(farmId, fences),
                !siteAdjacencyRepository.findAdjacentSiteIds(farmId, site.getId()).isEmpty(),
                siteDeviceQualityService.forSite(farmId, site.getId()),
                maxOverlap >= 0.5 ? maxOverlap : null,
                overlapSite);
    }

    private List<Fence> siteFences(Long farmId, Long siteId) {
        return fenceRepository.findByFarmId(farmId).stream()
                .filter(fence -> siteId.equals(fence.getSiteId()))
                .toList();
    }

    private Fence boundaryOf(List<Fence> fences) {
        return fences.stream()
                .filter(fence -> "boundary".equals(fence.getFenceType()))
                .filter(Fence::isActive)
                .findFirst()
                .orElse(null);
    }

    private List<Fence> zonesOf(List<Fence> fences) {
        return fences.stream()
                .filter(fence -> !"boundary".equals(fence.getFenceType()))
                .toList();
    }

    private long activeAlertCount(Long farmId, List<Fence> fences) {
        Set<Long> fenceIds = fences.stream().map(Fence::getId).collect(Collectors.toSet());
        if (fenceIds.isEmpty()) {
            return 0;
        }
        return alertRepository.findByFarmId(farmId).stream()
                .filter(alert -> alert.getStatus() == AlertStatus.ACTIVE)
                .map(Alert::getFenceId)
                .filter(fenceIds::contains)
                .count();
    }
}
