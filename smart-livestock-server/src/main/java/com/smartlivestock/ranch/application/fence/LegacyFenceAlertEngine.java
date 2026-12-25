package com.smartlivestock.ranch.application.fence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.service.AlertSuppressionService;
import com.smartlivestock.ranch.application.signal.AlertCreatedEvent;
import com.smartlivestock.ranch.application.signal.SignalEventType;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.service.FenceBreachDetector;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Pre-#78 fence evaluation, moved out of {@code GpsLogEventConsumer} without
 * behaviour changes. Farms on {@code farms.alert_mode=LEGACY} (the default
 * during rollout) keep exactly the old semantics; all legacy regression tests
 * still target this path.
 */
@Slf4j
@Component
public class LegacyFenceAlertEngine implements FenceAlertEngine {

    private final FenceRepository fenceRepository;
    private final AlertRepository alertRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final SignalRevisionService signalRevisionService;
    private final FenceBreachDetector fenceBreachDetector;
    private final ObjectMapper objectMapper;
    /** Dismiss = silence (spec §2.2): consulted before every legacy row write. */
    private final AlertSuppressionService suppressionService;

    public LegacyFenceAlertEngine(FenceRepository fenceRepository,
                                  AlertRepository alertRepository,
                                  ApplicationEventPublisher eventPublisher,
                                  SignalRevisionService signalRevisionService,
                                  FenceBreachDetector fenceBreachDetector,
                                  ObjectMapper objectMapper,
                                  AlertSuppressionService suppressionService) {
        this.fenceRepository = fenceRepository;
        this.alertRepository = alertRepository;
        this.eventPublisher = eventPublisher;
        this.signalRevisionService = signalRevisionService;
        this.fenceBreachDetector = fenceBreachDetector;
        this.objectMapper = objectMapper;
        this.suppressionService = suppressionService;
    }

    @Override
    public String mode() {
        return "LEGACY";
    }

    @Override
    public void onFix(FenceAlertContext context) {
        evaluateFences(context.livestock(), context.farmId(), context.previous(),
                context.hasPrevious(), context.position(), context.source());
    }

    @Override
    public void onRebaseline(FenceAlertContext context) {
        // Old behaviour: an animal that lands back inside a fence after a gap
        // or a drift recovery is safe, so its open fence alerts are closed.
        if (context.to().advancesPosition()) {
            resolveIfInsideAnyFence(context.livestock().getId(), context.farmId(), context.position());
        }
    }

    private List<Fence> activeFences(Long farmId) {
        return fenceRepository.findByFarmId(farmId).stream().filter(Fence::isActive).toList();
    }

    private boolean insideAny(List<Fence> fences, GpsCoordinate position) {
        return fences.stream().anyMatch(fence -> fence.contains(position));
    }

    /** Close the animal's open fence alerts when the fix lands inside an active fence. */
    private void resolveIfInsideAnyFence(Long livestockId, Long farmId, GpsCoordinate position) {
        List<Fence> fences = activeFences(farmId);
        if (!fences.isEmpty() && insideAny(fences, position)) {
            autoResolveFenceAlerts(livestockId, farmId);
        }
    }

