package com.smartlivestock.ranch.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.service.AlertMessageLocalizer;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.infrastructure.persistence.SpringDataAlertReadStatusRepository;
import com.smartlivestock.shared.cache.RedisCacheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Issue #126 farm-caliber invariants: the aging states NEEDS_ON_SITE /
 * ARCHIVED are platform-only. A farm's summary counts them neither as ACTIVE
 * nor as resolved, and a blank farm list filter keeps the V26 three-status
 * model (the aging states must never leak into a farm's alert list).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AlertApplicationServiceAgingCaliberTest {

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
    private com.smartlivestock.ranch.application.service.AlertSuppressionService alertSuppressionService;

    private AlertApplicationService service;

    @BeforeEach
    void setUp() {
        service = new AlertApplicationService(alertRepository, readStatusRepository,
                alertMessageLocalizer, eventPublisher, ioTQueryPort, redisCacheService,
                new ObjectMapper(), signalRevisionService, alertSuppressionService);
    }

    @SuppressWarnings("unchecked")
    private Collection<AlertStatus> blankFilterStatuses() {
        ArgumentCaptor<Collection<AlertStatus>> captor =
                ArgumentCaptor.forClass(Collection.class);
        verify(alertRepository).findPageByFilters(
                eq(1L), captor.capture(), any(), anyCollection(), any(), any(), any(),
                org.mockito.ArgumentMatchers.anyBoolean(), any(),
                org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt());
        return captor.getValue();
    }

    @Test
    void blankListFilterKeepsFarmModelThreeStatuses() {
        when(alertRepository.findPageByFilters(any(), any(), any(), anyCollection(),
                any(), any(), any(), org.mockito.ArgumentMatchers.anyBoolean(), any(),
                org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt()))
                .thenReturn(new AlertRepository.AlertPage<>(List.of(), 0));

        service.listByFarmPaged(1L, 42L, null, null, List.of(), null, null, null,
                false, 1, 20);

        assertThat(blankFilterStatuses()).containsExactlyInAnyOrder(
                AlertStatus.ACTIVE, AlertStatus.DISMISSED, AlertStatus.AUTO_RESOLVED);
    }

    @Test
    void summaryCountsAgingStatesAsNeitherActiveNorResolved() {
        when(alertRepository.countByFarmGrouped(eq(1L), anyCollection())).thenReturn(List.of(
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "WARNING", "DEVICE_OFFLINE", 1),
                new AlertRepository.StatusSeverityTypeCount("DISMISSED", "WARNING", "FENCE_BREACH", 2),
                new AlertRepository.StatusSeverityTypeCount("AUTO_RESOLVED", "INFO", "TEMPERATURE_ABNORMAL", 3),
                new AlertRepository.StatusSeverityTypeCount("NEEDS_ON_SITE", "WARNING", "DEVICE_OFFLINE", 4),
                new AlertRepository.StatusSeverityTypeCount("ARCHIVED", "WARNING", "DEVICE_OFFLINE", 5)));
        when(alertRepository.countActiveUnreadGroupedByType(eq(1L), eq(42L), anyCollection()))
                .thenReturn(List.of());
        when(redisCacheService.get(any())).thenReturn(null);

        var summary = service.getAlertSummary(1L, 42L, List.of());

        assertThat(summary.active().total()).isEqualTo(1);
        assertThat(summary.resolved()).isEqualTo(5); // DISMISSED 2 + AUTO_RESOLVED 3
    }
}
