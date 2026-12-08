package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.application.signal.AlertCreatedEvent;
import com.smartlivestock.ranch.application.signal.SignalEventType;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.service.FenceStateMachine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Issue #78 §4.7: alert lifecycle keyed by
 * {@code (livestock_id, fence_id, phase, message_key)}.
 *
 * <p>Entering a new phase resolves the old ACTIVE row and creates a new one
 * (the timeline is never rewritten). Same phase with a different message_key
 * is a separate episode: the caller resolves the old key via
 * {@link #resolveEpisode} before creating the new one.</p>
 *
 * <p>Caller contract (T9): before calling {@link #applyDecision}, resolve any
 * residual phase of the same (livestock, fence) that is not the target phase
 * and the old message_key when the scenario changes (CROSS_SITE_ANOMALY ->
 * ESCAPE). Aggregate alerts use the home boundary fence_id.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FenceAlertLifecycleService {

    private final AlertRepository alertRepository;
    private final SignalRevisionService signalRevisionService;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * {@code type} / {@code severity} override the phase-derived defaults:
     * zone FAR stays FENCE_APPROACH / WARNING, while ESCAPE JUST_LEFT is
     * CRITICAL and SITE_TRANSFER FAR is WARNING (spec §4.5.1, §4.5.2, R11).
     * Null means "derive from phase".
     */
    public record AlertSpec(
            Long farmId,
            Long livestockId,
            Long fenceId,
            Long deviceId,
            FenceState phase,
            String messageKey,
            String messageArgs,
            String message,
            String confidence,
            String qualitySource,
            String source,
            AlertType type,
            Severity severity) {

        public AlertSpec(Long farmId, Long livestockId, Long fenceId, Long deviceId,
                         FenceState phase, String messageKey, String messageArgs, String message,
                         String confidence, String qualitySource, String source) {
            this(farmId, livestockId, fenceId, deviceId, phase, messageKey, messageArgs,
                    message, confidence, qualitySource, source, null, null);
        }
    }

    /**
     * Creates the ACTIVE episode if it does not exist. A concurrent duplicate
     * is stopped by the partial unique index; the RocketMQ redelivery then
     * finds the existing row here (the consumer transaction is atomic).
     */
    @Transactional
    public Alert createIfAbsent(AlertSpec spec) {
        Objects.requireNonNull(spec, "spec must not be null");
        Objects.requireNonNull(spec.phase(), "phase must not be null");
        Alert existing = findActiveEpisode(
                spec.livestockId(), spec.fenceId(), spec.phase(), spec.messageKey());
        if (existing != null) {
            return existing;
        }

        Alert alert = new Alert(spec.farmId(), spec.livestockId(), spec.fenceId(), spec.deviceId(),
                spec.type() != null ? spec.type() : typeFor(spec.phase()),
                spec.severity() != null ? spec.severity() : severityFor(spec.phase()),
                spec.message());
        alert.setPhase(spec.phase().name());
        alert.setMessageKey(spec.messageKey());
        alert.setMessageArgs(spec.messageArgs());
        alert.setConfidence(spec.confidence());
        alert.setQualitySource(spec.qualitySource());
        if (spec.source() != null) {
            alert.setSource(spec.source());
        }

        Alert saved = alertRepository.save(alert);
        signalRevisionService.bumpStatus(
                saved.getFarmId(), SignalEventType.ALERT_CHANGED, "ALERT", saved.getId());
        eventPublisher.publishEvent(new AlertCreatedEvent(saved.getFarmId(), saved.getId()));
        log.info("Created {} alert [{}] for livestock [{}] fence [{}] key [{}]",
                spec.phase(), saved.getId(), spec.livestockId(), spec.fenceId(), spec.messageKey());
        return saved;
    }

    /** Resolves every ACTIVE phase in {@code phases} for the same fence. */
    @Transactional
    public void resolvePhases(Long livestockId, Long fenceId, Collection<FenceState> phases) {
        if (phases == null || phases.isEmpty()) {
            return;
        }
        for (Alert alert : activeFenceAlerts(livestockId)) {
            if (!Objects.equals(fenceId, alert.getFenceId())) {
                continue;
            }
            FenceState phase = parsePhase(alert.getPhase());
            if (phase != null && phases.contains(phase)) {
                resolve(alert);
            }
        }
    }

    /** Resolves one exact episode (phase + message_key). */
    @Transactional
    public void resolveEpisode(Long livestockId, Long fenceId, FenceState phase, String messageKey) {
        Alert existing = findActiveEpisode(livestockId, fenceId, phase, messageKey);
        if (existing != null) {
            resolve(existing);
        }
    }

    /**
     * Resolves stale aggregate episodes. Only rows attached to one of the
     * farm's boundary fences participate — a zone FAR row shares
     * {@code alert.fence.escape} but must never be swept by the aggregate
     * reconciliation (P2 T9–T12 review H1). The row matching all of
     * (fence, phase, message key) is kept; every other aggregate row of the
     * animal is auto-resolved. A null keep triple resolves them all
     * (SAFE / NONE / UNASSIGNED_SITE).
     */
    @Transactional
    public void resolveAggregates(Long livestockId, Collection<String> baseMessageKeys,
                                  Collection<Long> boundaryFenceIds,
                                  Long keepFenceId, FenceState keepPhase,
                                  String keepMessageKey) {
        if (baseMessageKeys == null || baseMessageKeys.isEmpty()
                || boundaryFenceIds == null || boundaryFenceIds.isEmpty()) {
            return;
        }
        for (Alert alert : activeFenceAlerts(livestockId)) {
            if (alert.getFenceId() == null || !boundaryFenceIds.contains(alert.getFenceId())) {
                continue;
            }
            String key = alert.getMessageKey();
            if (key == null || !baseMessageKeys.contains(baseKey(key))) {
                continue;
            }
            boolean keep = keepFenceId != null
                    && keepPhase != null
                    && Objects.equals(keepFenceId, alert.getFenceId())
                    && keepPhase.name().equals(alert.getPhase())
                    && Objects.equals(keepMessageKey, key);
            if (!keep) {
                resolve(alert);
            }
        }
    }

    /**
     * Applies a state-machine decision: resolve the old phases, then create
     * the new phase/episode with the supplied message metadata.
     */
    @Transactional
    public void applyDecision(Long livestockId, Long farmId, Long fenceId, Long deviceId,
                              FenceStateMachine.Decision decision, String messageKey,
                              String messageArgs, String message, String confidence,
                              String qualitySource, String source) {
        if (decision == null) {
            return;
        }
        resolvePhases(livestockId, fenceId, decision.toResolve());
        for (FenceState phase : decision.toCreate()) {
            createIfAbsent(new AlertSpec(farmId, livestockId, fenceId, deviceId, phase,
                    messageKey, messageArgs, message, confidence, qualitySource, source));
        }
    }

    private Alert findActiveEpisode(Long livestockId, Long fenceId, FenceState phase,
                                    String messageKey) {
        if (phase == null) {
            return null;
        }
        for (Alert alert : activeFenceAlerts(livestockId)) {
            if (!Objects.equals(fenceId, alert.getFenceId())) {
                continue;
            }
            if (!phase.name().equals(alert.getPhase())) {
                continue;
            }
            if (messageKey == null ? alert.getMessageKey() == null
                    : messageKey.equals(alert.getMessageKey())) {
                return alert;
            }
        }
        return null;
    }

    private List<Alert> activeFenceAlerts(Long livestockId) {
        List<Alert> active = new ArrayList<>();
        active.addAll(alertRepository.findByLivestockIdAndTypeAndStatus(
                livestockId, AlertType.FENCE_APPROACH, AlertStatus.ACTIVE));
        active.addAll(alertRepository.findByLivestockIdAndTypeAndStatus(
                livestockId, AlertType.FENCE_BREACH, AlertStatus.ACTIVE));
        return active;
    }

    /** Resolves one row with an explicit reason (invalidation sweep, §4.9). */
    @Transactional
    public void resolveWithReason(Alert alert, String resolvedType) {
        alert.autoResolve(resolvedType);
        Alert saved = alertRepository.save(alert);
        signalRevisionService.bumpStatus(
                saved.getFarmId(), SignalEventType.ALERT_CHANGED, "ALERT", saved.getId());
        log.info("Resolved alert [{}] for livestock [{}] fence [{}] phase [{}] as {}",
                saved.getId(), saved.getLivestockId(), saved.getFenceId(), saved.getPhase(),
                resolvedType);
    }

    private void resolve(Alert alert) {
        alert.autoResolve();
        Alert saved = alertRepository.save(alert);
        signalRevisionService.bumpStatus(
                saved.getFarmId(), SignalEventType.ALERT_CHANGED, "ALERT", saved.getId());
        log.info("Resolved alert [{}] for livestock [{}] fence [{}] phase [{}]",
                saved.getId(), saved.getLivestockId(), saved.getFenceId(), saved.getPhase());
    }

    /**
     * Invalidation sweep (issue #78 §4.9): a geometry / ownership / status
     * change resolves every ACTIVE alert of the fence with the matching
     * {@code resolved_type}. No new rows are created here — the next credible
     * fix re-establishes what still holds.
     */
    @Transactional
    public int autoResolveForFence(Long fenceId, String resolvedType) {
        if (fenceId == null) {
            return 0;
        }
        int resolved = 0;
        for (Alert alert : alertRepository.findByFenceIdAndStatus(
                fenceId, AlertStatus.ACTIVE)) {
            alert.autoResolve(resolvedType);
            Alert saved = alertRepository.save(alert);
            signalRevisionService.bumpStatus(
                    saved.getFarmId(), SignalEventType.ALERT_CHANGED, "ALERT", saved.getId());
            resolved++;
        }
        if (resolved > 0) {
            log.info("Auto-resolved {} alert(s) of fence [{}] as {}",
                    resolved, fenceId, resolvedType);
        }
        return resolved;
    }

    /** Strips the rebaseline suffix so aggregate keys compare by scenario. */
    static String baseKey(String messageKey) {
        return FenceAlertKeys.baseKey(messageKey);
    }

    private static FenceState parsePhase(String phase) {
        if (phase == null) {
            return null;
        }
        try {
            return FenceState.valueOf(phase);
        } catch (IllegalArgumentException e) {
            log.warn("Ignoring alert with unknown phase '{}'", phase);
            return null;
        }
    }

    private static AlertType typeFor(FenceState phase) {
        return phase == FenceState.FAR ? AlertType.FENCE_BREACH : AlertType.FENCE_APPROACH;
    }

    private static Severity severityFor(FenceState phase) {
        return phase == FenceState.FAR ? Severity.CRITICAL : Severity.WARNING;
    }
}