    /**
     * Fence evaluation under the exit-attribution rules. Only called for a
     * NORMAL → NORMAL trusted, continuous fix.
     *
     * @param previous credible position before this fix, null on the first fix
     */
    private void evaluateFences(Livestock livestock, Long farmId, GpsCoordinate previous,
                                boolean hasPrevious, GpsCoordinate position, String source) {
        List<Fence> fences = activeFences(farmId);
        if (fences.isEmpty()) return;

        // Inside any active fence → safe: resolve everything, raise nothing.
        if (insideAny(fences, position)) {
            autoResolveFenceAlerts(livestock.getId(), farmId);
            return;
        }

        // First fix of the animal: nothing has been exited yet.
        if (!hasPrevious) return;

        // Fences the animal actually left on this fix.
        List<Fence> exited = fences.stream()
                .filter(fence -> fence.contains(previous))
                .toList();

        boolean inAnyBuffer = fences.stream().anyMatch(fence -> fence.containsBuffer(position));
        if (!inAnyBuffer) {
            // Open ground. Breach every fence left on this fix; when the exit
            // itself landed in a buffer on an earlier fix (approach warning),
            // escalate that warning now that the animal is fully out.
            List<Fence> breached = exited.isEmpty()
                    ? fencesWithActiveApproach(livestock.getId(), previous, fences)
                    : exited;
            for (Fence fence : breached) {
                createAlertIfNeeded(livestock, fence, AlertType.FENCE_BREACH,
                        Severity.CRITICAL, position, source);
            }
            if (!breached.isEmpty()) {
                // Only escalation to FENCE_BREACH supersedes FENCE_APPROACH.
                autoResolveOppositeTypeAlerts(livestock.getId(), breached);
            }
            return;
        }

        // Still inside some fence's buffer. A fix in the buffer of a fence the
        // animal did NOT just leave is a transition toward that paddock (no
        // alert, rule 1) — even when the buffers overlap and the fix is inside
        // the exited fence's buffer as well. Only a fence just left on this
        // fix, with no other fence ahead, raises the approach warning.
        boolean headingToAnotherPaddock = fences.stream()
                .anyMatch(fence -> !exited.contains(fence) && fence.containsBuffer(position));
        if (headingToAnotherPaddock) return;
        for (Fence fence : exited) {
            if (fenceBreachDetector.isApproaching(fence, position)) {
                createAlertIfNeeded(livestock, fence, AlertType.FENCE_APPROACH,
                        Severity.WARNING, position, source);
            }
        }
    }

    /**
     * Active fences of the animal carrying an unresolved FENCE_APPROACH alert
     * whose buffer held the previous credible fix — i.e. the animal really was
     * leaving that fence. Approach alerts left over from the per-fix fan-out
     * that preceded issue #23 were raised for fences the animal was never near;
     * those are not escalated when the animal is next seen in open ground.
     */
    private List<Fence> fencesWithActiveApproach(Long livestockId, GpsCoordinate previous, List<Fence> fences) {
        List<Long> approachFenceIds = alertRepository
                .findByLivestockIdAndTypeAndStatus(livestockId, AlertType.FENCE_APPROACH, AlertStatus.ACTIVE)
                .stream().map(Alert::getFenceId).toList();
        return fences.stream()
                .filter(fence -> approachFenceIds.contains(fence.getId()))
                .filter(fence -> previous != null && fence.containsBuffer(previous))
                .toList();
    }

    private void autoResolveFenceAlerts(Long livestockId, Long farmId) {
        // Task 4 (spec §2.2): the clear scope must match the resolved rows —
        // this method releases the livestock's rows across ALL fences, so it
        // clears the livestock's suppressions across all fences too. Done
        // unconditionally: a dismissed episode leaves no ACTIVE row here but
        // its suppression must still clear once the animal is back inside.
        suppressionService.clearLivestockFenceScopes(livestockId,
                AlertSuppressionService.REASON_FENCE_BACK_TO_SAFE);
        List<Alert> breachAlerts = alertRepository.findByLivestockIdAndTypeAndStatus(
                livestockId, AlertType.FENCE_BREACH, AlertStatus.ACTIVE);
        List<Alert> approachAlerts = alertRepository.findByLivestockIdAndTypeAndStatus(
                livestockId, AlertType.FENCE_APPROACH, AlertStatus.ACTIVE);

        for (Alert alert : breachAlerts) {
            alert.autoResolve();
            alertRepository.save(alert);
            signalRevisionService.bumpStatus(
                    farmId, SignalEventType.ALERT_CHANGED, "ALERT", alert.getId());
            log.info("Auto-resolved FENCE_BREACH alert [{}] for livestock [{}] - returned to safe zone",
                    alert.getId(), livestockId);
        }
        for (Alert alert : approachAlerts) {
            alert.autoResolve();
            alertRepository.save(alert);
            signalRevisionService.bumpStatus(
                    farmId, SignalEventType.ALERT_CHANGED, "ALERT", alert.getId());
            log.info("Auto-resolved FENCE_APPROACH alert [{}] for livestock [{}] - returned to safe zone",
                    alert.getId(), livestockId);
        }
    }

