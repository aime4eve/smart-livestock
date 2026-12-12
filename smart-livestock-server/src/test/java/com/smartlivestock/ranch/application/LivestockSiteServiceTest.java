package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.fence.FenceAlertInvalidationService;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.Site;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
import com.smartlivestock.shared.common.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LivestockSiteServiceTest {

    private static final long FARM_ID = 1L;
    private static final long SITE_ID = 7L;

    @Mock private LivestockRepository livestockRepository;
    @Mock private SiteRepository siteRepository;
    @Mock private FenceAlertInvalidationService fenceAlertInvalidationService;

    private LivestockSiteService service;

    @BeforeEach
    void setUp() {
        service = new LivestockSiteService(livestockRepository, siteRepository, fenceAlertInvalidationService);
    }

    @Test
    void assignsBatchAndTriggersSiteChanged() {
        Site site = new Site(FARM_ID, "A");
        site.setId(SITE_ID);
        Livestock cow = new Livestock();
        cow.setId(10L);
        cow.setFarmId(FARM_ID);
        when(siteRepository.findById(SITE_ID)).thenReturn(Optional.of(site));
        when(livestockRepository.findAllByIdIn(List.of(10L))).thenReturn(List.of(cow));
        when(livestockRepository.save(any(Livestock.class))).thenAnswer(inv -> inv.getArgument(0));

        service.assign(FARM_ID, List.of(10L), SITE_ID);

        assertThat(cow.getSiteId()).isEqualTo(SITE_ID);
        verify(fenceAlertInvalidationService).invalidateLivestockSiteChange(10L);
    }

    @Test
    void rejectsMoreThanTwoHundred() {
        List<Long> ids = java.util.stream.LongStream.rangeClosed(1, 201).boxed().toList();
        assertThatThrownBy(() -> service.assign(FARM_ID, ids, SITE_ID))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsUnknownLivestockAndRollsBack() {
        Site site = new Site(FARM_ID, "A");
        site.setId(SITE_ID);
        when(siteRepository.findById(SITE_ID)).thenReturn(Optional.of(site));
        when(livestockRepository.findAllByIdIn(List.of(99L))).thenReturn(List.of());

        assertThatThrownBy(() -> service.assign(FARM_ID, List.of(99L), SITE_ID))
                .isInstanceOf(ApiException.class);
    }
}
