package com.smartlivestock.platform.messaging.push;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.identity.domain.repository.UserFarmAssignmentRepository;
import com.smartlivestock.identity.infrastructure.persistence.SpringDataUserRepository;
import com.smartlivestock.identity.infrastructure.persistence.entity.UserFarmAssignmentJpaEntity;
import com.smartlivestock.identity.infrastructure.persistence.entity.UserJpaEntity;
import com.smartlivestock.ranch.application.service.AlertMessageLocalizer;
import com.smartlivestock.ranch.application.signal.AlertCreatedEvent;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.LoggerFactory;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * #42 regression: blank APNs config (the yml placeholder defaults bind empty
 * strings) must be treated as missing — no client build attempt, no exception
 * escaping into the dispatch thread, and an honest "key configured" log value.
 * All values are dummies; no real key material anywhere.
 */
class ApnsPushServiceConfigGuardTest {

    private Logger logger;
    private ListAppender<ILoggingEvent> logWatcher;
    private PushProperties properties;
    private ApnsPushService service;

    @BeforeEach
    void setUp() {
        properties = blankProperties();
        service = new ApnsPushService(properties);

        logger = (Logger) LoggerFactory.getLogger(ApnsPushService.class);
        logWatcher = new ListAppender<>();
        logWatcher.start();
        logger.addAppender(logWatcher);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(logWatcher);
        logWatcher.stop();
    }

    /** The production shape that used to slip past the null checks: every key is a blank string. */
    private static PushProperties blankProperties() {
        PushProperties p = new PushProperties();
        p.setEnabled(true);
        p.setKeyBase64("");
        p.setKeyPath("");
        p.setKeyId("");
        p.setTeamId("");
        return p;
    }

    private static UserPushTokenJpaEntity token(String value) {
        UserPushTokenJpaEntity t = new UserPushTokenJpaEntity();
        t.setUserId(100L);
        t.setPlatform("ios");
        t.setToken(value);
        t.setApnsEnv("sandbox");
        return t;
    }

    private long formattedLogCount(String fragment) {
        return logWatcher.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .filter(m -> m.contains(fragment))
                .count();
    }

    @Test
    void blankConfigSkipsSendWithoutThrowingOrBuildingClient() {
        service.sendAll(List.of(token("dummy-token-value")), "{\"aps\":{}}", t -> { });

        List<String> messages = logWatcher.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
        // The guard ERROR names every missing item — key names only, never values.
        assertThat(messages).anyMatch(m -> m.contains("missing") && m.contains("key-id")
                && m.contains("team-id") && m.contains("key-base64") && m.contains("push disabled"));
        // The skip WARN reports the honest configured value (false).
        assertThat(messages).anyMatch(m -> m.contains("key configured: false"));
        // No client was built and nothing was sent.
        assertThat(messages).noneMatch(m -> m.contains("APNs client ready"));
    }

    @Test
    void loadSigningKeyBlankPathThrowsClearIllegalStateNotFileNotFound() throws Exception {
        // Defensive backstop behind the clientFor() guard: a blank keyPath
        // must fail with a message naming both config options.
        Method loadSigningKey = ApnsPushService.class.getDeclaredMethod("loadSigningKey");
        loadSigningKey.setAccessible(true);
        assertThatThrownBy(() -> loadSigningKey.invoke(service))
                .isInstanceOf(InvocationTargetException.class)
                .hasRootCauseInstanceOf(IllegalStateException.class)
                .hasRootCauseMessage("APNs signing key not configured: set either "
                        + "smartlivestock.push.apns.key-base64 or smartlivestock.push.apns.key-path");
    }

    @Test
    void dispatchPipelineStaysAliveWhenConfigMissing() throws Exception {
        // Real PushDispatchService -> real ApnsPushService on a blank config:
        // two back-to-back alert events must both reach the APNs layer, be
        // skipped safely there, and leave the dispatch executor alive.
        AlertRepository alertRepository = Mockito.mock(AlertRepository.class);
        AlertMessageLocalizer localizer = Mockito.mock(AlertMessageLocalizer.class);
        UserFarmAssignmentRepository assignments = Mockito.mock(UserFarmAssignmentRepository.class);
        SpringDataUserRepository users = Mockito.mock(SpringDataUserRepository.class);
        SpringDataUserPushTokenRepository tokens = Mockito.mock(SpringDataUserPushTokenRepository.class);

        Alert alert = new Alert(1L, 7L, null, AlertType.TEMPERATURE_ABNORMAL,
                Severity.WARNING, "fallback");
        alert.setId(42L);
        when(alertRepository.findById(42L)).thenReturn(Optional.of(alert));
        when(localizer.localize(any(Alert.class), any())).thenReturn("体温异常");
        UserFarmAssignmentJpaEntity assignment = new UserFarmAssignmentJpaEntity();
        assignment.setId(1L);
        assignment.setUserId(100L);
        when(assignments.findByFarmIdAndStatus(1L, "ACTIVE")).thenReturn(List.of(assignment));
        UserJpaEntity user = new UserJpaEntity();
        user.setId(100L);
        user.setPushAlertsEnabled(true);
        when(users.findAllById(any())).thenReturn(List.of(user));
        when(tokens.findByUserIdInAndPlatform(List.of(100L), "ios"))
                .thenReturn(List.of(token("dummy-token-value")));

        PushDispatchService dispatch = new PushDispatchService(properties, service,
                alertRepository, localizer, assignments, users, tokens, new ObjectMapper());

        dispatch.onAlertCreated(new AlertCreatedEvent(1L, 42L));
        dispatch.onAlertCreated(new AlertCreatedEvent(1L, 42L));

        long deadline = System.currentTimeMillis() + 5000;
        long skipped = 0;
        while ((skipped = formattedLogCount("skipping 1 sends")) < 2
                && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
        }
        // Both events traversed doDispatch -> sendAll and were skipped by the
        // guard; neither threw into the dispatch executor.
        assertThat(skipped).isEqualTo(2);
        assertThat(formattedLogCount("dispatch failed")).isZero();
    }
}
