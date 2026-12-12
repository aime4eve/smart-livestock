package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.dto.FenceDto;
import com.smartlivestock.ranch.application.fence.FenceAlertInvalidationService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.shared.common.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FenceParticipationServiceTest {

    private static final long FARM_ID = 1L;
    private static final long FENCE_ID = 10L;

    @Mock private FenceRepository fenceRepository;
    @Mock private FenceAlertInvalidationService invalidationService;
    @Mock private SignalRevisionService signalRevisionService;

    private FenceParticipationService service;

    @BeforeEach
    void setUp() {
        service = new FenceParticipationService(fenceRepository, invalidationService, signalRevisionService);
    }

    @Test
    void alertsModeEnablesAlertOnExit() {
        Fence fence = fence("sub", true, false);
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(fence));
        when(fenceRepository.save(any(Fence.class))).thenAnswer(inv -> inv.getArgument(0));

        FenceDto dto = service.changeMode(FARM_ID, FENCE_ID, "ALERTS");

        assertThat(fence.isActive()).isTrue();
        assertThat(fence.isAlertOnExit()).isTrue();
        assertThat(dto.mode()).isEqualTo("ALERTS");
    }

    @Test
    void downgradeToStatusOnlyResolvesZoneAlertOff() {
        Fence fence = fence("sub", true, true);
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(fence));
        when(fenceRepository.save(any(Fence.class))).thenAnswer(inv -> inv.getArgument(0));

        service.changeMode(FARM_ID, FENCE_ID, "STATUS_ONLY");

        assertThat(fence.isAlertOnExit()).isFalse();
        verify(invalidationService).resolveAll(FENCE_ID, "ZONE_ALERT_OFF");
    }

    @Test
    void offDisablesAndPreservesAlertOnExit() {
        Fence fence = fence("sub", true, true);
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(fence));
        when(fenceRepository.save(any(Fence.class))).thenAnswer(inv -> inv.getArgument(0));

        FenceDto dto = service.changeMode(FARM_ID, FENCE_ID, "OFF");

        assertThat(fence.isActive()).isFalse();
        assertThat(fence.isAlertOnExit()).isTrue();
        assertThat(dto.mode()).isEqualTo("OFF");
        verify(invalidationService).resolveAll(FENCE_ID, "ZONE_DISABLED");
    }

    @Test
    void boundaryIsRejected() {
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(fence("boundary", true, true)));
        assertThatThrownBy(() -> service.changeMode(FARM_ID, FENCE_ID, "ALERTS"))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void invalidModeIsRejected() {
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(fence("sub", true, true)));
        assertThatThrownBy(() -> service.changeMode(FARM_ID, FENCE_ID, "NOPE"))
                .isInstanceOf(ApiException.class);
    }

    private static Fence fence(String type, boolean active, boolean alertOnExit) {
        Fence fence = new Fence();
        fence.setId(FENCE_ID);
        fence.setFarmId(FARM_ID);
        fence.setFenceType(type);
        fence.setAlertOnExit(alertOnExit);
        if (!active) fence.disable();
        return fence;
    }
}
