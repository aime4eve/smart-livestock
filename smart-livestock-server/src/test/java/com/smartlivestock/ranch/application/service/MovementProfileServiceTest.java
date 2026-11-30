package com.smartlivestock.ranch.application.service;

import com.smartlivestock.identity.application.TenantZoneResolver;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.MovementProfile;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository.TrustedPair;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.repository.MovementProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Issue #23 movement profile (rulings D1 / D2 / D3): learned from trusted
 * pairs over ten farm-local days, LEARNED at seven qualified days, threshold
 * min(max(3 × P95, 2 m/s), species ceiling).
 */
@ExtendWith(MockitoExtension.class)
class MovementProfileServiceTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    @Mock private MovementProfileRepository profileRepository;
    @Mock private LivestockMovementLogRepository movementLogRepository;
    @Mock private LivestockRepository livestockRepository;
    @Mock private TenantZoneResolver tenantZoneResolver;

    private final MovementProfileProperties properties = new MovementProfileProperties();
    private MovementProfileService service;
    private Livestock livestock;

    @BeforeEach
    void setUp() {
        service = new MovementProfileService(profileRepository, movementLogRepository,
                livestockRepository, tenantZoneResolver, properties);
        livestock = new Livestock(1L, "C001", "ANGUS", "FEMALE", null, null);
        livestock.setId(10L);
        lenient().when(livestockRepository.findById(10L)).thenReturn(Optional.of(livestock));
        lenient().when(tenantZoneResolver.zoneForFarm(1L, null)).thenReturn(SHANGHAI);
        lenient().when(profileRepository.save(any(MovementProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    /** Pairs on the given farm-local days back from today (0 = today), two per day. */
    private void stubDays(double speedMps, int... daysBack) {
        List<TrustedPair> pairs = new ArrayList<>();
        for (int d : daysBack) {
            LocalDate day = LocalDate.now(SHANGHAI).minusDays(d);
            pairs.add(new TrustedPair(day.atTime(9, 0).atZone(SHANGHAI).toInstant(), speedMps));
            pairs.add(new TrustedPair(day.atTime(15, 0).atZone(SHANGHAI).toInstant(), speedMps));
        }
        when(movementLogRepository.findTrustedPairs(anyLong(), any(Instant.class))).thenReturn(pairs);
    }

    @Test
    void sevenQualifiedDays_makeTheProfileLearned() {
        stubDays(0.5, 0, 1, 2, 3, 4, 5, 6, 7, 8);

        MovementProfileService.Recalculation result = service.recalculate(10L).orElseThrow();

        assertThat(result.source()).isEqualTo(MovementProfile.Source.LEARNED);
        assertThat(result.qualifiedDays()).isEqualTo(9);
        assertThat(result.speedP95Mps()).isEqualByComparingTo("0.5000");
        assertThat(result.thresholdMps()).isEqualByComparingTo("2.0000");   // 3 × 0.5 is below the floor
        ArgumentCaptor<MovementProfile> saved = ArgumentCaptor.forClass(MovementProfile.class);
        verify(profileRepository).save(saved.capture());
        assertThat(saved.getValue().getSampleCount()).isEqualTo(18);
        assertThat(saved.getValue().getSpeedP50Mps()).isEqualByComparingTo("0.5000");
        assertThat(saved.getValue().getAlgorithmVersion()).isEqualTo("V1");
        assertThat(saved.getValue().getWindowStart())
                .isEqualTo(LocalDate.now(SHANGHAI).minusDays(9).atStartOfDay(SHANGHAI).toInstant());
    }

    @Test
    void sixQualifiedDays_keepTheSpeciesDefault() {
        // D1 b: seven qualified days are required, the same as the temperature baseline.
        stubDays(0.5, 0, 1, 2, 3, 4, 5);

        MovementProfileService.Recalculation result = service.recalculate(10L).orElseThrow();

        assertThat(result.source()).isEqualTo(MovementProfile.Source.DEFAULT);
        assertThat(result.qualifiedDays()).isEqualTo(6);
        ArgumentCaptor<MovementProfile> saved = ArgumentCaptor.forClass(MovementProfile.class);
        verify(profileRepository).save(saved.capture());
        assertThat(saved.getValue().getSampleCount()).isEqualTo(12);
        assertThat(saved.getValue().getSpeedP95Mps()).isNull();
        assertThat(saved.getValue().getThresholdMps()).isNull();
    }

    @Test
    void aDayWithASinglePairIsNotQualified() {
        List<TrustedPair> pairs = new ArrayList<>();
        for (int d = 0; d < 7; d++) {
            LocalDate day = LocalDate.now(SHANGHAI).minusDays(d);
            pairs.add(new TrustedPair(day.atTime(9, 0).atZone(SHANGHAI).toInstant(), 0.5));
            if (d < 6) {   // the seventh day only has one pair
                pairs.add(new TrustedPair(day.atTime(15, 0).atZone(SHANGHAI).toInstant(), 0.5));
            }
        }
        when(movementLogRepository.findTrustedPairs(anyLong(), any(Instant.class))).thenReturn(pairs);

        MovementProfileService.Recalculation result = service.recalculate(10L).orElseThrow();

        assertThat(result.qualifiedDays()).isEqualTo(6);
        assertThat(result.source()).isEqualTo(MovementProfile.Source.DEFAULT);
    }

    @Test
    void thresholdIsCappedByTheSpeciesCeiling() {
        stubDays(3.0, 0, 1, 2, 3, 4, 5, 6);   // an active animal: 3 × 3 = 9 m/s

        MovementProfileService.Recalculation result = service.recalculate(10L).orElseThrow();

        assertThat(result.source()).isEqualTo(MovementProfile.Source.LEARNED);
        assertThat(result.thresholdMps()).isEqualByComparingTo("5.0000");   // cattle ceiling
    }

    @Test
    void thresholdFollowsTheAnimalsOwnP95AboveTheFloor() {
        stubDays(1.0, 0, 1, 2, 3, 4, 5, 6);

        MovementProfileService.Recalculation result = service.recalculate(10L).orElseThrow();

        assertThat(result.thresholdMps()).isEqualByComparingTo("3.0000");
    }

    @Test
    void daysAreFarmLocalDays_notUtcDays() {
        // D3: 07:00 and 09:00 in Shanghai are the same local day but straddle
        // UTC midnight (23:00Z and 01:00Z). Counted locally the day qualifies
        // and the profile is LEARNED; counted in UTC it would not.
        List<TrustedPair> pairs = new ArrayList<>();
        for (int d = 1; d <= 6; d++) {
            LocalDate day = LocalDate.now(SHANGHAI).minusDays(d);
            pairs.add(new TrustedPair(day.atTime(9, 0).atZone(SHANGHAI).toInstant(), 0.5));
            pairs.add(new TrustedPair(day.atTime(15, 0).atZone(SHANGHAI).toInstant(), 0.5));
        }
        LocalDate today = LocalDate.now(SHANGHAI);
        pairs.add(new TrustedPair(today.atTime(7, 0).atZone(SHANGHAI).toInstant(), 0.5));
        pairs.add(new TrustedPair(today.atTime(9, 0).atZone(SHANGHAI).toInstant(), 0.5));
        when(movementLogRepository.findTrustedPairs(anyLong(), any(Instant.class))).thenReturn(pairs);

        MovementProfileService.Recalculation result = service.recalculate(10L).orElseThrow();

        assertThat(result.qualifiedDays()).isEqualTo(7);
        assertThat(result.source()).isEqualTo(MovementProfile.Source.LEARNED);
    }

    @Test
    void thresholdFor_usesTheLearnedRulerElseTheSpeciesCeiling() {
        when(profileRepository.findById(10L)).thenReturn(Optional.empty());
        assertThat(service.thresholdFor(livestock)).isEqualTo(5.0);

        MovementProfile def = new MovementProfile();
        def.setSource(MovementProfile.Source.DEFAULT);
        when(profileRepository.findById(10L)).thenReturn(Optional.of(def));
        assertThat(service.thresholdFor(livestock)).isEqualTo(5.0);

        MovementProfile learned = new MovementProfile();
        learned.setSource(MovementProfile.Source.LEARNED);
        learned.setThresholdMps(new BigDecimal("2.4000"));
        when(profileRepository.findById(10L)).thenReturn(Optional.of(learned));
        assertThat(service.thresholdFor(livestock)).isEqualTo(2.4);
    }

    @Test
    void unknownLivestock_recalculatesNothing() {
        when(livestockRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(service.recalculate(99L)).isEmpty();
        verify(profileRepository, never()).save(any());
        verify(movementLogRepository, never()).findTrustedPairs(anyLong(), any());
    }

    @Test
    void nearestRankPercentiles() {
        // Nearest-rank: the value at ceil(p × n), i.e. index ceil(p × n) − 1.
        List<Double> speeds = new ArrayList<>(List.of(0.1, 0.2, 0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9, 1.0));
        assertThat(MovementProfileService.nearestRank(speeds, 0.95)).isEqualTo(1.0);   // ceil(9.5) = 10 → 10th value
        assertThat(MovementProfileService.nearestRank(speeds, 0.5)).isEqualTo(0.5);    // ceil(5) = 5 → 5th value
        assertThat(MovementProfileService.nearestRank(List.of(0.7), 0.95)).isEqualTo(0.7);
    }
}
