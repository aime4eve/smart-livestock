package com.smartlivestock.ranch.application.service;

import com.smartlivestock.identity.application.TenantZoneResolver;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.MovementProfile;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository.TrustedPair;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.repository.MovementProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Learns each animal's movement profile from its own trusted fix pairs
 * (issue #23, rulings D1 / D2 / D3).
 *
 * <p>Discipline mirrors the individual temperature baseline: only trusted
 * (NORMAL) pairs from real sources are admitted; the window is a set of
 * farm-local calendar days and the profile is recomputed from event time
 * (online fixes only trigger it, never feed back into the very judgment
 * that produced them); days without {@code minSamplesPerDay} pairs do not
 * count. With {@code minQualifiedDays} qualified days the profile is
 * LEARNED and its threshold min(max(k × P95, floor), species ceiling) is
 * the animal's ruler; otherwise the animal keeps the species ceiling.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MovementProfileService {

    private final MovementProfileRepository profileRepository;
    private final LivestockMovementLogRepository movementLogRepository;
    private final LivestockRepository livestockRepository;
    private final TenantZoneResolver tenantZoneResolver;
    private final MovementProfileProperties properties;

    public record Recalculation(Long livestockId, MovementProfile.Source source, int qualifiedDays,
                                BigDecimal speedP95Mps, BigDecimal thresholdMps) {}

    /** Start of the profile window for a farm: the first of the {@code windowDays} local days. */
    public Instant windowStart(ZoneId farmZone) {
        return LocalDate.now(farmZone).minusDays(properties.getWindowDays() - 1).atStartOfDay(farmZone).toInstant();
    }

    @Transactional
    public Optional<Recalculation> recalculate(Long livestockId) {
        Optional<Livestock> livestock = livestockRepository.findById(livestockId);
        if (livestock.isEmpty()) {
            return Optional.empty();
        }
        Livestock animal = livestock.get();
        ZoneId zone = tenantZoneResolver.zoneForFarm(animal.getFarmId(), null);
        Instant windowStart = windowStart(zone);

        // One fetch over the window (≤ a few thousand rows at a 5-minute cadence).
        Map<LocalDate, List<Double>> perDay = new TreeMap<>();
        for (TrustedPair pair : movementLogRepository.findTrustedPairs(livestockId, windowStart)) {
            perDay.computeIfAbsent(pair.recordedAt().atZone(zone).toLocalDate(), d -> new ArrayList<>())
                    .add(pair.speedMps());
        }
        int qualifiedDays = 0;
        List<Double> admitted = new ArrayList<>();
        for (List<Double> speeds : perDay.values()) {
            // Only qualified days enter the picture: a day with a lone pair says little.
            if (speeds.size() >= properties.getMinSamplesPerDay()) {
                qualifiedDays++;
                admitted.addAll(speeds);
            }
        }

        MovementProfile profile = new MovementProfile();
        profile.setLivestockId(livestockId);
        profile.setFarmId(animal.getFarmId());
        profile.setWindowStart(windowStart);
        profile.setComputedAt(Instant.now());
        profile.setAlgorithmVersion(properties.getAlgorithmVersion());
        profile.setSampleCount(admitted.size());
        profile.setQualifiedDays(qualifiedDays);
        if (qualifiedDays >= properties.getMinQualifiedDays()) {
            Collections.sort(admitted);
            double p95 = nearestRank(admitted, 0.95);
            double threshold = Math.min(
                    Math.max(properties.getK() * p95, properties.getFloorMps()),
                    animal.getSpecies().normalMaxSpeedMps());
            profile.setSource(MovementProfile.Source.LEARNED);
            profile.setSpeedP50Mps(scale(nearestRank(admitted, 0.50)));
            profile.setSpeedP95Mps(scale(p95));
            profile.setSpeedMaxMps(scale(admitted.get(admitted.size() - 1)));
            profile.setThresholdMps(scale(threshold));
        } else {
            // Not enough qualified days: the animal stays on the species ceiling.
            profile.setSource(MovementProfile.Source.DEFAULT);
        }
        profileRepository.save(profile);
        return Optional.of(new Recalculation(livestockId, profile.getSource(), qualifiedDays,
                profile.getSpeedP95Mps(), profile.getThresholdMps()));
    }

    /**
     * The ruler for judging this animal's fixes: its learned threshold,
     * or the species ceiling while no profile is learned.
     */
    @Transactional(readOnly = true)
    public double thresholdFor(Livestock livestock) {
        return profileRepository.findById(livestock.getId())
                .filter(MovementProfile::isLearned)
                .map(p -> p.getThresholdMps().doubleValue())
                .orElse(livestock.getSpecies().normalMaxSpeedMps());
    }

    /** Nearest-rank percentile of an ascending list. */
    static double nearestRank(List<Double> ascending, double p) {
        int index = (int) Math.ceil(p * ascending.size()) - 1;
        return ascending.get(Math.max(0, Math.min(index, ascending.size() - 1)));
    }

    private static BigDecimal scale(double v) {
        return BigDecimal.valueOf(v).setScale(4, RoundingMode.HALF_UP);
    }
}
