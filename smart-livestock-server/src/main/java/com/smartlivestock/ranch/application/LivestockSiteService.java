package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.fence.FenceAlertInvalidationService;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.Site;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** P4: assign livestock to a site (batch, all-or-nothing, max 200). */
@Slf4j
@Service
@RequiredArgsConstructor
public class LivestockSiteService {

    private static final int MAX_BATCH = 200;

    private final LivestockRepository livestockRepository;
    private final SiteRepository siteRepository;
    private final FenceAlertInvalidationService fenceAlertInvalidationService;

    @Transactional
    public void assign(Long farmId, List<Long> livestockIds, Long siteId) {
        if (livestockIds == null || livestockIds.isEmpty() || livestockIds.size() > MAX_BATCH) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.livestock.invalidBatch");
        }
        Site site = siteRepository.findById(siteId)
                .filter(s -> farmId.equals(s.getFarmId()) && s.isActive())
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.site.notFound"));
        List<Long> distinctIds = livestockIds.stream().distinct().toList();
        List<Livestock> livestock = livestockRepository.findAllByIdIn(distinctIds).stream()
                .filter(l -> farmId.equals(l.getFarmId()))
                .toList();
        if (livestock.size() != distinctIds.size()) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.livestock.notFound");
        }
        for (Livestock animal : livestock) {
            animal.setSiteId(site.getId());
            livestockRepository.save(animal);
            fenceAlertInvalidationService.invalidateLivestockSiteChange(animal.getId());
        }
        log.info("audit.livestock.siteBatch farmId={} siteId={} count={}", farmId, siteId, livestock.size());
    }

    /**
     * Issue #131: remove the given livestock from their current site
     * ({@code site_id → NULL}). Same validation, batch cap and
     * all-or-nothing semantics as {@link #assign}; each animal still
     * triggers the SITE_CHANGED fence-alert close-out.
     */
    @Transactional
    public void unassign(Long farmId, List<Long> livestockIds) {
        if (livestockIds == null || livestockIds.isEmpty() || livestockIds.size() > MAX_BATCH) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.livestock.invalidBatch");
        }
        List<Long> distinctIds = livestockIds.stream().distinct().toList();
        List<Livestock> livestock = livestockRepository.findAllByIdIn(distinctIds).stream()
                .filter(l -> farmId.equals(l.getFarmId()))
                .toList();
        if (livestock.size() != distinctIds.size()) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.livestock.notFound");
        }
        for (Livestock animal : livestock) {
            animal.setSiteId(null);
            livestockRepository.save(animal);
            fenceAlertInvalidationService.invalidateLivestockSiteChange(animal.getId());
        }
        log.info("audit.livestock.siteUnassignBatch farmId={} count={}", farmId, livestock.size());
    }
}
