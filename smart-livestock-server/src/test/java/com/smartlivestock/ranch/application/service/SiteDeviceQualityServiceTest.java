package com.smartlivestock.ranch.application.service;

import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.ranch.application.dto.DeviceQualityItem;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SiteDeviceQualityServiceTest {

    @Test
    void listsEveryActiveInstallationEvenWhenOneAnimalHasTwo() {
        LivestockRepository livestockRepo = mock(LivestockRepository.class);
        InstallationRepository installationRepo = mock(InstallationRepository.class);
        DeviceGpsQualityRepository qualityRepo = mock(DeviceGpsQualityRepository.class);
        SiteDeviceQualityService service =
                new SiteDeviceQualityService(livestockRepo, installationRepo, qualityRepo);

        Livestock animal = new Livestock();
        animal.setId(7L);
        animal.setFarmId(1L);
        animal.setLivestockCode("ACC-01");
        when(livestockRepo.findByFarmIdAndSiteId(1L, 2L)).thenReturn(List.of(animal));

        Installation collar = installation(11L);
        Installation tracker = installation(12L);
        when(installationRepo.findAllActiveByLivestockId(7L))
                .thenReturn(List.of(collar, tracker));

        DeviceGpsQuality quality = new DeviceGpsQuality();
        quality.setDeviceId(11L);
        quality.setEP95M(new BigDecimal("30.0"));
        quality.setConfidence("LOW");
        quality.setSource("HISTORICAL_REST");
        when(qualityRepo.findById(11L)).thenReturn(Optional.of(quality));
        when(qualityRepo.findById(12L)).thenReturn(Optional.empty());

        List<DeviceQualityItem> items = service.forSite(1L, 2L);

        assertThat(items).hasSize(2);
        assertThat(items.get(0).confidence()).isEqualTo("LOW");
        assertThat(items.get(1).confidence()).isEqualTo("UNCALIBRATED");
    }

    private static Installation installation(Long deviceId) {
        Installation installation = new Installation();
        installation.setDeviceId(deviceId);
        installation.setLivestockId(7L);
        return installation;
    }
}
