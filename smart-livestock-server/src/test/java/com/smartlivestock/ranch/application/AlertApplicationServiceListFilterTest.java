package com.smartlivestock.ranch.application;

import com.smartlivestock.ranch.application.service.AlertMessageLocalizer;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.infrastructure.persistence.SpringDataAlertReadStatusRepository;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.shared.cache.RedisCacheService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * REQ-LVS-002.2: listByFarmPaged forwards the new livestockId/deviceId
 * filters to the repository, unchanged behaviour when absent (null = no
 * filter, backwards compatible).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AlertApplicationServiceListFilterTest {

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
                new ObjectMapper(), signalRevisionService, alertSuppressionService,
                org.mockito.Mockito.mock(com.smartlivestock.ranch.application.service.AlertFenceNameResolver.class));
    }

    @Test
    void livestockIdFilterIsForwardedToTheRepository() {
        when(alertRepository.findPageByFilters(
                any(), any(), any(), any(), any(), any(), any(), anyBoolean(), any(), anyInt(), anyInt()))
                .thenReturn(new AlertRepository.AlertPage<>(List.of(), 0));

        service.listByFarmPaged(1L, 42L, null, null, List.of(), 7L, null, null,
                false, 1, 20);

        verify(alertRepository).findPageByFilters(eq(1L), any(), any(), any(),
                eq(7L), isNull(), isNull(), eq(false), eq(42L), eq(1), eq(20));
        assertThat(true).isTrue();
    }

    @Test
    void deviceIdFilterIsForwardedToTheRepository() {
        when(alertRepository.findPageByFilters(
                any(), any(), any(), any(), any(), any(), any(), anyBoolean(), any(), anyInt(), anyInt()))
                .thenReturn(new AlertRepository.AlertPage<>(List.of(), 0));

        service.listByFarmPaged(1L, 42L, null, null, List.of(), null, null, 9L,
                false, 1, 20);

        verify(alertRepository).findPageByFilters(eq(1L), any(), any(), any(),
                isNull(), isNull(), eq(9L), eq(false), eq(42L), eq(1), eq(20));
    }

    @Test
    void absentFiltersKeepTheLegacyBehaviour() {
        when(alertRepository.findPageByFilters(
                any(), any(), any(), any(), any(), any(), any(), anyBoolean(), any(), anyInt(), anyInt()))
                .thenReturn(new AlertRepository.AlertPage<>(List.of(), 0));

        // Old call shape: no livestock/device filters at all.
        service.listByFarmPaged(1L, 42L, null, null, List.of(), null, 3L, null,
                false, 1, 20);

        verify(alertRepository).findPageByFilters(eq(1L), any(), any(), any(),
                isNull(), eq(3L), isNull(), eq(false), eq(42L), eq(1), eq(20));
    }
}