    /**
     * Create fence alert if there isn't already an active one for this livestock+fence+type.
     */
    private void createAlertIfNeeded(Livestock livestock, Fence fence, AlertType type,
                                     Severity severity, GpsCoordinate position, String source) {
        // Check for existing active alert of same type for this livestock
        List<Alert> existing = alertRepository.findByLivestockIdAndTypeAndStatus(
                livestock.getId(), type, AlertStatus.ACTIVE);
        // Only create if no existing alert for this specific fence
        boolean hasExistingForFence = existing.stream()
                .anyMatch(a -> fence.getId().equals(a.getFenceId()));
        if (hasExistingForFence) return;

        String typeLabel = type == AlertType.FENCE_BREACH ? "越出" : "接近";
        String messageKey = type == AlertType.FENCE_BREACH
                ? "alert.fence.breach" : "alert.fence.approach";
        // Dismiss = silence (spec §2.2): a dismissed legacy row is not rebuilt
        // while its suppression is active; the approach → breach escalation
        // (rank 1 → 3 in the service) still passes through.
        if (suppressionService.shouldSuppressLegacyFenceAlert(
                livestock.getFarmId(), livestock.getId(), fence, type, messageKey, severity)) {
            return;
        }
        String msg = String.format("牲畜 [%s] %s围栏 [%s]，位置: (%s, %s)",
                livestock.getLivestockCode(), typeLabel, fence.getName(),
                position.latitude(), position.longitude());
        Alert alert = new Alert(livestock.getFarmId(), livestock.getId(), fence.getId(),
                type, severity, msg);
        alert.setSource("DATAGEN".equals(source) ? "DATAGEN" : "RULE");
        alert.setMessageKey(messageKey);
        alert.setMessageArgs(toJson(List.of(
                livestock.getLivestockCode(),
                fence.getName(),
                position.latitude().toPlainString(),
                position.longitude().toPlainString()
        )));
        alertRepository.save(alert);
        signalRevisionService.bumpStatus(
                livestock.getFarmId(), SignalEventType.ALERT_CHANGED,
                "ALERT", alert.getId());
        eventPublisher.publishEvent(new AlertCreatedEvent(livestock.getFarmId(), alert.getId()));
        log.info("Created {} alert for livestock [{}] fence [{}]", type, livestock.getId(), fence.getId());
    }

    /**
     * When livestock transitions to FENCE_BREACH, auto-resolve any FENCE_APPROACH for same fence.
     * Vice versa is not needed since approach is a softer state.
     */
    private void autoResolveOppositeTypeAlerts(Long livestockId, List<Fence> fences) {
        // If livestock is now fully breaching, resolve any approach alerts for same fences
        List<Alert> approachAlerts = alertRepository.findByLivestockIdAndTypeAndStatus(
                livestockId, AlertType.FENCE_APPROACH, AlertStatus.ACTIVE);
        for (Alert alert : approachAlerts) {
            if (fences.stream().anyMatch(f -> f.getId().equals(alert.getFenceId()))) {
                alert.autoResolve();
                alertRepository.save(alert);
                signalRevisionService.bumpStatus(
                        alert.getFarmId(), SignalEventType.ALERT_CHANGED,
                        "ALERT", alert.getId());
                log.info("Auto-resolved FENCE_APPROACH [{}] - escalated to FENCE_BREACH", alert.getId());
            }
        }
    }

    private String toJson(List<String> args) {
        try {
            return objectMapper.writeValueAsString(args);
        } catch (Exception e) {
            return "[]";
        }
    }
}
