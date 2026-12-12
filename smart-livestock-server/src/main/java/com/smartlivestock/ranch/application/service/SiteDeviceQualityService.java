package com.smartlivestock.ranch.application.service;

import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.ranch.application.dto.DeviceQualityItem;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** P3-T5: per-device quality for the livestock assigned to a site. */
@Service
@RequiredArgsConstructor
public class SiteDeviceQualityService {

    private final LivestockRepository livestockRepository;
    private final InstallationRepository installationRepository;
    private final DeviceGpsQualityRepository deviceGpsQualityRepository;

    @Transactional(readOnly = true)
    public List<DeviceQualityItem> forSite(Long farmId, Long siteId) {
        List<Livestock> livestock = livestockRepository.findByFarmIdAndSiteId(farmId, siteId);
        if (livestock.isEmpty()) {
            return List.of();
        }
        var byLivestock = livestock.stream()
                .collect(java.util.stream.Collectors.toMap(
                        Livestock::getId, item -> item, (a, b) -> a));
        var installations = installationRepository.findByLivestockIdIn(List.copyOf(byLivestock.keySet()));
        var byDevice = installations.stream()
                .filter(installation -> installation.getRemovedAt() == null)
                .filter(installation -> byLivestock.containsKey(installation.getLivestockId()))
                .collect(java.util.stream.Collectors.toMap(
                        com.smartlivestock.iot.domain.model.Installation::getDeviceId,
                        installation -> installation,
                        (a, b) -> a));
        var qualityByDevice = deviceGpsQualityRepository
                .findAllByIds(byDevice.keySet()).stream()
                .collect(java.util.stream.Collectors.toMap(
                        com.smartlivestock.ranch.domain.model.DeviceGpsQuality::getDeviceId,
                        quality -> quality, (a, b) -> a));
        var result = new java.util.ArrayList<DeviceQualityItem>();
        for (var installation : byDevice.values()) {
            Livestock animal = byLivestock.get(installation.getLivestockId());
            var quality = qualityByDevice.get(installation.getDeviceId());
            String confidence = quality == null ? "UNCALIBRATED" : quality.getConfidence();
            result.add(new DeviceQualityItem(
                    installation.getDeviceId(),
                    animal.getId(),
                    animal.getLivestockCode(),
                    quality == null ? null : quality.getEP95M(),
                    confidence,
                    quality == null ? "DEFAULT" : quality.getSource(),
                    "LOW".equals(confidence) || "UNCALIBRATED".equals(confidence)));
        }
        return result;
    }

}
