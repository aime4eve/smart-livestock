package com.smartlivestock.platform.messaging.push;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.identity.domain.repository.UserFarmAssignmentRepository;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataUserRepository;
import com.smartlivestock.identity.infrastructure.persistence.entity.UserJpaEntity;
import com.smartlivestock.ranch.application.service.AlertMessageLocalizer;
import com.smartlivestock.ranch.application.signal.AlertCreatedEvent;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * NIX-430: pushes alerts to the devices of the farm's active members.
 * Listens for {@link AlertCreatedEvent} after the alert commit, then fans
 * out off-thread: recipients = farm ACTIVE assignments whose
 * {@code users.push_alerts_enabled} is on, tokens filtered to the server's
 * APNs environment. Invalid tokens reported by APNs are reaped.
 */
@Service
public class PushDispatchService {

    private static final Logger log = LoggerFactory.getLogger(PushDispatchService.class);

    private final PushProperties properties;
    private final ApnsPushService apnsPushService;
    private final AlertRepository alertRepository;
    private final AlertMessageLocalizer alertMessageLocalizer;
    private final UserFarmAssignmentRepository userFarmAssignmentRepository;
    private final SpringDataUserRepository userRepository;
    private final SpringDataUserPushTokenRepository pushTokenRepository;
    private final ObjectMapper objectMapper;

