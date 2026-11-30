package com.smartlivestock.ranch.application.service;

import com.smartlivestock.identity.application.TenantZoneResolver;
import com.smartlivestock.ranch.domain.model.MovementProfile;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.repository.MovementProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Issue #23 ruling D3: profiles are refreshed on event (throttled) and once
 * per farm-local day at the farm's own night hour.
 */
@ExtendWith(MockitoExtension.class)
class MovementProfileSchedulerTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    @Mock private MovementProfileService profileService;
    @Mock private MovementProfileRepository profileRepository;
    @Mock private LivestockMovementLogRepository movementLogRepository;
    @Mock private LivestockRepository livestockRepository;
    @Mock private TenantZoneResolver tenantZoneResolver;

    private final MovementProfileProperties properties = new MovementProfileProperties();
    private MovementProfileScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new MovementProfileScheduler(profileService, profileRepository,
                movementLogRepository, livestockRepository, tenantZoneResolver, properties);
        lenient().when(livestockRepository.findDistinctFarmIds()).thenReturn(java.util.List.of(1L, 2L));
        lenient().when(tenantZoneResolver.zoneForFarm(anyLong(), isNull())).thenReturn(SHANGHAI);
    }

    @Test
    void nightBatch_runsOncePerFarmLocalDay_atTheNightHour() {
        Map<Long, Instant> animals = new LinkedHashMap<>(Map.of(10L, Instant.now(), 11L, Instant.now()));
        when(movementLogRepository.findLatestTrustedPairPerLivestock(eq(1L), any(Instant.class))).thenReturn(animals);
        when(movementLogRepository.findLatestTrustedPairPerLivestock(eq(2L), any(Instant.class))).thenReturn(Map.of());
        when(profileService.windowStart(any(ZoneId.class))).thenReturn(Instant.now().minus(Duration.ofDays(10)));
        when(profileService.recalculate(anyLong())).thenReturn(Optional.empty());

        scheduler.nightBatches(LocalDateTime.of(2026, 12, 1, 3, 10));   // 03:10 local: night hour
        verify(profileService, times(2)).recalculate(anyLong());        // farm 1's two animals, once each

        scheduler.nightBatches(LocalDateTime.of(2026, 12, 1, 3, 40));   // same local day: not again
        verify(profileService, times(2)).recalculate(anyLong());

        scheduler.nightBatches(LocalDateTime.of(2026, 12, 1, 4, 10));   // past the night hour
        verify(profileService, times(2)).recalculate(anyLong());

        scheduler.nightBatches(LocalDateTime.of(2026, 12, 2, 3, 5));    // next local night
        verify(profileService, times(4)).recalculate(anyLong());
    }

    @Test
    void nightBatch_isNotTheEventPath_everyAnimalIsRecomputed() {
        // The night batch is the authoritative pass: it ignores the throttle.
        when(movementLogRepository.findLatestTrustedPairPerLivestock(eq(1L), any(Instant.class)))
                .thenReturn(Map.of(10L, Instant.now().minus(Duration.ofMinutes(1))));
        when(movementLogRepository.findLatestTrustedPairPerLivestock(eq(2L), any(Instant.class))).thenReturn(Map.of());
        when(profileService.windowStart(any(ZoneId.class))).thenReturn(Instant.now());
        when(profileService.recalculate(10L)).thenReturn(Optional.empty());

        scheduler.nightBatches(LocalDateTime.of(2026, 12, 1, 3, 0));

        verify(profileService).recalculate(10L);
        verify(profileRepository, never()).findById(anyLong());
    }

    @Test
    void eventPath_recomputesOnlyAnimalsWhoseProfileIsStale_boundedPerPoll() {
        Instant now = Instant.now();
        Map<Long, Instant> latest = new LinkedHashMap<>();
        latest.put(10L, now);                                   // profile older than the throttle: due
        latest.put(11L, now);                                   // profile refreshed a minute ago: not due
        latest.put(12L, now);                                   // no profile yet: due
        when(movementLogRepository.findLatestTrustedPairPerLivestock(isNull(), any(Instant.class))).thenReturn(latest);
        MovementProfile fresh = new MovementProfile();
        fresh.setComputedAt(now.minus(Duration.ofMinutes(1)));
        when(profileRepository.findById(10L)).thenReturn(Optional.of(profileAt(now.minus(Duration.ofMinutes(31)))));
        when(profileRepository.findById(11L)).thenReturn(Optional.of(fresh));
        when(profileRepository.findById(12L)).thenReturn(Optional.empty());
        when(profileService.recalculate(anyLong())).thenReturn(Optional.empty());

        scheduler.dueAnimals();

        verify(profileService).recalculate(10L);
        verify(profileService).recalculate(12L);
        verify(profileService, never()).recalculate(11L);
    }

    @Test
    void eventPath_isThrottledOnTheWallClock_evenWhenDataIsStampedAhead() {
        // Some channels stamp fixes hours ahead of UTC; "new data since the
        // last pass" is then always true. The wall clock still bounds the rate.
        Instant now = Instant.now();
        when(movementLogRepository.findLatestTrustedPairPerLivestock(isNull(), any(Instant.class)))
                .thenReturn(Map.of(10L, now.plus(Duration.ofHours(8))));
        when(profileRepository.findById(10L)).thenReturn(Optional.of(profileAt(now.minus(Duration.ofMinutes(1)))));

        scheduler.dueAnimals();

        verify(profileService, never()).recalculate(anyLong());
    }

    @Test
    void nightBatch_isolatesAFailingAnimal() {
        Map<Long, Instant> animals = new LinkedHashMap<>(Map.of(10L, Instant.now(), 11L, Instant.now()));
        when(movementLogRepository.findLatestTrustedPairPerLivestock(eq(1L), any(Instant.class))).thenReturn(animals);
        when(movementLogRepository.findLatestTrustedPairPerLivestock(eq(2L), any(Instant.class))).thenReturn(Map.of());
        when(profileService.windowStart(any(ZoneId.class))).thenReturn(Instant.now());
        when(profileService.recalculate(10L)).thenThrow(new IllegalStateException("db down"));
        when(profileService.recalculate(11L)).thenReturn(Optional.empty());

        scheduler.nightBatches(LocalDateTime.of(2026, 12, 1, 3, 10));

        verify(profileService).recalculate(11L);   // the next animal still runs
    }

    @Test
    void nightBatch_aFarmThatCrashedMidBatch_rerunsOnTheNextPoll() {
        Map<Long, Instant> animals = new LinkedHashMap<>(Map.of(10L, Instant.now()));
        when(movementLogRepository.findLatestTrustedPairPerLivestock(eq(1L), any(Instant.class)))
                .thenThrow(new IllegalStateException("db down"))
                .thenReturn(animals);
        when(movementLogRepository.findLatestTrustedPairPerLivestock(eq(2L), any(Instant.class))).thenReturn(Map.of());
        when(profileService.windowStart(any(ZoneId.class))).thenReturn(Instant.now());
        when(profileService.recalculate(10L)).thenReturn(Optional.empty());

        try {
            scheduler.nightBatches(LocalDateTime.of(2026, 12, 1, 3, 10));
            fail("the crash escapes the batch; poll() is what absorbs it");
        } catch (IllegalStateException expected) {
            // the farm was NOT marked as done for the day
        }

        scheduler.nightBatches(LocalDateTime.of(2026, 12, 1, 3, 25));

        verify(profileService).recalculate(10L);   // the same local night: rerun
    }

    @Test
    void eventPath_stopsAtMaxPerPoll() {
        Map<Long, Instant> latest = new LinkedHashMap<>();
        for (long id = 1; id <= 5; id++) {
            latest.put(id, Instant.now());
            lenient().when(profileRepository.findById(id)).thenReturn(Optional.empty());
        }
        when(movementLogRepository.findLatestTrustedPairPerLivestock(isNull(), any(Instant.class))).thenReturn(latest);
        lenient().when(profileService.recalculate(anyLong())).thenReturn(Optional.empty());
        properties.setMaxPerPoll(3);

        scheduler.dueAnimals();

        verify(profileService, times(3)).recalculate(anyLong());
    }

    @Test
    void pollSwallowsFailures_soTheScheduleSurvives() {
        when(livestockRepository.findDistinctFarmIds()).thenThrow(new IllegalStateException("db down"));

        scheduler.poll();   // must not throw
    }

    private static MovementProfile profileAt(Instant computedAt) {
        MovementProfile p = new MovementProfile();
        p.setComputedAt(computedAt);
        return p;
    }
}
