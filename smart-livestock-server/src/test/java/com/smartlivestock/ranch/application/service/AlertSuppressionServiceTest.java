package com.smartlivestock.ranch.application.service;

import com.smartlivestock.ranch.application.fence.FenceAlertKeys;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertSuppression;
import com.smartlivestock.ranch.domain.model.AlertSuppressionScope;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.repository.AlertSuppressionRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * AlertSuppressionService unit tests (alert-count-unification plan Task 2):
 * the fence decision matrix (repeat suppressed / escalation created /
 * regression suppressed / scene change created), the scope and scene
 * resolution on dismiss registration, the two device checks and the four
 * clear wrappers.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AlertSuppressionServiceTest {

    private static final Long FARM_ID = 1L;
    private static final Long LIVESTOCK_ID = 100L;
    private static final Long FENCE_ID = 10L;
    private static final Long DEVICE_ID = 20L;
    private static final Long USER_ID = 7L;
    private static final Instant NOW = Instant.parse("2026-12-26T00:00:00Z");

    @Mock
    private AlertSuppressionRepository suppressionRepository;
    @Mock
    private FenceRepository fenceRepository;

    private AlertSuppressionService service;

    @BeforeEach
    void setUp() {
        service = new AlertSuppressionService(suppressionRepository, fenceRepository,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    // ── helpers ──

    private Fence fenceOfType(String fenceType) {
        Fence fence = new Fence();
        fence.setId(FENCE_ID);
        fence.setFenceType(fenceType);
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.of(fence));
        return fence;
    }

    private Alert fenceAlert(String phase, String messageKey, AlertType type, Severity severity) {
        Alert alert = new Alert(FARM_ID, LIVESTOCK_ID, FENCE_ID, DEVICE_ID,
                type, severity, "msg");
        alert.setId(5L);
        if (phase != null) {
            alert.setPhase(phase);
        }
        alert.setMessageKey(messageKey);
        return alert;
    }

    private AlertSuppression suppression(String scene, int rank, Severity severity) {
        AlertSuppression s = new AlertSuppression();
        s.setFarmId(FARM_ID);
        s.setAlertType(AlertType.FENCE_APPROACH);
        s.setLivestockId(LIVESTOCK_ID);
        s.setFenceId(FENCE_ID);
        s.setScene(scene);
        s.setScopeKey("FENCE|l" + LIVESTOCK_ID + "|f" + FENCE_ID + "|s" + scene);
        s.setSuppressedPhaseRank(rank);
        s.setSuppressedSeverity(severity);
        return s;
    }

    private AlertSuppression capturedUpsert() {
        ArgumentCaptor<AlertSuppression> captor = ArgumentCaptor.forClass(AlertSuppression.class);
        verify(suppressionRepository).upsert(captor.capture());
        return captor.getValue();
    }

    // ── fence decision matrix (via the three-level entry point) ──

    @Test
    @DisplayName("判定矩阵：S 为空 → 创建")
    void emptySuppressionSetCreates() {
        when(suppressionRepository.findActiveByLivestockAndFence(LIVESTOCK_ID, FENCE_ID))
                .thenReturn(List.of());
        Fence fence = fenceOfType("sub");

        boolean suppressed = service.shouldSuppressFenceEpisode(FARM_ID, LIVESTOCK_ID,
                fence, FenceState.JUST_LEFT, FenceAlertKeys.ZONE_EXIT, Severity.WARNING);

        assertThat(suppressed).isFalse();
    }

    @Test
    @DisplayName("判定矩阵：同场景同级同严重度 → 压（重复）")
    void sameSceneSameRankSameSeveritySuppresses() {
        when(suppressionRepository.findActiveByLivestockAndFence(LIVESTOCK_ID, FENCE_ID))
                .thenReturn(List.of(suppression("ZONE", 2, Severity.WARNING)));
        Fence fence = fenceOfType("sub");

        boolean suppressed = service.shouldSuppressFenceEpisode(FARM_ID, LIVESTOCK_ID, fence,
                FenceState.JUST_LEFT, FenceAlertKeys.ZONE_EXIT, Severity.WARNING);

        assertThat(suppressed).isTrue();
    }

    @Test
    @DisplayName("判定矩阵：同场景升阶段 → 建（升级）")
    void sameSceneHigherRankCreates() {
        when(suppressionRepository.findActiveByLivestockAndFence(LIVESTOCK_ID, FENCE_ID))
                .thenReturn(List.of(suppression("ZONE", 2, Severity.WARNING)));
        Fence fence = fenceOfType("sub");

        boolean suppressed = service.shouldSuppressFenceEpisode(FARM_ID, LIVESTOCK_ID, fence,
                FenceState.FAR, FenceAlertKeys.ESCAPE, Severity.WARNING);

        assertThat(suppressed).isFalse();
    }

    @Test
    @DisplayName("判定矩阵：同场景同级升严重度 → 建（升级）")
    void sameSceneHigherSeverityCreates() {
        when(suppressionRepository.findActiveByLivestockAndFence(LIVESTOCK_ID, FENCE_ID))
                .thenReturn(List.of(suppression("ZONE", 2, Severity.WARNING)));
        Fence fence = fenceOfType("sub");

        boolean suppressed = service.shouldSuppressFenceEpisode(FARM_ID, LIVESTOCK_ID, fence,
                FenceState.JUST_LEFT, FenceAlertKeys.ZONE_EXIT, Severity.CRITICAL);

        assertThat(suppressed).isFalse();
    }

    @Test
    @DisplayName("判定矩阵：跨场景降阶段且严重度不高 → 压（回退）")
    void crossSceneLowerRankSuppresses() {
        when(suppressionRepository.findActiveByLivestockAndFence(LIVESTOCK_ID, FENCE_ID))
                .thenReturn(List.of(
                        suppression(FenceAlertKeys.BOUNDARY_APPROACH, 3, Severity.WARNING)));
        Fence fence = fenceOfType("boundary");

        boolean suppressed = service.shouldSuppressFenceEpisode(FARM_ID, LIVESTOCK_ID, fence,
                FenceState.JUST_LEFT, FenceAlertKeys.ESCAPE, Severity.WARNING);

        assertThat(suppressed).isTrue();
    }

    @Test
    @DisplayName("判定矩阵：跨场景同级 → 建（换场景）")
    void crossSceneSameRankCreates() {
        when(suppressionRepository.findActiveByLivestockAndFence(LIVESTOCK_ID, FENCE_ID))
                .thenReturn(List.of(
                        suppression(FenceAlertKeys.BOUNDARY_APPROACH, 3, Severity.WARNING)));
        Fence fence = fenceOfType("boundary");

        boolean suppressed = service.shouldSuppressFenceEpisode(FARM_ID, LIVESTOCK_ID, fence,
                FenceState.FAR, FenceAlertKeys.ESCAPE, Severity.WARNING);

        assertThat(suppressed).isFalse();
    }

    @Test
    @DisplayName("判定矩阵：跨场景降阶段但严重度更高 → 建")
    void crossSceneLowerRankHigherSeverityCreates() {
        when(suppressionRepository.findActiveByLivestockAndFence(LIVESTOCK_ID, FENCE_ID))
                .thenReturn(List.of(
                        suppression(FenceAlertKeys.BOUNDARY_APPROACH, 3, Severity.WARNING)));
        Fence fence = fenceOfType("boundary");

        boolean suppressed = service.shouldSuppressFenceEpisode(FARM_ID, LIVESTOCK_ID, fence,
                FenceState.JUST_LEFT, FenceAlertKeys.ESCAPE, Severity.CRITICAL);

        assertThat(suppressed).isFalse();
    }

    // ── registration: scope and scene resolution ──

    @Test
    @DisplayName("登记：区域行 → 场景 ZONE，等级按 phase")
    void zoneRowRegistersZoneSceneWithPhaseRank() {
        fenceOfType("sub");

        service.register(fenceAlert("JUST_LEFT", FenceAlertKeys.ZONE_EXIT,
                AlertType.FENCE_APPROACH, Severity.WARNING), USER_ID);

        AlertSuppression saved = capturedUpsert();
        assertThat(saved.getScene()).isEqualTo("ZONE");
        assertThat(saved.getScopeKey()).isEqualTo("FENCE|l" + LIVESTOCK_ID + "|f" + FENCE_ID + "|sZONE");
        assertThat(saved.getSuppressedPhaseRank()).isEqualTo(2); // JUST_LEFT
        assertThat(saved.getSuppressedSeverity()).isEqualTo(Severity.WARNING);
        assertThat(saved.getAlertType()).isEqualTo(AlertType.FENCE_APPROACH);
        assertThat(saved.getLivestockId()).isEqualTo(LIVESTOCK_ID);
        assertThat(saved.getFenceId()).isEqualTo(FENCE_ID);
        assertThat(saved.getSuppressedAlertId()).isNull();
        assertThat(saved.getSuppressedBy()).isEqualTo(USER_ID);
        assertThat(saved.getSuppressedAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("登记：边界行 → 场景为消息键基名")
    void boundaryRowRegistersBaseNameScene() {
        fenceOfType("boundary");

        service.register(fenceAlert("APPROACHING", FenceAlertKeys.BOUNDARY_APPROACH,
                AlertType.FENCE_APPROACH, Severity.WARNING), USER_ID);

        AlertSuppression saved = capturedUpsert();
        assertThat(saved.getScene()).isEqualTo(FenceAlertKeys.BOUNDARY_APPROACH);
        assertThat(saved.getSuppressedPhaseRank()).isEqualTo(1); // APPROACHING
    }

    @Test
    @DisplayName("登记：带 .rebased 后缀的消息键落到同一基名场景")
    void rebasedKeyFallsIntoSameBaseScene() {
        fenceOfType("boundary");

        service.register(fenceAlert("FAR", FenceAlertKeys.ESCAPE + ".rebased",
                AlertType.FENCE_BREACH, Severity.CRITICAL), USER_ID);

        AlertSuppression saved = capturedUpsert();
        assertThat(saved.getScene()).isEqualTo(FenceAlertKeys.ESCAPE);
        assertThat(saved.getSuppressedPhaseRank()).isEqualTo(3); // FAR
    }

    @Test
    @DisplayName("登记：旧引擎接近行（无 phase）→ 场景基名、等级 1")
    void legacyApproachRowRanksOne() {
        fenceOfType("sub");

        service.register(fenceAlert(null, "alert.fence.approach",
                AlertType.FENCE_APPROACH, Severity.WARNING), USER_ID);

        AlertSuppression saved = capturedUpsert();
        assertThat(saved.getScene()).isEqualTo("alert.fence.approach");
        assertThat(saved.getSuppressedPhaseRank()).isEqualTo(1);
    }

    @Test
    @DisplayName("登记：旧引擎越界行（无 phase）→ 场景基名、等级 3")
    void legacyBreachRowRanksThree() {
        fenceOfType("sub");

        service.register(fenceAlert(null, "alert.fence.breach",
                AlertType.FENCE_BREACH, Severity.CRITICAL), USER_ID);

        AlertSuppression saved = capturedUpsert();
        assertThat(saved.getScene()).isEqualTo("alert.fence.breach");
        assertThat(saved.getSuppressedPhaseRank()).isEqualTo(3);
    }

    @Test
    @DisplayName("登记：活跃设备行 → 设备作用域，等级 0，无 suppressedAlertId")
    void deviceRowRegistersDeviceScope() {
        Alert alert = new Alert(FARM_ID, null, null, DEVICE_ID,
                AlertType.DEVICE_OFFLINE, Severity.WARNING, "msg");
        alert.setId(6L);

        service.register(alert, USER_ID);

        AlertSuppression saved = capturedUpsert();
        assertThat(saved.getScene()).isEqualTo(AlertSuppressionScope.DEVICE_SCENE);
        assertThat(saved.getScopeKey()).isEqualTo("DEVICE_OFFLINE|d" + DEVICE_ID);
        assertThat(saved.getSuppressedPhaseRank()).isZero();
        assertThat(saved.getDeviceId()).isEqualTo(DEVICE_ID);
        assertThat(saved.getSuppressedAlertId()).isNull();
        verifyNoInteractions(fenceRepository);
    }

    @Test
    @DisplayName("登记：NEEDS_ON_SITE 行 → 待现场处理作用域并带 suppressedAlertId")
    void needsOnSiteRowRegistersNeedsOnSiteScopeWithAlertId() {
        Alert alert = Alert.needsOnSite(FARM_ID, null, null, DEVICE_ID,
                AlertType.DEVICE_OFFLINE, Severity.WARNING, "msg", "OFFLINE_AGING", NOW);
        alert.setId(6L);

        service.register(alert, USER_ID);

        AlertSuppression saved = capturedUpsert();
        assertThat(saved.getScene()).isEqualTo(AlertSuppressionScope.DEVICE_SCENE);
        assertThat(saved.getScopeKey()).isEqualTo("NEEDS_ON_SITE|d" + DEVICE_ID);
        assertThat(saved.getSuppressedAlertId()).isEqualTo(6L);
        assertThat(saved.getAlertType()).isEqualTo(AlertType.DEVICE_OFFLINE);
    }

    @Test
    @DisplayName("登记：围栏行没有围栏 id → 不登记")
    void fenceRowWithoutFenceIdIsNotRegistered() {
        Alert alert = new Alert(FARM_ID, LIVESTOCK_ID, null, null,
                AlertType.FENCE_APPROACH, Severity.WARNING, "msg");

        service.register(alert, USER_ID);

        verifyNoInteractions(suppressionRepository, fenceRepository);
    }

    @Test
    @DisplayName("登记：健康类告警 → 不登记")
    void healthAlertIsNotRegistered() {
        Alert alert = new Alert(FARM_ID, LIVESTOCK_ID, null, null,
                AlertType.TEMPERATURE_ABNORMAL, Severity.WARNING, "msg");

        service.register(alert, USER_ID);

        verifyNoInteractions(suppressionRepository, fenceRepository);
    }

    @Test
    @DisplayName("登记：查不到围栏时按消息键兜底——非聚合键视为区域")
    void missingFenceWithNonAggregateKeyFallsBackToZone() {
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.empty());

        service.register(fenceAlert("JUST_LEFT", FenceAlertKeys.ZONE_EXIT,
                AlertType.FENCE_APPROACH, Severity.WARNING), USER_ID);

        AlertSuppression saved = capturedUpsert();
        assertThat(saved.getScene()).isEqualTo("ZONE");
        assertThat(saved.getSuppressedPhaseRank()).isEqualTo(2);
    }

    @Test
    @DisplayName("登记：查不到围栏时按消息键兜底——聚合键视为边界")
    void missingFenceWithAggregateKeyFallsBackToBoundaryScene() {
        when(fenceRepository.findById(FENCE_ID)).thenReturn(Optional.empty());

        service.register(fenceAlert("FAR", FenceAlertKeys.ESCAPE,
                AlertType.FENCE_BREACH, Severity.CRITICAL), USER_ID);

        AlertSuppression saved = capturedUpsert();
        assertThat(saved.getScene()).isEqualTo(FenceAlertKeys.ESCAPE);
        assertThat(saved.getSuppressedPhaseRank()).isEqualTo(3);
    }

    @Test
    @DisplayName("登记：消息键缺失 → UNKNOWN 兜底场景，不抛异常")
    void missingMessageKeyFallsBackToUnknownScene() {
        fenceOfType("boundary");

        service.register(fenceAlert("APPROACHING", null,
                AlertType.FENCE_APPROACH, Severity.WARNING), USER_ID);

        AlertSuppression saved = capturedUpsert();
        assertThat(saved.getScene()).isEqualTo("UNKNOWN");
    }

    // ── device checks ──

    @Test
    @DisplayName("设备判定：同设备同类型存在生效静默 → 压")
    void deviceAlertSuppressedWhenScopeActive() {
        when(suppressionRepository.findActive(FARM_ID, "DEVICE_LOW_BATTERY|d" + DEVICE_ID))
                .thenReturn(Optional.of(suppression("D", 0, Severity.WARNING)));

        boolean suppressed = service.shouldSuppressDeviceAlert(FARM_ID, DEVICE_ID,
                AlertType.DEVICE_LOW_BATTERY);

        assertThat(suppressed).isTrue();
    }

    @Test
    @DisplayName("设备判定：无生效静默 → 不压")
    void deviceAlertNotSuppressedWithoutActiveScope() {
        when(suppressionRepository.findActive(FARM_ID, "DEVICE_LOW_BATTERY|d" + DEVICE_ID))
                .thenReturn(Optional.empty());

        boolean suppressed = service.shouldSuppressDeviceAlert(FARM_ID, DEVICE_ID,
                AlertType.DEVICE_LOW_BATTERY);

        assertThat(suppressed).isFalse();
    }

    @Test
    @DisplayName("离线升级判定：待现场处理作用域生效 → 压")
    void needsOnSiteSuppressedWhenScopeActive() {
        when(suppressionRepository.findActive(FARM_ID, "NEEDS_ON_SITE|d" + DEVICE_ID))
                .thenReturn(Optional.of(suppression("D", 0, Severity.WARNING)));

        boolean suppressed = service.shouldSuppressNeedsOnSite(FARM_ID, DEVICE_ID);

        assertThat(suppressed).isTrue();
    }

    @Test
    @DisplayName("离线升级判定：活跃离线静默不压待现场处理升级")
    void needsOnSiteNotSuppressedByDeviceOfflineScope() {
        when(suppressionRepository.findActive(FARM_ID, "NEEDS_ON_SITE|d" + DEVICE_ID))
                .thenReturn(Optional.empty());

        boolean suppressed = service.shouldSuppressNeedsOnSite(FARM_ID, DEVICE_ID);

        assertThat(suppressed).isFalse();
    }

    // ── clear wrappers ──

    @Test
    @DisplayName("清除：四个封装把原因与时钟时间传给仓储")
    void clearWrappersPassReasonAndClockTime() {
        service.clearFenceScopes(LIVESTOCK_ID, FENCE_ID,
                AlertSuppressionService.REASON_FENCE_BACK_TO_SAFE);
        service.clearFenceScopes(FENCE_ID, AlertSuppressionService.REASON_FENCE_CHANGED);
        service.clearLivestockFenceScopes(LIVESTOCK_ID,
                AlertSuppressionService.REASON_LIVESTOCK_SITE_CHANGED);
        service.clearDeviceScopes(DEVICE_ID, AlertType.DEVICE_OFFLINE,
                AlertSuppressionService.REASON_DEVICE_RECOVERED);

        verify(suppressionRepository).clearByLivestockAndFence(
                LIVESTOCK_ID, FENCE_ID, "FENCE_BACK_TO_SAFE", NOW);
        verify(suppressionRepository).clearByFence(FENCE_ID, "FENCE_CHANGED", NOW);
        verify(suppressionRepository).clearByLivestock(LIVESTOCK_ID, "LIVESTOCK_SITE_CHANGED", NOW);
        verify(suppressionRepository).clearByDeviceAndType(
                DEVICE_ID, AlertType.DEVICE_OFFLINE, "DEVICE_RECOVERED", NOW);
    }

    @Test
    @DisplayName("旧引擎判定：场景取基名、等级按类型")
    void legacyCheckUsesBaseSceneAndTypeRank() {
        Fence fence = fenceOfType("sub");
        when(suppressionRepository.findActiveByLivestockAndFence(LIVESTOCK_ID, FENCE_ID))
                .thenReturn(List.of(suppression("alert.fence.approach", 1, Severity.WARNING)));

        boolean repeatSuppressed = service.shouldSuppressLegacyFenceAlert(FARM_ID, LIVESTOCK_ID,
                fence, AlertType.FENCE_APPROACH, "alert.fence.approach", Severity.WARNING);
        boolean breachCreated = service.shouldSuppressLegacyFenceAlert(FARM_ID, LIVESTOCK_ID,
                fence, AlertType.FENCE_BREACH, "alert.fence.breach", Severity.CRITICAL);

        assertThat(repeatSuppressed).isTrue();
        assertThat(breachCreated).isFalse();
    }

    @Test
    @DisplayName("一致性：按某一行登记静默后，用同一行的参数做创建前判定必须判为压（区域 / 边界 / 旧引擎接近 / 旧引擎越界）")
    void registeredRowIsSuppressedByItsOwnParameters() {
        assertRoundTrip("sub", fenceAlert("JUST_LEFT", FenceAlertKeys.ZONE_EXIT,
                AlertType.FENCE_APPROACH, Severity.WARNING));
        assertRoundTrip("boundary", fenceAlert("FAR", FenceAlertKeys.ESCAPE,
                AlertType.FENCE_BREACH, Severity.CRITICAL));
        assertRoundTrip("sub", fenceAlert(null, "alert.fence.approach",
                AlertType.FENCE_APPROACH, Severity.WARNING));
        assertRoundTrip("sub", fenceAlert(null, "alert.fence.breach",
                AlertType.FENCE_BREACH, Severity.CRITICAL));
    }

    /**
     * Registration and the pre-creation check must resolve the SAME scene for
     * one row: the check then sees the registered suppression as "same scene,
     * same rank, same severity" and suppresses the repeat. The fence stub is
     * (re)set per case on purpose — a stub left over from a previous case
     * would hand the row a fence of the wrong type.
     */
    private void assertRoundTrip(String fenceType, Alert dismissed) {
        Fence fence = fenceOfType(fenceType);
        clearInvocations(suppressionRepository);
        service.register(dismissed, USER_ID);
        ArgumentCaptor<AlertSuppression> captor = ArgumentCaptor.forClass(AlertSuppression.class);
        verify(suppressionRepository).upsert(captor.capture());
        AlertSuppression registered = captor.getValue();
        when(suppressionRepository.findActiveByLivestockAndFence(LIVESTOCK_ID, FENCE_ID))
                .thenReturn(List.of(registered));

        boolean suppressed = dismissed.getPhase() == null
                ? service.shouldSuppressLegacyFenceAlert(FARM_ID, LIVESTOCK_ID, fence,
                        dismissed.getType(), dismissed.getMessageKey(), dismissed.getSeverity())
                : service.shouldSuppressFenceEpisode(FARM_ID, LIVESTOCK_ID, fence,
                        FenceState.valueOf(dismissed.getPhase()), dismissed.getMessageKey(),
                        dismissed.getSeverity());

        assertThat(suppressed)
                .as("registered scene [%s] must be looked up as the same scene", registered.getScene())
                .isTrue();
    }
}
