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
        var byDevice = new java.util.LinkedHashMap<Long, DeviceQualityItem>();
        for (Livestock livestock
                : livestockRepository.findByFarmIdAndSiteId(farmId, siteId)) {
            for (var installation
                    : installationRepository.findAllActiveByLivestockId(livestock.getId())) {
                byDevice.putIfAbsent(
                        installation.getDeviceId(), item(livestock, installation));
            }
        }
        return new java.util.ArrayList<>(byDevice.values());
    }

    private DeviceQualityItem item(
            Livestock livestock,
            com.smartlivestock.iot.domain.model.Installation installation) {
        var quality = deviceGpsQualityRepository
                .findById(installation.getDeviceId())
                .orElse(null);
        String confidence = quality == null ? "UNCALIBRATED" : quality.getConfidence();
        return new DeviceQualityItem(
                installation.getDeviceId(),
                livestock.getId(),
                livestock.getLivestockCode(),
                quality == null ? null : quality.getEP95M(),
                confidence,
                quality == null ? "DEFAULT" : quality.getSource(),
                "LOW".equals(confidence) || "UNCALIBRATED".equals(confidence));
    }
}
