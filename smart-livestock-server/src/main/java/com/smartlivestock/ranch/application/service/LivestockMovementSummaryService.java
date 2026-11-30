package com.smartlivestock.ranch.application.service;

import com.smartlivestock.identity.application.TenantZoneResolver;
import com.smartlivestock.ranch.domain.model.LivestockMovementLog;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.MovementState;
import com.smartlivestock.ranch.domain.port.HealthQueryPort;
import com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Movement summary of one animal for the livestock detail card
 * (issue #23, step-count rules confirmed 2026-11-30): current speed and
 * today's distance come from the movement records (measured between credible
 * fixes, so jumps and transports never inflate them); today's steps are shown
 * against the animal's own baseline, never a herd-wide range.
 */
@Service
@RequiredArgsConstructor
public class LivestockMovementSummaryService {

    /** Days of the animal's own history behind the step baseline. */
    static final int STEP_BASELINE_DAYS = 7;

    private final LivestockRepository livestockRepository;
    private final LivestockMovementLogRepository movementLogRepository;
    private final HealthQueryPort healthQueryPort;
    private final TenantZoneResolver tenantZoneResolver;

    /**
     * @param currentSpeedMps       implied speed of the latest TRUSTED fix; null when there is none or it could not be inferred
     * @param speedAt               time of that fix
     * @param movementState         fence-alert state machine, e.g. TRANSPORT while the animal is on a vehicle
     * @param todayDistanceM        credible distance since the farm-local day start
     * @param todaySteps            accelerometer steps since the day start; null when none were reported today
     * @param baselineDailyAvgSteps mean daily steps over the prior {@value #STEP_BASELINE_DAYS} days that carried steps
     * @param stepsReported         false when the device never reported steps (show "—", not 0)
     */
    public record MovementSummary(
            BigDecimal currentSpeedMps,
            Instant speedAt,
            MovementState movementState,
            BigDecimal todayDistanceM,
            Long todaySteps,
            Double baselineDailyAvgSteps,
            boolean stepsReported
    ) {}

    @Transactional(readOnly = true)
    public MovementSummary summarize(Long livestockId) {
        Livestock livestock = livestockRepository.findById(livestockId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "error.livestockNotFound", new Object[]{livestockId}));
        ZoneId zone = tenantZoneResolver.zoneForFarm(livestock.getFarmId(), null);
        Instant todayStart = LocalDate.now(zone).atStartOfDay(zone).toInstant();

        // Latest TRUSTED fix: a suspect row carries the implied speed of a jump.
        LivestockMovementLog latest = movementLogRepository.findLatestTrustedByLivestockId(livestockId).orElse(null);
        BigDecimal todayDistance = movementLogRepository.sumDistanceMetersSince(livestockId, todayStart);
        HealthQueryPort.StepSummary steps =
                healthQueryPort.stepSummary(livestockId, todayStart, zone, STEP_BASELINE_DAYS);

        return new MovementSummary(
                latest != null ? latest.getSpeedMps() : null,
                latest != null ? latest.getRecordedAt() : null,
                livestock.getMovementState(),
                todayDistance,
                steps.todaySteps(),
                steps.baselineDailyAvgSteps(),
                steps.stepsReported()
        );
    }
}
