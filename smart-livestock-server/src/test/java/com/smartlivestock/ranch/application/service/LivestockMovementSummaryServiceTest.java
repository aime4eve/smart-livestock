package com.smartlivestock.ranch.application.service;

import com.smartlivestock.identity.application.TenantZoneResolver;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.LivestockMovementLog;
import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.domain.port.HealthQueryPort;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.shared.common.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LivestockMovementSummaryServiceTest {

    private static final Instant LATEST_AT = Instant.parse("2026-11-30T02:00:00Z");

    @Mock private LivestockRepository livestockRepository;
    @Mock private LivestockMovementLogRepository movementLogRepository;
    @Mock private HealthQueryPort healthQueryPort;
    @Mock private TenantZoneResolver tenantZoneResolver;
    @InjectMocks private LivestockMovementSummaryService service;

    @Test
    void assemblesSpeedDistanceAndStepsAgainstTheAnimalsOwnBaseline() {
        Livestock livestock = new Livestock(1L, "C001", "ANGUS", "FEMALE", null, null);
        livestock.setId(10L);
        livestock.setMovementState(MovementState.TRANSPORT);
        when(livestockRepository.findById(10L)).thenReturn(Optional.of(livestock));
        when(tenantZoneResolver.zoneForFarm(eq(1L), any())).thenReturn(ZoneId.of("Asia/Shanghai"));
        when(movementLogRepository.findLatestTrustedByLivestockId(10L)).thenReturn(Optional.of(
                new LivestockMovementLog(10L, 7L, 1L, null, LATEST_AT,
                        new BigDecimal("12.30"), new BigDecimal("0.41"), MovementState.RECOVERING, "AGENTIC_PLATFORM")));
        when(movementLogRepository.sumDistanceMetersSince(eq(10L), any())).thenReturn(new BigDecimal("3210.50"));
        when(healthQueryPort.stepSummary(eq(10L), any(), any(), anyInt()))
                .thenReturn(new HealthQueryPort.StepSummary(4200L, 5100.0, true));

        var summary = service.summarize(10L);

        assertThat(summary.currentSpeedMps()).isEqualByComparingTo("0.41");
        assertThat(summary.speedAt()).isEqualTo(LATEST_AT);
        assertThat(summary.movementState()).isEqualTo(MovementState.TRANSPORT);
        assertThat(summary.todayDistanceM()).isEqualByComparingTo("3210.50");
        assertThat(summary.todaySteps()).isEqualTo(4200L);
        assertThat(summary.baselineDailyAvgSteps()).isEqualTo(5100.0);
        assertThat(summary.stepsReported()).isTrue();
    }

    @Test
    void anAnimalWithoutAnyFixYet_hasNoSpeedAndNoSteps() {
        Livestock livestock = new Livestock(1L, "C001", "ANGUS", "FEMALE", null, null);
        livestock.setId(11L);
        when(livestockRepository.findById(11L)).thenReturn(Optional.of(livestock));
        when(tenantZoneResolver.zoneForFarm(eq(1L), any())).thenReturn(ZoneId.of("Asia/Shanghai"));
        when(movementLogRepository.findLatestTrustedByLivestockId(11L)).thenReturn(Optional.empty());
        when(movementLogRepository.sumDistanceMetersSince(eq(11L), any())).thenReturn(BigDecimal.ZERO);
        when(healthQueryPort.stepSummary(eq(11L), any(), any(), anyInt()))
                .thenReturn(new HealthQueryPort.StepSummary(null, null, false));

        var summary = service.summarize(11L);

        assertThat(summary.currentSpeedMps()).isNull();
        assertThat(summary.speedAt()).isNull();
        assertThat(summary.movementState()).isEqualTo(MovementState.NORMAL);
        assertThat(summary.todayDistanceM()).isEqualByComparingTo("0");
        assertThat(summary.todaySteps()).isNull();
        assertThat(summary.stepsReported()).isFalse();
    }

    @Test
    void unknownLivestock_isNotFound() {
        when(livestockRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.summarize(99L)).isInstanceOf(ApiException.class);
    }
}
