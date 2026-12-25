package com.smartlivestock.ranch.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.AlertApplicationService;
import com.smartlivestock.ranch.application.dto.AlertSummaryDto.AlertSummaryResponse;
import com.smartlivestock.ranch.application.service.AlertMessageLocalizer;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.infrastructure.persistence.SpringDataAlertReadStatusRepository;
import com.smartlivestock.shared.cache.RedisCacheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the alert summary aggregation (GET /alerts/summary).
 * Verifies the reconciliation invariant: critical+warning+info ≡ active total.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AlertSummaryTest {

    @Mock
    private AlertRepository alertRepository;

    @Mock
    private SpringDataAlertReadStatusRepository readStatusRepository;

    @Mock
    private AlertMessageLocalizer alertMessageLocalizer;

    @Mock
    private IoTQueryPort ioTQueryPort;

    @Mock
    private RedisCacheService redisCacheService;
    @Mock
    private com.smartlivestock.ranch.application.signal.SignalRevisionService signalRevisionService;
    @Mock
    private com.smartlivestock.ranch.application.service.AlertSuppressionService alertSuppressionService;

    private AlertApplicationService service;

    @BeforeEach
    void setUp() {
        // Real ObjectMapper: the summary is serialized into the Redis cache
        service = new AlertApplicationService(
                alertRepository, readStatusRepository, alertMessageLocalizer,
                event -> { }, ioTQueryPort, redisCacheService, new ObjectMapper(), signalRevisionService,
                alertSuppressionService,
                org.mockito.Mockito.mock(com.smartlivestock.ranch.application.service.AlertFenceNameResolver.class));
    }

    @Test
    @DisplayName("分组计数映射正确，且 严重+警告+提示 ≡ 活跃总数")
    void summaryMapping_andReconciliation() {
        when(alertRepository.countByFarmGrouped(1L, List.of())).thenReturn(List.of(
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "CRITICAL", "FENCE_BREACH", 13),
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "WARNING", "TEMPERATURE_ABNORMAL", 1),
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "INFO", "ESTRUS", 2),
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "WARNING", "DEVICE_LOW_BATTERY", 4),
                new AlertRepository.StatusSeverityTypeCount("AUTO_RESOLVED", "CRITICAL", "FENCE_BREACH", 100),
                new AlertRepository.StatusSeverityTypeCount("DISMISSED", "WARNING", "TEMPERATURE_ABNORMAL", 23)
        ));
        when(alertRepository.countActiveUnreadGroupedByType(1L, 200L, List.of())).thenReturn(List.of(
                new AlertRepository.TypeCount("FENCE_BREACH", 2),
                new AlertRepository.TypeCount("TEMPERATURE_ABNORMAL", 1)
        ));

        AlertSummaryResponse summary = service.getAlertSummary(1L, 200L, List.of());

        assertThat(summary.active().total()).isEqualTo(20);
        assertThat(summary.active().critical()).isEqualTo(13);
        assertThat(summary.active().warning()).isEqualTo(5);
        assertThat(summary.active().info()).isEqualTo(2);
        // reconciliation invariant
        assertThat(summary.active().critical()
                + summary.active().warning()
                + summary.active().info()).isEqualTo(summary.active().total());

        assertThat(summary.active().byGroup().fence()).isEqualTo(13);
        assertThat(summary.active().byGroup().health()).isEqualTo(3);
        assertThat(summary.active().byGroup().device()).isEqualTo(4);
        assertThat(summary.active().byGroup().presence()).isZero();

        assertThat(summary.active().unread()).isEqualTo(3);
        assertThat(summary.active().byGroupUnread().fence()).isEqualTo(2);
        assertThat(summary.active().byGroupUnread().health()).isEqualTo(1);
        assertThat(summary.active().byGroupUnread().device()).isZero();
        assertThat(summary.active().byGroupUnread().presence()).isZero();

        assertThat(summary.resolved()).isEqualTo(123);
    }

    @Test
    @DisplayName("设备组覆盖 LINK_QUALITY 与 DEVICE_CLOCK_ABNORMAL，四组未读之和 ≡ 总未读")
    void deviceGroup_coversLinkQualityAndClockAbnormal() {
        when(alertRepository.countByFarmGrouped(1L, List.of())).thenReturn(List.of(
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "WARNING", "LINK_QUALITY", 1),
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "CRITICAL", "DEVICE_CLOCK_ABNORMAL", 1),
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "WARNING", "DEVICE_OFFLINE", 1),
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "CRITICAL", "FENCE_BREACH", 1)
        ));
        when(alertRepository.countActiveUnreadGroupedByType(1L, 200L, List.of())).thenReturn(List.of(
                new AlertRepository.TypeCount("LINK_QUALITY", 1),
                new AlertRepository.TypeCount("DEVICE_CLOCK_ABNORMAL", 1),
                new AlertRepository.TypeCount("DEVICE_OFFLINE", 1),
                new AlertRepository.TypeCount("FENCE_BREACH", 1)
        ));

        AlertSummaryResponse summary = service.getAlertSummary(1L, 200L, List.of());

        assertThat(summary.active().byGroup().device()).isEqualTo(3);
        assertThat(summary.active().byGroupUnread().device()).isEqualTo(3);
        assertThat(summary.active().unread()).isEqualTo(4);
        // The ranch alert-tab badge sums byGroupUnread; it must now equal the
        // farm-wide unread total for every AlertType (all types are grouped).
        var unread = summary.active().byGroupUnread();
        assertThat(unread.fence() + unread.health() + unread.device() + unread.presence())
                .isEqualTo(summary.active().unread());
        var active = summary.active().byGroup();
        assertThat(active.fence() + active.health() + active.device() + active.presence())
                .isEqualTo(summary.active().total());
    }

    @Test
    @DisplayName("枚举守卫：AlertType.values() 每个类型都必须归入四组之一")
    void everyAlertTypeBelongsToAGroup() {
        List<AlertRepository.StatusSeverityTypeCount> activeRows = new java.util.ArrayList<>();
        List<AlertRepository.TypeCount> unreadRows = new java.util.ArrayList<>();
        for (AlertType type : AlertType.values()) {
            activeRows.add(new AlertRepository.StatusSeverityTypeCount(
                    "ACTIVE", "WARNING", type.name(), 1));
            unreadRows.add(new AlertRepository.TypeCount(type.name(), 1));
        }
        when(alertRepository.countByFarmGrouped(1L, List.of())).thenReturn(activeRows);
        when(alertRepository.countActiveUnreadGroupedByType(1L, 200L, List.of()))
                .thenReturn(unreadRows);

        AlertSummaryResponse summary = service.getAlertSummary(1L, 200L, List.of());

        int expected = AlertType.values().length;
        var active = summary.active().byGroup();
        var unread = summary.active().byGroupUnread();
        assertThat(summary.active().total()).isEqualTo(expected);
        assertThat(active.fence() + active.health() + active.device() + active.presence())
                .as("a new AlertType was added without a summary group")
                .isEqualTo(expected);
        assertThat(summary.active().unread()).isEqualTo(expected);
        assertThat(unread.fence() + unread.health() + unread.device() + unread.presence())
                .as("a new AlertType was added without a summary group")
                .isEqualTo(expected);
    }

    @Test
    @DisplayName("空牧场：全 0 且加总恒等式成立")
    void emptyFarm_allZero() {
        when(alertRepository.countByFarmGrouped(1L, List.of())).thenReturn(List.of());
        when(alertRepository.countActiveUnreadGroupedByType(1L, 200L, List.of())).thenReturn(List.of());
        when(alertRepository.countCurrentGrouped(1L, List.of())).thenReturn(List.of());
        when(alertRepository.countNeedsOnSiteUnreadGroupedByType(1L, 200L, List.of())).thenReturn(List.of());

        AlertSummaryResponse summary = service.getAlertSummary(1L, 200L, List.of());

        assertThat(summary.active().total()).isZero();
        assertThat(summary.active().unread()).isZero();
        assertThat(summary.resolved()).isZero();
        assertThat(summary.active().critical()
                + summary.active().warning()
                + summary.active().info()).isZero();
        assertThat(summary.needsOnSite()).isZero();
        assertThat(summary.needsOnSiteUnread()).isZero();
        assertThat(summary.needsOnSiteByGroup()).isEqualTo(
                com.smartlivestock.ranch.application.dto.AlertSummaryDto.TypeGroupCounts.zero());
        assertThat(summary.fenceBreakdown()).isEqualTo(
                com.smartlivestock.ranch.application.dto.AlertSummaryDto.FenceBreakdown.zero());
        assertThat(summary.healthBreakdown()).isEqualTo(
                com.smartlivestock.ranch.application.dto.AlertSummaryDto.HealthBreakdown.zero());
        assertThat(summary.deviceBreakdown()).isEqualTo(
                com.smartlivestock.ranch.application.dto.AlertSummaryDto.DeviceBreakdown.zero());
    }

    @Test
    @DisplayName("当前告警口径：NEEDS_ON_SITE 计入、拆解按 phase/类型映射、恒等式成立")
    void currentCaliber_needsOnSiteCountedAndBreakdownsReconcile() {
        // ACTIVE + resolved rows as seen by the legacy (status,severity,type) query.
        when(alertRepository.countByFarmGrouped(1L, List.of())).thenReturn(List.of(
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "CRITICAL", "FENCE_APPROACH", 2),
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "WARNING", "FENCE_APPROACH", 1),
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "WARNING", "FENCE_BREACH", 3),
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "INFO", "ZONE_APPROACH", 1),
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "WARNING", "TEMPERATURE_ABNORMAL", 1),
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "INFO", "ESTRUS", 2),
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "WARNING", "DEVICE_LOW_BATTERY", 4),
                new AlertRepository.StatusSeverityTypeCount("ACTIVE", "CRITICAL", "DEVICE_OFFLINE", 5),
                new AlertRepository.StatusSeverityTypeCount("DISMISSED", "WARNING", "TEMPERATURE_ABNORMAL", 23),
                new AlertRepository.StatusSeverityTypeCount("AUTO_RESOLVED", "CRITICAL", "FENCE_BREACH", 100)
        ));
        when(alertRepository.countActiveUnreadGroupedByType(1L, 200L, List.of())).thenReturn(List.of(
                new AlertRepository.TypeCount("FENCE_BREACH", 2),
                new AlertRepository.TypeCount("TEMPERATURE_ABNORMAL", 1)
        ));
        // Current-caliber rows (ACTIVE + NEEDS_ON_SITE, suppressed excluded —
        // the NOT EXISTS filter lives in the query and is proven by the
        // persistence integration test, so the mock simply omits the
        // suppressed NEEDS_ON_SITE row).
        when(alertRepository.countCurrentGrouped(1L, List.of())).thenReturn(List.of(
                new AlertRepository.StatusTypePhaseCount("ACTIVE", "FENCE_APPROACH", "APPROACHING", 2),
                new AlertRepository.StatusTypePhaseCount("ACTIVE", "FENCE_APPROACH", "FAR", 1),
                // legacy-engine rows: phase null, mapped by type
                new AlertRepository.StatusTypePhaseCount("ACTIVE", "FENCE_BREACH", null, 3),
                new AlertRepository.StatusTypePhaseCount("ACTIVE", "ZONE_APPROACH", null, 1),
                new AlertRepository.StatusTypePhaseCount("ACTIVE", "TEMPERATURE_ABNORMAL", null, 1),
                new AlertRepository.StatusTypePhaseCount("ACTIVE", "ESTRUS", null, 2),
                new AlertRepository.StatusTypePhaseCount("ACTIVE", "DEVICE_LOW_BATTERY", null, 4),
                new AlertRepository.StatusTypePhaseCount("ACTIVE", "DEVICE_OFFLINE", null, 5),
                new AlertRepository.StatusTypePhaseCount("NEEDS_ON_SITE", "DEVICE_OFFLINE", null, 2)
        ));
        when(alertRepository.countNeedsOnSiteUnreadGroupedByType(1L, 200L, List.of())).thenReturn(List.of(
                new AlertRepository.TypeCount("DEVICE_OFFLINE", 1)
        ));

        AlertSummaryResponse summary = service.getAlertSummary(1L, 200L, List.of());

        // NEEDS_ON_SITE counts into the current caliber (and only there).
        assertThat(summary.needsOnSite()).isEqualTo(2);
        assertThat(summary.needsOnSiteByGroup().device()).isEqualTo(2);
        assertThat(summary.needsOnSiteByGroup().fence()).isZero();
        assertThat(summary.needsOnSiteByGroup().health()).isZero();
        assertThat(summary.needsOnSiteByGroup().presence()).isZero();
        assertThat(summary.needsOnSiteUnread()).isEqualTo(1);
        // unread two-part sum (alert-center caliber)
        assertThat(summary.active().unread() + summary.needsOnSiteUnread()).isEqualTo(4);
        // legacy active/resolved fields unchanged
        assertThat(summary.active().total()).isEqualTo(19);
        assertThat(summary.resolved()).isEqualTo(123);

        // Fence breakdown: 2 APPROACHING + 1 legacy ZONE_APPROACH = 3 near;
        // 1 FAR phase + 3 legacy FENCE_BREACH = 4 far.
        assertThat(summary.fenceBreakdown().approaching()).isEqualTo(3);
        assertThat(summary.fenceBreakdown().justLeft()).isZero();
        assertThat(summary.fenceBreakdown().far()).isEqualTo(4);
        assertThat(summary.healthBreakdown().fever()).isEqualTo(1);
        assertThat(summary.healthBreakdown().digestive()).isZero();
        assertThat(summary.healthBreakdown().estrus()).isEqualTo(2);
        assertThat(summary.healthBreakdown().epidemic()).isZero();
        assertThat(summary.healthBreakdown().ai()).isZero();
        assertThat(summary.healthBreakdown().calving()).isZero();
        assertThat(summary.deviceBreakdown().offline()).isEqualTo(7); // 5 ACTIVE + 2 NEEDS_ON_SITE
        assertThat(summary.deviceBreakdown().lowBattery()).isEqualTo(4);
        assertThat(summary.deviceBreakdown().tamper()).isZero();
        assertThat(summary.deviceBreakdown().clockAbnormal()).isZero();
        assertThat(summary.deviceBreakdown().linkQuality()).isZero();
        assertThat(summary.deviceBreakdown().needsOnSite()).isEqualTo(2); // subset of offline

        // Identities: breakdown sums ≡ current group counts (active.byGroup + needsOnSiteByGroup).
        var fenceNow = summary.active().byGroup().fence() + summary.needsOnSiteByGroup().fence();
        assertThat(summary.fenceBreakdown().approaching()
                + summary.fenceBreakdown().justLeft()
                + summary.fenceBreakdown().far()).isEqualTo(fenceNow);
        var healthNow = summary.active().byGroup().health() + summary.needsOnSiteByGroup().health();
        assertThat(summary.healthBreakdown().fever() + summary.healthBreakdown().digestive()
                + summary.healthBreakdown().estrus() + summary.healthBreakdown().epidemic()
                + summary.healthBreakdown().ai() + summary.healthBreakdown().calving()).isEqualTo(healthNow);
        var deviceNow = summary.active().byGroup().device() + summary.needsOnSiteByGroup().device();
        assertThat(summary.deviceBreakdown().offline() + summary.deviceBreakdown().lowBattery()
                + summary.deviceBreakdown().tamper() + summary.deviceBreakdown().clockAbnormal()
                + summary.deviceBreakdown().linkQuality()).isEqualTo(deviceNow);
    }

    @Test
    @DisplayName("响应 JSON 锁定：新增字段名一字不差地出现在序列化输出里")
    void serializedJsonCarriesTheExactNewFieldNames() throws Exception {
        when(alertRepository.countByFarmGrouped(1L, List.of())).thenReturn(List.of());
        when(alertRepository.countActiveUnreadGroupedByType(1L, 200L, List.of())).thenReturn(List.of());
        when(alertRepository.countCurrentGrouped(1L, List.of())).thenReturn(List.of(
                new AlertRepository.StatusTypePhaseCount("ACTIVE", "FENCE_APPROACH", "JUST_LEFT", 1)
        ));
        when(alertRepository.countNeedsOnSiteUnreadGroupedByType(1L, 200L, List.of())).thenReturn(List.of());

        AlertSummaryResponse summary = service.getAlertSummary(1L, 200L, List.of());

        String json = new ObjectMapper().writeValueAsString(summary);
        assertThat(json).contains("\"needsOnSite\":");
        assertThat(json).contains("\"needsOnSiteByGroup\":");
        assertThat(json).contains("\"needsOnSiteUnread\":");
        assertThat(json).contains("\"fenceBreakdown\":");
        assertThat(json).contains("\"justLeft\":1");
        assertThat(json).contains("\"healthBreakdown\":");
        assertThat(json).contains("\"lowBattery\":");
        assertThat(json).contains("\"deviceBreakdown\":");
        assertThat(json).contains("\"clockAbnormal\":");
        assertThat(json).contains("\"linkQuality\":");
    }

    @Test
    @DisplayName("旧缓存 JSON（不含新字段）可反序列化：内嵌对象非 null、数值为 0")
    void legacyCacheJson_deserializesWithZeroedNewFields() throws Exception {
        // Pre-expansion cache payload: only the legacy active/resolved shape.
        String legacyJson = "{\"active\":{\"total\":3,\"unread\":1,\"critical\":1,\"warning\":1,\"info\":1,"
                + "\"byGroup\":{\"fence\":2,\"health\":1,\"device\":0,\"presence\":0},"
                + "\"byGroupUnread\":{\"fence\":1,\"health\":0,\"device\":0,\"presence\":0}},"
                + "\"resolved\":7}";
        AlertSummaryResponse response = new ObjectMapper().readValue(legacyJson, AlertSummaryResponse.class);

        assertThat(response.active().total()).isEqualTo(3);
        assertThat(response.resolved()).isEqualTo(7);
        // Missing primitives deserialize as 0 …
        assertThat(response.needsOnSite()).isZero();
        assertThat(response.needsOnSiteUnread()).isZero();
        // … and missing embedded objects must never surface as null.
        assertThat(response.needsOnSiteByGroup()).isNotNull();
        assertThat(response.needsOnSiteByGroup().fence()).isZero();
        assertThat(response.fenceBreakdown()).isNotNull();
        assertThat(response.fenceBreakdown().approaching()).isZero();
        assertThat(response.healthBreakdown()).isNotNull();
        assertThat(response.healthBreakdown().fever()).isZero();
        assertThat(response.deviceBreakdown()).isNotNull();
        assertThat(response.deviceBreakdown().offline()).isZero();
        assertThat(response.deviceBreakdown().needsOnSite()).isZero();
    }

    @Test
    @DisplayName("结果写入 10s 缓存")
    void cachesResult() {
        when(alertRepository.countByFarmGrouped(1L, List.of())).thenReturn(List.of());
        when(alertRepository.countActiveUnreadGroupedByType(1L, 200L, List.of())).thenReturn(List.of());

        service.getAlertSummary(1L, 200L, List.of());

        verify(redisCacheService).set(
                eq("alerts:summary:1:200:all"), anyString(), eq(java.time.Duration.ofSeconds(10)));
    }

    @Test
    @DisplayName("markRead 后失效该用户的 summary 缓存")
    void markRead_evictsSummaryCache() {
        com.smartlivestock.ranch.domain.model.Alert alert =
                new com.smartlivestock.ranch.domain.model.Alert(
                        1L, 100L, 10L, AlertType.FENCE_BREACH, Severity.WARNING, "test");
        alert.setId(1L);
        when(alertRepository.findById(1L)).thenReturn(java.util.Optional.of(alert));

        service.markRead(1L, 200L);

        verify(redisCacheService).delete("alerts:summary:1:200:all");
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.ACTIVE); // unchanged by read
    }
}
