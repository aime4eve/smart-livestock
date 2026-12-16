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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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

    // ── Issue #131: unassign (site_id → NULL) ────────────────────────

    @Test
    void unassignClearsSiteAndTriggersSiteChangedPerAnimal() {
        Livestock cow = new Livestock();
        cow.setId(10L);
        cow.setFarmId(FARM_ID);
        cow.setSiteId(SITE_ID);
        Livestock sheep = new Livestock();
        sheep.setId(11L);
        sheep.setFarmId(FARM_ID);
        sheep.setSiteId(SITE_ID);
        when(livestockRepository.findAllByIdIn(List.of(10L, 11L))).thenReturn(List.of(cow, sheep));
        when(livestockRepository.save(any(Livestock.class))).thenAnswer(inv -> inv.getArgument(0));

        service.unassign(FARM_ID, List.of(10L, 11L));

        assertThat(cow.getSiteId()).isNull();
        assertThat(sheep.getSiteId()).isNull();
        verify(fenceAlertInvalidationService).invalidateLivestockSiteChange(10L);
        verify(fenceAlertInvalidationService).invalidateLivestockSiteChange(11L);
    }

    @Test
    void unassignRejectsMoreThanTwoHundred() {
        List<Long> ids = java.util.stream.LongStream.rangeClosed(1, 201).boxed().toList();
        assertThatThrownBy(() -> service.unassign(FARM_ID, ids))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void unassignRejectsEmptyBatch() {
        assertThatThrownBy(() -> service.unassign(FARM_ID, List.of()))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void unassignRejectsUnknownLivestock() {
        when(livestockRepository.findAllByIdIn(List.of(99L))).thenReturn(List.of());

        assertThatThrownBy(() -> service.unassign(FARM_ID, List.of(99L)))
                .isInstanceOf(ApiException.class);
    }

    /** Livestock that exists but belongs to another farm is invisible here. */
    @Test
    void unassignRejectsLivestockOnOtherFarm() {
        Livestock foreign = new Livestock();
        foreign.setId(12L);
        foreign.setFarmId(999L);
        when(livestockRepository.findAllByIdIn(List.of(12L))).thenReturn(List.of(foreign));

        assertThatThrownBy(() -> service.unassign(FARM_ID, List.of(12L)))
                .isInstanceOf(ApiException.class);
        verify(livestockRepository, never()).save(any(Livestock.class));
        verifyNoInteractions(fenceAlertInvalidationService);
    }
}
