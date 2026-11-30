package com.smartlivestock.ranch.infrastructure.adapter;

import com.smartlivestock.health.domain.model.ActivityLog;
import com.smartlivestock.health.domain.model.HealthSnapshot;
import com.smartlivestock.health.domain.model.TempStatus;
import com.smartlivestock.health.domain.model.MotilityStatus;
import com.smartlivestock.health.domain.model.ContactTrace;
import com.smartlivestock.health.domain.repository.ActivityLogRepository;
import com.smartlivestock.health.domain.repository.ContactTraceRepository;
import com.smartlivestock.health.domain.repository.HealthSnapshotRepository;
import com.smartlivestock.ranch.domain.port.HealthQueryPort;
import com.smartlivestock.health.domain.port.RanchQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class HealthQueryPortAdapter implements HealthQueryPort {

    private final HealthSnapshotRepository snapshotRepository;
    private final ContactTraceRepository contactTraceRepository;
    private final RanchQueryPort ranchQueryPort;
    private final ActivityLogRepository activityLogRepository;

    @Override
    public StepSummary stepSummary(Long livestockId, Instant todayStart, ZoneId zone, int baselineDays) {
        // One fetch over [today - baselineDays, now): ~10^3 rows at a 5-minute cadence.
        List<ActivityLog> rows = activityLogRepository.findWindowByLivestockId(
                livestockId, todayStart.minus(Duration.ofDays(baselineDays)), Instant.now());
        LocalDate today = todayStart.atZone(zone).toLocalDate();
        long todaySum = 0;
        boolean anyToday = false;
        Map<LocalDate, Long> perDay = new HashMap<>();
        for (ActivityLog row : rows) {
            if (row.getStepCount() == null || row.getRecordedAt() == null) {
                continue;
            }
            long steps = row.getStepCount();
            if (!row.getRecordedAt().isBefore(todayStart)) {
                todaySum += steps;
                anyToday = true;
            }
            perDay.merge(row.getRecordedAt().atZone(zone).toLocalDate(), steps, Long::sum);
        }
        // Only days that actually carried steps enter the average, so a device
        // that reports steps sporadically is not diluted by empty days.
        List<Long> baseline = perDay.entrySet().stream()
                .filter(e -> e.getKey().isBefore(today))
                .map(Map.Entry::getValue)
                .toList();
        Double average = baseline.isEmpty()
                ? null : baseline.stream().mapToLong(Long::longValue).average().orElse(0.0);
        return new StepSummary(anyToday ? todaySum : null, average, !perDay.isEmpty());
    }

    @Override
    public Optional<LivestockHealthState> findHealthByLivestockId(Long livestockId) {
        return snapshotRepository.findByLivestockId(livestockId)
                .map(s -> new LivestockHealthState(
                        s.getLivestockId(),
                        statusString(s.getTempStatus()),
                        statusString(s.getMotilityStatus()),
                        s.getEstrusScore() != null ? s.getEstrusScore() : 0,
                        s.getCurrentTemp(),
                        s.getCurrentMotility(),
                        s.getActivityStatus() != null ? s.getActivityStatus().name() : "NORMAL",
                        // Nullable on purpose: null = never scored / released (NIX-381)
                        s.getCalvingRiskScore()
                ));
    }

    @Override
    public List<LivestockHealthState> findHealthByFarmId(Long farmId) {
        return snapshotRepository.findByFarmId(farmId).stream()
                .map(s -> new LivestockHealthState(
                        s.getLivestockId(),
                        statusString(s.getTempStatus()),
                        statusString(s.getMotilityStatus()),
                        s.getEstrusScore() != null ? s.getEstrusScore() : 0,
                        s.getCurrentTemp(),
                        s.getCurrentMotility(),
                        s.getActivityStatus() != null ? s.getActivityStatus().name() : "NORMAL",
                        s.getCalvingRiskScore()
                ))
                .toList();
    }

   @Override
   public HealthOverview getHealthOverview(Long farmId) {
       List<HealthSnapshot> snapshots = snapshotRepository.findByFarmId(farmId);
        // Active livestock IDs exclude soft-deleted records; use them to filter
        // out stale health snapshots left by deleted livestock, otherwise
        // healthyCount / total can exceed 1.0 (>100%).
        Set<Long> activeLivestockIds = ranchQueryPort.findAllByFarmId(farmId).stream()
                .map(l -> l.id())
                .collect(Collectors.toSet());
        int total = activeLivestockIds.size();
        List<HealthSnapshot> activeSnapshots = snapshots.stream()
                .filter(s -> activeLivestockIds.contains(s.getLivestockId()))
                .toList();
       int alertCount = ranchQueryPort.countActiveAlertsByFarmId(farmId);

        long healthyCount = activeSnapshots.stream()
               .filter(s -> s.getTempStatus() == TempStatus.NORMAL
                       && s.getMotilityStatus() == MotilityStatus.NORMAL)
               .count();
        Double healthyRate = total > 0 ? (double) healthyCount / total : null;

       int criticalCount = (int) snapshots.stream()
                .filter(s -> activeLivestockIds.contains(s.getLivestockId()))
               .filter(s -> s.getTempStatus() == TempStatus.CRITICAL)
               .count();

       int feverAbnormal = (int) snapshots.stream()
                .filter(s -> activeLivestockIds.contains(s.getLivestockId()))
               .filter(s -> s.getTempStatus() == TempStatus.FEVER || s.getTempStatus() == TempStatus.CRITICAL)
               .count();
       int feverCritical = criticalCount;

       int digestiveAbnormal = (int) snapshots.stream()
                .filter(s -> activeLivestockIds.contains(s.getLivestockId()))
               .filter(s -> s.getMotilityStatus() == MotilityStatus.ABNORMAL)
               .count();
       int digestiveWatch = (int) snapshots.stream()
                .filter(s -> activeLivestockIds.contains(s.getLivestockId()))
               .filter(s -> s.getMotilityStatus() == MotilityStatus.LOW)
               .count();

       int estrusHighScore = (int) snapshots.stream()
                .filter(s -> activeLivestockIds.contains(s.getLivestockId()))
               .filter(s -> s.getEstrusScore() != null && s.getEstrusScore() >= 70)
               .count();

       // NIX-389 calving scene bands over the current snapshot score:
       // >= 70 alert level, 50-69 watch level. A null score (never assessed
       // or released) and livestock without a snapshot row count nowhere.
       List<HealthSnapshot> activeSnapshotRows = snapshots.stream()
               .filter(s -> activeLivestockIds.contains(s.getLivestockId()))
               .toList();
       int calvingHighRisk = (int) activeSnapshotRows.stream()
               .filter(s -> s.getCalvingRiskScore() != null && s.getCalvingRiskScore() >= 70)
               .count();
       int calvingWatch = (int) activeSnapshotRows.stream()
               .filter(s -> s.getCalvingRiskScore() != null && s.getCalvingRiskScore() >= 50
                       && s.getCalvingRiskScore() < 70)
               .count();

       double epidemicAbnormalRate = total > 0
               ? (double) snapshots.stream()
                        .filter(s -> activeLivestockIds.contains(s.getLivestockId()))
                       .filter(s -> s.getTempStatus() != TempStatus.NORMAL
                               || s.getMotilityStatus() != MotilityStatus.NORMAL)
                       .count() / total
               : 0.0;

        return new HealthOverview(
                total, healthyRate != null ? Math.round(healthyRate * 1000.0) / 1000.0 : null,
                alertCount, criticalCount,
                feverAbnormal, feverCritical,
                digestiveAbnormal, digestiveWatch,
                estrusHighScore,
                Math.round(epidemicAbnormalRate * 1000.0) / 1000.0,
                calvingHighRisk, calvingWatch
        );
    }

    @Override
    public Optional<MarkedSourceState> findMarkedSourceByLivestockId(Long livestockId) {
        // "from of a marked row IS the source" (markDiseased flips participating
        // rows to from=target before stamping): only marked outbound rows belong
        // to this livestock's epidemic claim, unmarked pool rows do not count.
        List<ContactTrace> markedRows = contactTraceRepository
                .findByFromLivestockIdOrderByLastContactAtDesc(livestockId).stream()
                .filter(row -> row.getMarkedAt() != null)
                .toList();
        if (markedRows.isEmpty()) {
            return Optional.empty();
        }
        ContactTrace latest = markedRows.stream()
                .max(Comparator.comparing(ContactTrace::getMarkedAt))
                .orElseThrow();
        return Optional.of(new MarkedSourceState(
                latest.getDiseaseType(), latest.getMarkedAt(), markedRows.size()));
    }

    private String statusString(Enum<?> status) {
        return status != null ? status.name() : "NORMAL";
    }
}
