package com.smartlivestock.ranch.application.service;

import com.smartlivestock.identity.application.TenantZoneResolver;
import com.smartlivestock.ranch.domain.model.MovementProfile;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.repository.MovementProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps movement profiles current (issue #23, ruling D3).
 * <ul>
 *   <li>Event-triggered: an animal whose latest trusted pair is newer than
 *       its profile plus the throttle is recomputed (bounded per poll).</li>
 *   <li>Farm-local night batch: once per local day, at {@code nightHour} in
 *       the farm's own timezone, every animal of the farm with a trusted
 *       pair in the window is recomputed — the authoritative pass that also
 *       covers animals whose event-triggered pass was throttled. Animals
 *       rest at night, so the batch runs on a quiet window, and farms in
 *       different timezones follow their own local night.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MovementProfileScheduler {

    private final MovementProfileService profileService;
    private final MovementProfileRepository profileRepository;
    private final LivestockMovementLogRepository movementLogRepository;
    private final LivestockRepository livestockRepository;
    private final TenantZoneResolver tenantZoneResolver;
    private final MovementProfileProperties properties;

    /** Farm → local date of its last night batch (process-local; a restart just reruns it). */
    private final Map<Long, LocalDate> lastNightBatchByFarm = new ConcurrentHashMap<>();

    @Scheduled(fixedDelayString = "${smartlivestock.movement-profile.poll-ms:900000}")
    public void poll() {
        if (!properties.isEnabled()) {
            return;
        }
        // A scheduled method must never let an exception escape: it would
        // silently cancel every later run on the shared pool.
        try {
            nightBatches();
            dueAnimals();
        } catch (Throwable t) {
            log.error("Movement profile poll failed - schedule kept alive", t);
        }
    }

    void nightBatches() {
        nightBatches(null);
    }

    /**
     * @param fixedLocalNow the farm-local "now" to evaluate; null means the
     *        real clock. Tests pass a fixed time to land inside the night hour.
     */
    void nightBatches(LocalDateTime fixedLocalNow) {
        for (Long farmId : livestockRepository.findDistinctFarmIds()) {
            ZoneId zone = tenantZoneResolver.zoneForFarm(farmId, null);
            LocalDateTime local = fixedLocalNow != null ? fixedLocalNow : LocalDateTime.now(zone);
            if (local.getHour() != properties.getNightHour()
                    || local.toLocalDate().equals(lastNightBatchByFarm.get(farmId))) {
                continue;
            }
            lastNightBatchByFarm.put(farmId, local.toLocalDate());
            Instant windowStart = profileService.windowStart(zone);
            Map<Long, Instant> latest = movementLogRepository.findLatestTrustedPairPerLivestock(farmId, windowStart);
            int recomputed = 0;
            for (Long livestockId : latest.keySet()) {
                if (profileService.recalculate(livestockId).isPresent()) {
                    recomputed++;
                }
            }
            log.info("Movement profile night batch for farm {} at {} {}: {} animal(s) recomputed",
                    farmId, local.toLocalDate(), zone, recomputed);
        }
    }

    void dueAnimals() {
        Instant since = Instant.now().minus(Duration.ofDays(properties.getWindowDays()));
        Duration throttle = Duration.ofMinutes(properties.getRecalcThrottleMinutes());
        // The bound counts attempts, not only successful recomputations: an
        // animal that no longer exists must not let the loop run unbounded.
        int attempted = 0;
        for (Map.Entry<Long, Instant> e : movementLogRepository.findLatestTrustedPairPerLivestock(null, since).entrySet()) {
            if (attempted >= properties.getMaxPerPoll()) {
                break;
            }
            Optional<MovementProfile> profile = profileRepository.findById(e.getKey());
            boolean due = profile.isEmpty()
                    || e.getValue().isAfter(profile.get().getComputedAt().plus(throttle));
            if (due) {
                attempted++;
                profileService.recalculate(e.getKey());
            }
        }
        if (attempted > 0) {
            log.debug("Movement profiles recomputed on event: {}", attempted);
        }
    }
}
