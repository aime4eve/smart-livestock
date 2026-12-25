package com.smartlivestock.ranch.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.service.AlertMessageLocalizer;
import com.smartlivestock.ranch.application.service.AlertSuppressionService;
import com.smartlivestock.ranch.application.signal.SignalEventType;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.infrastructure.persistence.SpringDataAlertReadStatusRepository;
import com.smartlivestock.shared.cache.RedisCacheService;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Dismiss entry of the alert-count-unification spec §2.2: dismissing an
 * ACTIVE row also registers a suppression; dismissing a NEEDS_ON_SITE row is
 * the ranch confirmation — the status stays NEEDS_ON_SITE and the
 * suppression records the row id; other statuses still conflict and register
 * nothing; the summary-cache eviction and the signal revision bump are
 * unchanged.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AlertApplicationServiceDismissTest {

    private static final Long FARM_ID = 1L;
    private static final Long ALERT_ID = 11L;
    private static final Long USER_ID = 7L;
    private static final Instant AGING_AT = Instant.parse("2026-12-20T08:00:00Z");

    @Mock
    private AlertRepository alertRepository;
    @Mock
    private SpringDataAlertReadStatusRepository readStatusRepository;
    @Mock
    private AlertMessageLocalizer alertMessageLocalizer;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private IoTQueryPort ioTQueryPort;
    @Mock
    private RedisCacheService redisCacheService;
    @Mock
    private SignalRevisionService signalRevisionService;
    @Mock
    private AlertSuppressionService alertSuppressionService;

    private AlertApplicationService service;

    @BeforeEach
    void setUp() {
        service = new AlertApplicationService(alertRepository, readStatusRepository,
                alertMessageLocalizer, eventPublisher, ioTQueryPort, redisCacheService,
                new ObjectMapper(), signalRevisionService, alertSuppressionService,
                org.mockito.Mockito.mock(com.smartlivestock.ranch.application.service.AlertFenceNameResolver.class));
    }

    private Alert activeOfflineAlert() {
        Alert alert = new Alert(FARM_ID, null, null, 20L,
                AlertType.DEVICE_OFFLINE, Severity.WARNING, "device offline");
        alert.setId(ALERT_ID);
        return alert;
    }

    private Alert needsOnSiteAlert() {
        Alert alert = Alert.needsOnSite(FARM_ID, null, null, 20L,
                AlertType.DEVICE_OFFLINE, Severity.WARNING, "device offline",
                "OFFLINE_AGING", AGING_AT);
        alert.setId(ALERT_ID);
        return alert;
    }

    @Test
    @DisplayName("忽略活跃行 → DISMISSED 且登记静默")
    void dismissingActiveRowRegistersSuppression() {
        Alert alert = activeOfflineAlert();
        when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.of(alert));
        when(alertRepository.save(any(Alert.class))).thenAnswer(inv -> inv.getArgument(0));

        service.dismiss(ALERT_ID, USER_ID);

        assertThat(alert.getStatus()).isEqualTo(AlertStatus.DISMISSED);
        verify(alertSuppressionService).register(same(alert), org.mockito.ArgumentMatchers.eq(USER_ID));
    }

    @Test
    @DisplayName("忽略 NEEDS_ON_SITE 行 → 状态不变、有确认人且登记静默")
    void dismissingNeedsOnSiteRowConfirmsWithoutClosing() {
        Alert alert = needsOnSiteAlert();
        when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.of(alert));
        when(alertRepository.save(any(Alert.class))).thenAnswer(inv -> inv.getArgument(0));

        service.dismiss(ALERT_ID, USER_ID);

        // Status stays NEEDS_ON_SITE — the platform view keeps the row.
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.NEEDS_ON_SITE);
        assertThat(alert.getAcknowledgedBy()).isEqualTo(USER_ID);
        assertThat(alert.getAcknowledgedAt()).isNotNull();
        assertThat(alert.getResolvedType()).isEqualTo("OFFLINE_AGING");
        verify(alertSuppressionService).register(same(alert), org.mockito.ArgumentMatchers.eq(USER_ID));
    }

    @Test
    @DisplayName("忽略已忽略的行 → 状态冲突且不登记")
    void dismissingDismissedRowConflictsWithoutRegistration() {
        Alert alert = activeOfflineAlert();
        alert.dismiss(USER_ID);
        when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.of(alert));

        assertThatThrownBy(() -> service.dismiss(ALERT_ID, USER_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                });

        verifyNoInteractions(alertSuppressionService);
    }

    @Test
    @DisplayName("缓存驱逐与信号版本号照旧")
    void cacheEvictionAndSignalBumpStayUnchanged() {
        Alert alert = activeOfflineAlert();
        when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.of(alert));
        when(alertRepository.save(any(Alert.class))).thenAnswer(inv -> inv.getArgument(0));

        service.dismiss(ALERT_ID, USER_ID);

        verify(redisCacheService).delete("alerts:summary:" + FARM_ID + ":" + USER_ID + ":all");
        verify(signalRevisionService).bumpStatus(
                FARM_ID, SignalEventType.ALERT_CHANGED, "ALERT", ALERT_ID);
    }
}
