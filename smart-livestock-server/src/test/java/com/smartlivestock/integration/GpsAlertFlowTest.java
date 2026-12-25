package com.smartlivestock.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.domain.model.*;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.InstallationInfo;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceBreachDetector;
import com.smartlivestock.ranch.infrastructure.mq.GpsLogEventConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Integration test for the GPS -> Fence breach -> Alert flow.
 * Wires GpsLogEventConsumer with mocked repositories to verify the complete
 * cross-context event bridge without Spring context or database.
 */
@ExtendWith(MockitoExtension.class)
class GpsAlertFlowTest {

    @Mock private IoTQueryPort ioTQueryPort;
    @Mock private LivestockRepository livestockRepository;
    @Mock private FenceRepository fenceRepository;
    @Mock private AlertRepository alertRepository;

    private FenceBreachDetector fenceBreachDetector;
    private GpsLogEventConsumer consumer;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        fenceBreachDetector = new FenceBreachDetector();
        // No learned profile in this flow: every animal is judged by its species ceiling.
        var profiles = org.mockito.Mockito.mock(com.smartlivestock.ranch.application.service.MovementProfileService.class);
        org.mockito.Mockito.lenient().when(profiles.thresholdFor(any(Livestock.class)))
                .thenAnswer(inv -> ((Livestock) inv.getArgument(0)).getSpecies().normalMaxSpeedMps());
        var signalRevisionService = org.mockito.Mockito.mock(
                com.smartlivestock.ranch.application.signal.SignalRevisionService.class);
        var legacyEngine = new com.smartlivestock.ranch.application.fence.LegacyFenceAlertEngine(
                fenceRepository, alertRepository, event -> { }, signalRevisionService,
                fenceBreachDetector, objectMapper,
                org.mockito.Mockito.mock(
                        com.smartlivestock.ranch.application.service.AlertSuppressionService.class));
        consumer = new GpsLogEventConsumer(objectMapper, ioTQueryPort,
                livestockRepository,
                org.mockito.Mockito.mock(com.smartlivestock.ranch.domain.port.IdentityQueryPort.class),
                List.of(legacyEngine),
                org.mockito.Mockito.mock(com.smartlivestock.ranch.application.signal.SignalLocationProjectionService.class),
                org.mockito.Mockito.mock(com.smartlivestock.ranch.domain.repository.LivestockMovementLogRepository.class),
                profiles,
                org.mockito.Mockito.mock(com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository.class));
    }

    private String gpsMessage(Long deviceId, String lat, String lon) {
        return "{\"deviceId\":" + deviceId + ",\"latitude\":\"" + lat + "\",\"longitude\":\"" + lon + "\"}";
    }

    private Fence createSquareFence(Long farmId, Long fenceId, String name,
                                    BigDecimal minLat, BigDecimal maxLat,
                                    BigDecimal minLon, BigDecimal maxLon) {
        Fence fence = new Fence(farmId, name, List.of(
                new GpsCoordinate(minLat, minLon),
                new GpsCoordinate(maxLat, minLon),
                new GpsCoordinate(maxLat, maxLon),
                new GpsCoordinate(minLat, maxLon)
        ), "#FF0000");
        fence.setId(fenceId);
        return fence;
    }

    private Livestock createLivestock(Long id, Long farmId, String code) {
        Livestock livestock = new Livestock(farmId, code, "安格斯", "MALE", null, null);
        livestock.setId(id);
        return livestock;
    }

    /** Animal whose last credible fix (an hour ago) was at the given point. */
    private Livestock createLivestockAt(Long id, Long farmId, String code, String lat, String lon) {
        Livestock livestock = createLivestock(id, farmId, code);
        livestock.reconstitutePosition(new BigDecimal(lat), new BigDecimal(lon), Instant.now().minusSeconds(3600));
        return livestock;
    }

    private void stubInstalled(Long deviceId, Livestock livestock, Long farmId, Fence... fences) {
        InstallationInfo installInfo = new InstallationInfo(200L, deviceId, livestock.getId());
        when(ioTQueryPort.findActiveInstallation(deviceId)).thenReturn(Optional.of(installInfo));
        when(livestockRepository.findByIdForUpdate(livestock.getId())).thenReturn(Optional.of(livestock));
        when(fenceRepository.findByFarmId(farmId)).thenReturn(List.of(fences));
    }

    @Nested
    @DisplayName("GPS -> Alert 端到端流程（issue #23 退出归因口径）")
    class EndToEndFlow {

        @Test
        @DisplayName("牲畜从围栏内走到围栏外时，应创建一条该围栏的告警")
        void shouldCreateAlertWhenLivestockLeavesFence() {
            Long farmId = 1L;
            Fence fence = createSquareFence(farmId, 10L, "牧场围栏",
                    new BigDecimal("28.240"), new BigDecimal("28.250"),
                    new BigDecimal("112.845"), new BigDecimal("112.855"));
            Livestock livestock = createLivestockAt(100L, farmId, "LIV-001", "28.245", "112.850");
            stubInstalled(300L, livestock, farmId, fence);

            consumer.onMessage(gpsMessage(300L, "28.260", "112.860"));

            verify(alertRepository).save(any(Alert.class));
        }

        @Test
        @DisplayName("牲畜首个定位点在围栏外时，无退出可归因，不应创建告警")
        void shouldNotAlertOnFirstFixOutsideFence() {
            Long farmId = 1L;
            Fence fence = createSquareFence(farmId, 10L, "牧场围栏",
                    new BigDecimal("28.240"), new BigDecimal("28.250"),
                    new BigDecimal("112.845"), new BigDecimal("112.855"));
            Livestock livestock = createLivestock(100L, farmId, "LIV-001b");
            stubInstalled(300L, livestock, farmId, fence);

            consumer.onMessage(gpsMessage(300L, "28.260", "112.860"));

            verify(alertRepository, never()).save(any(Alert.class));
        }

        @Test
        @DisplayName("当牲畜在围栏内时，不应创建告警")
        void shouldNotCreateAlertWhenLivestockInsideFence() {
            Long farmId = 1L;
            Fence fence = createSquareFence(farmId, 10L, "牧场围栏",
                    new BigDecimal("28.240"), new BigDecimal("28.250"),
                    new BigDecimal("112.845"), new BigDecimal("112.855"));
            Livestock livestock = createLivestockAt(100L, farmId, "LIV-002", "28.245", "112.850");
            stubInstalled(300L, livestock, farmId, fence);

            consumer.onMessage(gpsMessage(300L, "28.245", "112.850"));

            verify(alertRepository, never()).save(any(Alert.class));
        }

        @Test
        @DisplayName("只走出围栏A时，只报A一条，不再对未经过的围栏B扇出")
        void shouldAlertOnlyForTheFenceActuallyLeft() {
            Long farmId = 1L;
            Fence fenceA = createSquareFence(farmId, 10L, "围栏A",
                    new BigDecimal("28.240"), new BigDecimal("28.245"),
                    new BigDecimal("112.845"), new BigDecimal("112.850"));
            Fence fenceB = createSquareFence(farmId, 11L, "围栏B",
                    new BigDecimal("28.246"), new BigDecimal("28.250"),
                    new BigDecimal("112.850"), new BigDecimal("112.855"));
            Livestock livestock = createLivestockAt(100L, farmId, "LIV-003", "28.242", "112.847");
            stubInstalled(300L, livestock, farmId, fenceA, fenceB);

            consumer.onMessage(gpsMessage(300L, "28.260", "112.860"));

            ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
            verify(alertRepository, times(1)).save(captor.capture());
            assertThat(captor.getValue().getFenceId()).isEqualTo(10L);
            assertThat(captor.getValue().getType()).isEqualTo(AlertType.FENCE_BREACH);
        }

        @Test
        @DisplayName("上一点同时在重叠的A、B内，走出时A、B各报一条（都是真实走出）")
        void shouldAlertForEachOverlappingFenceActuallyLeft() {
            Long farmId = 1L;
            Fence fenceA = createSquareFence(farmId, 10L, "围栏A",
                    new BigDecimal("28.240"), new BigDecimal("28.250"),
                    new BigDecimal("112.845"), new BigDecimal("112.855"));
            Fence fenceB = createSquareFence(farmId, 11L, "围栏B",
                    new BigDecimal("28.244"), new BigDecimal("28.252"),
                    new BigDecimal("112.848"), new BigDecimal("112.858"));
            Livestock livestock = createLivestockAt(100L, farmId, "LIV-003b", "28.246", "112.850");
            stubInstalled(300L, livestock, farmId, fenceA, fenceB);

            consumer.onMessage(gpsMessage(300L, "28.260", "112.860"));

            verify(alertRepository, times(2)).save(any(Alert.class));
        }

        @Test
        @DisplayName("告警应包含正确的围栏ID")
        void shouldIncludeCorrectFenceIdInAlert() {
            Long farmId = 1L;
            Fence fence = createSquareFence(farmId, 42L, "重要围栏",
                    new BigDecimal("28.240"), new BigDecimal("28.250"),
                    new BigDecimal("112.845"), new BigDecimal("112.855"));
            Livestock livestock = createLivestockAt(100L, farmId, "LIV-004", "28.245", "112.850");
            stubInstalled(300L, livestock, farmId, fence);

            consumer.onMessage(gpsMessage(300L, "28.260", "112.860"));

            ArgumentCaptor<Alert> alertCaptor = ArgumentCaptor.forClass(Alert.class);
            verify(alertRepository).save(alertCaptor.capture());
            assertThat(alertCaptor.getValue().getFenceId()).isEqualTo(42L);
        }

        @Test
        @DisplayName("已禁用的围栏不应触发告警")
        void shouldNotAlertForDisabledFence() {
            Long farmId = 1L;
            Fence fence = createSquareFence(farmId, 10L, "已禁用围栏",
                    new BigDecimal("28.240"), new BigDecimal("28.250"),
                    new BigDecimal("112.845"), new BigDecimal("112.855"));
            fence.disable();
            Livestock livestock = createLivestockAt(100L, farmId, "LIV-005", "28.245", "112.850");
            stubInstalled(300L, livestock, farmId, fence);

            consumer.onMessage(gpsMessage(300L, "28.260", "112.860"));

            verify(alertRepository, never()).save(any(Alert.class));
        }
    }

    @Nested
    @DisplayName("边界条件和缺失数据")
    class EdgeCases {

        @Test
        @DisplayName("设备无安装记录时，应静默跳过")
        void shouldSkipWhenNoActiveInstallation() {
            when(ioTQueryPort.findActiveInstallation(999L)).thenReturn(Optional.empty());

            consumer.onMessage(gpsMessage(999L, "28.260", "112.860"));

            verify(livestockRepository, never()).findByIdForUpdate(any());
            verify(alertRepository, never()).save(any());
        }

        @Test
        @DisplayName("牲畜不存在时，应静默跳过")
        void shouldSkipWhenLivestockNotFound() {
            InstallationInfo installInfo = new InstallationInfo(200L, 300L, 999L);

            when(ioTQueryPort.findActiveInstallation(300L)).thenReturn(Optional.of(installInfo));
            when(livestockRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

            assertThatNoException().isThrownBy(() ->
                    consumer.onMessage(gpsMessage(300L, "28.260", "112.860")));
            verify(fenceRepository, never()).findByFarmId(any());
            verify(alertRepository, never()).save(any());
        }

        @Test
        @DisplayName("牧场无围栏时，应静默跳过")
        void shouldSkipWhenFarmHasNoFences() {
            Long farmId = 1L;
            Livestock livestock = createLivestock(100L, farmId, "LIV-005");
            InstallationInfo installInfo = new InstallationInfo(200L, 300L, 100L);

            when(ioTQueryPort.findActiveInstallation(300L)).thenReturn(Optional.of(installInfo));
            when(livestockRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(livestock));
            when(fenceRepository.findByFarmId(farmId)).thenReturn(Collections.emptyList());

            assertThatNoException().isThrownBy(() ->
                    consumer.onMessage(gpsMessage(300L, "28.260", "112.860")));
            verify(alertRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("纯领域层 GPS->围栏检测")
    class PureDomainFlow {

        @Test
        @DisplayName("FenceBreachDetector 正确检测围栏外的点")
        void detectorShouldFindBreachedFences() {
            Fence fence = createSquareFence(1L, 10L, "测试围栏",
                    new BigDecimal("28.240"), new BigDecimal("28.250"),
                    new BigDecimal("112.845"), new BigDecimal("112.855"));

            GpsCoordinate outsidePoint = new GpsCoordinate("28.260", "112.860");
            List<Fence> breached = fenceBreachDetector.findBreachedFences(List.of(fence), outsidePoint);

            assertThat(breached).hasSize(1);
            assertThat(breached.get(0).getName()).isEqualTo("测试围栏");
        }

        @Test
        @DisplayName("FenceBreachDetector 正确确认围栏内的点")
        void detectorShouldConfirmInsideFences() {
            Fence fence = createSquareFence(1L, 10L, "测试围栏",
                    new BigDecimal("28.240"), new BigDecimal("28.250"),
                    new BigDecimal("112.845"), new BigDecimal("112.855"));

            GpsCoordinate insidePoint = new GpsCoordinate("28.245", "112.850");
            List<Fence> breached = fenceBreachDetector.findBreachedFences(List.of(fence), insidePoint);

            assertThat(breached).isEmpty();
        }
    }
}
