package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.application.signal.AlertCreatedEvent;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.service.FenceStateMachine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FenceAlertLifecycleServiceTest {

    @Mock
    private AlertRepository alertRepository;
    @Mock
    private SignalRevisionService signalRevisionService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private FenceAlertLifecycleService service;
    private final AtomicLong ids = new AtomicLong(100);

    private final FenceAlertLifecycleService.AlertSpec justLeft =
            new FenceAlertLifecycleService.AlertSpec(
                    1L, 10L, 20L, 30L, FenceState.JUST_LEFT,
                    "alert.fence.zoneExit", "[\"木子1\",\"3号放牧区\"]",
                    "刚离开围栏", "OK", "HISTORICAL", "RULE");

    @BeforeEach
    void setUp() {
        service = new FenceAlertLifecycleService(
                alertRepository, signalRevisionService, eventPublisher);
        lenient().when(alertRepository.save(any(Alert.class))).thenAnswer(invocation -> {
            Alert alert = invocation.getArgument(0);
            if (alert.getId() == null) {
                alert.setId(ids.incrementAndGet());
            }
            return alert;
        });
    }

    @Test
    void createIfAbsentCreatesActiveEpisode() {
        givenActive(List.of(), List.of());

        Alert saved = service.createIfAbsent(justLeft);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getStatus()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(saved.getType()).isEqualTo(AlertType.FENCE_APPROACH);
        assertThat(saved.getSeverity()).isEqualTo(Severity.WARNING);
        assertThat(saved.getPhase()).isEqualTo(FenceState.JUST_LEFT.name());
        assertThat(saved.getMessageKey()).isEqualTo("alert.fence.zoneExit");
        verify(alertRepository).save(saved);
        verify(signalRevisionService).bumpStatus(
                eq(1L), any(), eq("ALERT"), eq(saved.getId()));
        verify(eventPublisher).publishEvent(new AlertCreatedEvent(1L, saved.getId()));
    }

    @Test
    void repeatedTriggerReturnsTheExistingEpisode() {
        Alert existing = alert(7L, FenceState.JUST_LEFT, "alert.fence.zoneExit");
        givenActive(List.of(existing), List.of());

        Alert returned = service.createIfAbsent(justLeft);

        assertThat(returned).isSameAs(existing);
        verify(alertRepository, never()).save(any(Alert.class));
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void samePhaseDifferentMessageKeyCreatesANewEpisode() {
        Alert existing = alert(7L, FenceState.JUST_LEFT, "alert.fence.siteTransfer");
        givenActive(List.of(existing), List.of());

        Alert created = service.createIfAbsent(justLeft);

        assertThat(created.getId()).isNotEqualTo(existing.getId());
        assertThat(created.getMessageKey()).isEqualTo("alert.fence.zoneExit");
        verify(alertRepository, times(1)).save(any(Alert.class));
    }

    @Test
    void farPhaseUsesBreachAndCritical() {
        givenActive(List.of(), List.of());
        FenceAlertLifecycleService.AlertSpec far = new FenceAlertLifecycleService.AlertSpec(
                1L, 10L, 20L, 30L, FenceState.FAR,
                "alert.fence.escape", "[]", "已离开", "LOW", "DEFAULT", "RULE");

        Alert saved = service.createIfAbsent(far);

        assertThat(saved.getType()).isEqualTo(AlertType.FENCE_BREACH);
        assertThat(saved.getSeverity()).isEqualTo(Severity.CRITICAL);
    }

    @Test
    void applyDecisionResolvesOldPhaseAndCreatesNewOne() {
        Alert approaching = alert(7L, FenceState.APPROACHING, "alert.fence.zoneExit");
        givenActive(List.of(approaching), List.of());
        FenceStateMachine.Decision decision = new FenceStateMachine.Decision(
                List.of(FenceState.JUST_LEFT), List.of(FenceState.APPROACHING));

        service.applyDecision(10L, 1L, 20L, 30L, decision,
                "alert.fence.zoneExit", "[]", "刚离开围栏", "OK", "HISTORICAL", "RULE");

        assertThat(approaching.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
        verify(alertRepository, times(2)).save(any(Alert.class));
        verify(eventPublisher, times(1)).publishEvent(any(AlertCreatedEvent.class));
    }

    @Test
    void resolvePhasesOnlyTouchesRequestedPhases() {
        Alert approaching = alert(7L, FenceState.APPROACHING, "alert.fence.zoneExit");
        Alert justLeftAlert = alert(8L, FenceState.JUST_LEFT, "alert.fence.zoneExit");
        givenActive(List.of(approaching, justLeftAlert), List.of());

        service.resolvePhases(10L, 20L, List.of(FenceState.APPROACHING));

        assertThat(approaching.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
        assertThat(justLeftAlert.getStatus()).isEqualTo(AlertStatus.ACTIVE);
    }

    @Test
    void resolveEpisodeMatchesExactMessageKey() {
        Alert alert = alert(7L, FenceState.JUST_LEFT, "alert.fence.zoneExit");
        givenActive(List.of(alert), List.of());

        service.resolveEpisode(10L, 20L, FenceState.JUST_LEFT, "alert.fence.other");
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.ACTIVE);

        service.resolveEpisode(10L, 20L, FenceState.JUST_LEFT, "alert.fence.zoneExit");
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
    }

    @Test
    void unknownPhaseIsIgnoredWithoutThrowing() {
        Alert unknown = alert(7L, FenceState.JUST_LEFT, "alert.fence.zoneExit");
        unknown.setPhase("BOGUS");
        givenActive(List.of(unknown), List.of());

        service.resolvePhases(10L, 20L, List.of(FenceState.JUST_LEFT));

        assertThat(unknown.getStatus()).isEqualTo(AlertStatus.ACTIVE);
    }

    @Test
    void resolveAggregatesNeverTouchesZoneRowsSharingTheEscapeKey() {
        Alert zoneFar = alert(7L, FenceState.FAR, "alert.fence.escape");
        zoneFar.setFenceId(200L);
        Alert boundaryFar = alert(8L, FenceState.FAR, "alert.fence.escape");
        boundaryFar.setFenceId(100L);
        givenActive(List.of(zoneFar, boundaryFar), List.of());

        service.resolveAggregates(10L, FenceAlertKeys.AGGREGATE, java.util.Set.of(100L),
                null, null, null);

        // H1: the zone row keeps the same base key but is not a boundary row.
        assertThat(zoneFar.getStatus()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(boundaryFar.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
    }

    @Test
    void resolveAggregatesKeepsTheMatchingBoundaryEpisode() {
        Alert boundaryFar = alert(8L, FenceState.FAR, "alert.fence.escape");
        givenActive(List.of(boundaryFar), List.of());

        service.resolveAggregates(10L, FenceAlertKeys.AGGREGATE, java.util.Set.of(20L),
                20L, FenceState.FAR, "alert.fence.escape");

        assertThat(boundaryFar.getStatus()).isEqualTo(AlertStatus.ACTIVE);
    }

    @Test
    void autoResolveForFenceStampsTheInvalidationReason() {
        Alert alert = alert(7L, FenceState.JUST_LEFT, "alert.fence.zoneExit");
        when(alertRepository.findByFenceIdAndStatus(20L, AlertStatus.ACTIVE))
                .thenReturn(List.of(alert));

        int resolved = service.autoResolveForFence(20L, "GEOMETRY_CHANGED");

        assertThat(resolved).isEqualTo(1);
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.AUTO_RESOLVED);
        assertThat(alert.getResolvedType()).isEqualTo("GEOMETRY_CHANGED");
        verify(signalRevisionService).bumpStatus(
                eq(1L), any(), eq("ALERT"), eq(7L));
    }

    private void givenActive(List<Alert> approach, List<Alert> breach) {
        lenient().when(alertRepository.findByLivestockIdAndTypeAndStatus(
                10L, AlertType.FENCE_APPROACH, AlertStatus.ACTIVE)).thenReturn(approach);
        lenient().when(alertRepository.findByLivestockIdAndTypeAndStatus(
                10L, AlertType.FENCE_BREACH, AlertStatus.ACTIVE)).thenReturn(breach);
    }

    private static Alert alert(long id, FenceState phase, String messageKey) {
        Alert alert = new Alert(1L, 10L, 20L,
                phase == FenceState.FAR ? AlertType.FENCE_BREACH : AlertType.FENCE_APPROACH,
                phase == FenceState.FAR ? Severity.CRITICAL : Severity.WARNING, "msg");
        alert.setId(id);
        alert.setPhase(phase.name());
        alert.setMessageKey(messageKey);
        return alert;
    }
}
