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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LivestockMovementSummaryServiceTest {

    private static final Instant LATEST_AT = Instant.parse("2026-11-30T02:00:00Z");

    @Mock private LivestockRepository livestockRepository;
    @Mock private LivestockMovementLogRepository movementLogRepository;
    @Mock private HealthQueryPort healthQueryPort;
    @Mock private TenantZoneResolver tenantZoneResolver;
    @Mock private com.smartlivestock.ranch.domain.repository.MovementProfileRepository movementProfileRepository;
    @InjectMocks private LivestockMovementSummaryService service;
    private final MovementProfileProperties movementProfileProperties = new MovementProfileProperties();

    @org.junit.jupiter.api.BeforeEach
    void wireProperties() {
        // @InjectMocks cannot inject the non-mock properties bean: rebuild the service with it.
        service = new LivestockMovementSummaryService(livestockRepository, movementLogRepository,
                healthQueryPort, tenantZoneResolver, movementProfileRepository, movementProfileProperties);
        lenient().when(movementProfileRepository.findById(any())).thenReturn(Optional.empty());
    }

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
        // no learned profile: the animal is judged by the cattle species ceiling
        assertThat(summary.profileSource()).isEqualTo("DEFAULT");
        assertThat(summary.profileQualifiedDays()).isZero();
        assertThat(summary.profileRequiredDays()).isEqualTo(7);
        assertThat(summary.profileSpeedP95Mps()).isNull();
        assertThat(summary.thresholdMps()).isEqualByComparingTo("5.0");
    }

    @Test
    void aLearnedProfile_isReportedWithItsOwnThreshold() {
        Livestock livestock = new Livestock(1L, "C001", "ANGUS", "FEMALE", null, null);
        livestock.setId(10L);
        when(livestockRepository.findById(10L)).thenReturn(Optional.of(livestock));
        when(tenantZoneResolver.zoneForFarm(eq(1L), any())).thenReturn(ZoneId.of("Asia/Shanghai"));
        when(movementLogRepository.findLatestTrustedByLivestockId(10L)).thenReturn(Optional.empty());
        when(movementLogRepository.sumDistanceMetersSince(eq(10L), any())).thenReturn(BigDecimal.ZERO);
        when(healthQueryPort.stepSummary(eq(10L), any(), any(), anyInt()))
                .thenReturn(new HealthQueryPort.StepSummary(null, null, false));
        com.smartlivestock.ranch.domain.model.MovementProfile learned = new com.smartlivestock.ranch.domain.model.MovementProfile();
        learned.setSource(com.smartlivestock.ranch.domain.model.MovementProfile.Source.LEARNED);
        learned.setQualifiedDays(9);
        learned.setSpeedP95Mps(new BigDecimal("0.1670"));
        learned.setThresholdMps(new BigDecimal("2.0000"));
        when(movementProfileRepository.findById(10L)).thenReturn(Optional.of(learned));

        var summary = service.summarize(10L);

        assertThat(summary.profileSource()).isEqualTo("LEARNED");
        assertThat(summary.profileQualifiedDays()).isEqualTo(9);
        assertThat(summary.profileSpeedP95Mps()).isEqualByComparingTo("0.167");
        assertThat(summary.thresholdMps()).isEqualByComparingTo("2.0");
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