    /** Serializes the (small) fan-out work; the network IO itself is Pushy-async. */
    private final ExecutorService dispatchExecutor =
            Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "push-dispatch");
                t.setDaemon(true);
                return t;
            });

    public PushDispatchService(PushProperties properties, ApnsPushService apnsPushService,
                               AlertRepository alertRepository,
                               AlertMessageLocalizer alertMessageLocalizer,
                               UserFarmAssignmentRepository userFarmAssignmentRepository,
                               SpringDataUserRepository userRepository,
                               SpringDataUserPushTokenRepository pushTokenRepository,
                               ObjectMapper objectMapper) {
        this.properties = properties;
        this.apnsPushService = apnsPushService;
        this.alertRepository = alertRepository;
        this.alertMessageLocalizer = alertMessageLocalizer;
        this.userFarmAssignmentRepository = userFarmAssignmentRepository;
        this.userRepository = userRepository;
        this.pushTokenRepository = pushTokenRepository;
        this.objectMapper = objectMapper;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onAlertCreated(AlertCreatedEvent event) {
        if (!properties.isEnabled()) {
            return;
        }
        dispatchExecutor.execute(() -> {
            try {
                doDispatch(event);
            } catch (Exception e) {
                // The dispatch must never take the caller down — log and move on.
                log.error("[push] dispatch failed for alert {}: {}",
                        event.alertId(), e.toString(), e);
            }
        });
    }

    void doDispatch(AlertCreatedEvent event) {
        // Belt-and-braces guard (the listener checks too): keeps the gate
        // testable at doDispatch level and safe for direct callers.
        if (!properties.isEnabled()) {
            return;
        }
        Alert alert = alertRepository.findById(event.alertId()).orElse(null);
        if (alert == null) {
            log.warn("[push] alert {} vanished before dispatch", event.alertId());
            return;
        }
        if (alert.getStatus() != com.smartlivestock.ranch.domain.model.AlertStatus.ACTIVE) {
            // A row that was created and auto-resolved in the same transaction
            // (e.g. a superseded aggregate) must not notify anyone.
            log.debug("[push] skipping alert {} in status {}", alert.getId(), alert.getStatus());
            return;
        }
        if (!shouldPush(alert)) {
            log.debug("[push] skipping alert {} phase {} (only JUST_LEFT/FAR push)",
                    alert.getId(), alert.getPhase());
            return;
        }
        if (isThreeLevelFenceAlert(alert) && recentlyPushed(alert)) {
            log.info("[push] merging alert {} for livestock {} — pushed within {} min",
                    alert.getId(), alert.getLivestockId(), properties.getMergeWindowMinutes());
            return;
        }
        Set<Long> userIds = userFarmAssignmentRepository
                .findByFarmIdAndStatus(event.farmId(), "ACTIVE").stream()
                .map(a -> a.getUserId())
                .collect(Collectors.toSet());
        if (userIds.isEmpty()) {
            return;
        }
        List<Long> pushableUserIds = userRepository.findAllById(userIds).stream()
                .filter(u -> Boolean.TRUE.equals(u.getPushAlertsEnabled()))
                .map(UserJpaEntity::getId)
                .toList();
        if (pushableUserIds.isEmpty()) {
            return;
        }
        List<UserPushTokenJpaEntity> tokens = pushTokenRepository
                .findByUserIdInAndPlatform(pushableUserIds, "ios").stream()
                .filter(t -> properties.getEnvironment().equalsIgnoreCase(t.getApnsEnv()))
                .toList();
        if (tokens.isEmpty()) {
            return;
        }

        String body = alertMessageLocalizer.localize(alert,
                java.util.Locale.forLanguageTag(properties.getLocale()));
        String payload = buildPayload(event.farmId(), alert, body);
        // Persist the merge marker before the (async) send so a restart or an
        // MQ redelivery cannot duplicate the same push.
        alert.setLastPushedAt(Instant.now());
        alertRepository.save(alert);
        log.info("[push] dispatching alert {} to {} device(s) (env={})",
                event.alertId(), tokens.size(), properties.getEnvironment());

        // Reaping must not run on Pushy's Netty event loop (blocking JPA IO) —
        // hand it back to the dispatch executor.
        Consumer<String> invalidTokenSink = invalidToken ->
                dispatchExecutor.execute(() ->
                        pushTokenRepository.findByToken(invalidToken)
                                .ifPresent(pushTokenRepository::delete));
        apnsPushService.sendAll(tokens, payload, invalidTokenSink);
    }

    /**
     * Three-level fence alerts only notify for JUST_LEFT / FAR; APPROACHING is
     * an in-app state. Alerts without a phase are legacy rows and push as before.
     */
    private boolean shouldPush(Alert alert) {
        String phase = alert.getPhase();
        if (phase == null || phase.isBlank()) {
            return true;
        }
        return FenceState.JUST_LEFT.name().equals(phase) || FenceState.FAR.name().equals(phase);
    }

    private boolean isThreeLevelFenceAlert(Alert alert) {
        return alert.getPhase() != null && !alert.getPhase().isBlank();
    }

    /**
     * Same-animal merge: a pushed row within the window suppresses the new
     * notification. The marker is {@code alerts.last_pushed_at}, so the decision
     * survives restarts and RocketMQ redelivery (no in-memory cache).
     */
    private boolean recentlyPushed(Alert alert) {
        if (alert.getLivestockId() == null || properties.getMergeWindowMinutes() <= 0) {
            return false;
        }
        Instant since = Instant.now().minus(Duration.ofMinutes(properties.getMergeWindowMinutes()));
        List<Alert> recent = alertRepository
                .findRecentlyPushedByLivestockId(alert.getLivestockId(), since);
        if (recent.isEmpty()) {
            return false;
        }
        if (alert.getSeverity() == com.smartlivestock.ranch.domain.model.Severity.CRITICAL) {
            // A WARNING must never swallow a CRITICAL escalation (review M4).
            return recent.stream().anyMatch(row ->
                    row.getSeverity() == com.smartlivestock.ranch.domain.model.Severity.CRITICAL);
        }
        return true;
    }

    private String buildPayload(Long farmId, Alert alert, String body) {
        try {
            Map<String, Object> aps = Map.of(
                    "alert", Map.of(
                            "title", "BoviScout",
                            "body", body == null ? "" : body),
                    "sound", "default");
            Map<String, Object> custom = new HashMap<>();
            custom.put("alertId", alert.getId());
            custom.put("farmId", farmId);
            custom.put("type", alert.getType().name());
            custom.put("severity", alert.getSeverity().name());
            custom.put("phase", alert.getPhase());
            custom.put("messageKey", alert.getMessageKey());
            Map<String, Object> root = new HashMap<>(aps);
            root.putAll(custom);
            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            // Payload build must never break dispatch — degrade to minimal alert.
            log.warn("[push] payload build failed, falling back to minimal: {}", e.toString());
            return "{\"aps\":{\"alert\":{\"title\":\"BoviScout\",\"body\":\"\"},\"sound\":\"default\"}}";
        }
    }
}
