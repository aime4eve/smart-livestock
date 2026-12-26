package com.smartlivestock.ranch.application.service;

import com.smartlivestock.health.application.dto.HealthDtos.EpisodeBoard;
import com.smartlivestock.health.application.dto.HealthDtos.EpisodeRow;
import com.smartlivestock.health.application.service.HealthEpisodeService;
import com.smartlivestock.ranch.application.dto.AlertWorkbenchDto.WorkbenchItem;
import com.smartlivestock.ranch.application.dto.AlertWorkbenchDto.WorkbenchResponse;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.AlertSuppressionRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.infrastructure.persistence.SpringDataAlertReadStatusRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertWorkbenchServiceTest {

    @Mock private AlertRepository alertRepository;
    @Mock private AlertSuppressionRepository suppressionRepository;
    @Mock private LivestockRepository livestockRepository;
    @Mock private FenceRepository fenceRepository;
    @Mock private SpringDataAlertReadStatusRepository readStatusRepository;
    @Mock private IoTQueryPort ioTQueryPort;
    @Mock private HealthEpisodeService healthEpisodeService;

    private AlertWorkbenchService service() {
        return new AlertWorkbenchService(alertRepository, suppressionRepository,
                livestockRepository, fenceRepository,
                readStatusRepository, ioTQueryPort, new AlertMessageLocalizer(null, null) {
            @Override
            public String localize(com.smartlivestock.ranch.domain.model.Alert alert) {
                return alert.getMessage();
            }
        }, healthEpisodeService);
    }

    private Alert alert(Long id, AlertType type, Severity severity, String status,
                        Long livestockId, Long fenceId, Long deviceId) {
        Alert alert = new Alert(1L, livestockId, fenceId, deviceId, type, severity, "seed message " + id);
        alert.setId(id);
        alert.setStatus(AlertStatus.valueOf(status));
        alert.setCreatedAt(Instant.parse("2026-09-25T01:00:00Z"));
        return alert;
    }

    private Livestock livestock(Long id) {
        Livestock livestock = new Livestock();
        livestock.setId(id);
        livestock.setLivestockCode("SL-" + id);
        livestock.setBreed("Angus");
        return livestock;
    }

    private Fence fence(Long id) {
        Fence fence = new Fence();
        fence.setId(id);
        fence.setName("North");
        return fence;
    }

    private EpisodeBoard emptyBoard() {
        return new EpisodeBoard("fever", 2, 0, 0, true, 0,
                List.of(), List.of(), List.of());
    }

    private EpisodeRow watchRow(Long livestockId) {
        return new EpisodeRow(livestockId, "SL-" + livestockId, "normal", 40.0, 38.5,
                3.0, "up", 0.45, "watch", "temp_spike",
                Instant.parse("2026-09-25T01:00:00Z"), 0, null, false);
    }

    private void stubCommonLookups(List<Livestock> livestock, List<Fence> fences,
                                   Map<Long, String> deviceCodes) {
        when(livestockRepository.findByFarmId(1L)).thenReturn(livestock);
        when(fenceRepository.findByFarmId(1L)).thenReturn(fences);
        when(ioTQueryPort.findDeviceCodesByIds(any())).thenReturn(deviceCodes);
        when(healthEpisodeService.board(anyLong(), any(), any())).thenReturn(emptyBoard());
    }

    private long bucketTotal(WorkbenchResponse response, String key) {
        return response.summary().buckets().stream()
                .filter(bucket -> bucket.key().equals(key))
                .findFirst().orElseThrow().total();
    }

    private long assetTotal(WorkbenchResponse response, String kind) {
        return response.summary().assets().stream()
                .filter(asset -> asset.key().equals(kind))
                .findFirst().orElseThrow().total();
    }

    private long assetUnread(WorkbenchResponse response, String kind) {
        return response.summary().assets().stream()
                .filter(asset -> asset.key().equals(kind))
                .findFirst().orElseThrow().unread();
    }

    private List<String> kindAndId(WorkbenchResponse response) {
        return response.items().stream()
                .map(item -> item.asset().kind() + ":" + item.asset().id())
                .toList();
    }

    @Test
    void criticalFenceBreachIsImmediateAndLivestockAnchored() {
        // REQ-LVS-002.1: the dual-id breach (livestock 7 out of fence 3)
        // anchors to the livestock row; the fence scope still matches it
        // because the group carries a fence-type alert (see
        // fenceScopeIncludesGroupsAnchoredToTheLivestock).
        Alert alert = alert(10L, AlertType.FENCE_BREACH, Severity.CRITICAL,
                "ACTIVE", 7L, 3L, null);
        alert.setPhase("FAR");
        alert.setConfidence("LOW");
        alert.setQualitySource("DEFAULT");
        alert.setMessageKey("alert.fence.escape");
        alert.setMessageArgs("[\"SL-7\",\"North\",\"28.1\",\"112.1\",120.0]");
        when(alertRepository.findByFarmId(1L)).thenReturn(List.of(alert));
        stubCommonLookups(List.of(livestock(7L)), List.of(fence(3L)), Map.of());

        WorkbenchResponse response = service().workbench(1L, 9L, "all",
                List.of("all"), null, null, 1, 50);

        assertThat(response.total()).isEqualTo(1);
        assertThat(response.items().get(0).bucket()).isEqualTo("immediate");
        assertThat(response.items().get(0).status()).isEqualTo("ACTIVE");
        assertThat(response.items().get(0).asset().kind()).isEqualTo("livestock");
        assertThat(response.items().get(0).asset().id()).isEqualTo("7");
        var reason = response.items().get(0).reasons().get(0);
        assertThat(reason.phase()).isEqualTo("FAR");
        assertThat(reason.confidence()).isEqualTo("LOW");
        assertThat(reason.qualitySource()).isEqualTo("DEFAULT");
        assertThat(reason.signedDistanceM()).isEqualTo(120.0);
        assertThat(reason.messageKey()).isEqualTo("alert.fence.escape");
        assertThat(bucketTotal(response, "immediate")).isEqualTo(1);
    }

    @Test
    void lowBatteryIsFieldAndDeviceAnchored() {
        Alert alert = alert(11L, AlertType.DEVICE_LOW_BATTERY, Severity.WARNING,
                "ACTIVE", null, null, 21L);
        when(alertRepository.findByFarmId(1L)).thenReturn(List.of(alert));
        stubCommonLookups(List.of(), List.of(), Map.of(21L, "CAP-21"));

        WorkbenchResponse response = service().workbench(1L, 9L, "all",
                List.of("device"), null, null, 1, 50);

        assertThat(response.total()).isEqualTo(1);
        assertThat(response.items().get(0).bucket()).isEqualTo("field");
        assertThat(response.items().get(0).status()).isEqualTo("ACTIVE");
        assertThat(response.items().get(0).asset().kind()).isEqualTo("device");
        assertThat(response.items().get(0).asset().name()).isEqualTo("CAP-21");
    }

    @Test
    void aiWatchWithoutTicketIsObserve() {
        EpisodeRow row = watchRow(7L);
        EpisodeBoard board = new EpisodeBoard("fever", 2, 0, 0, true, 0,
                List.of(), List.of(), List.of(row));
        when(alertRepository.findByFarmId(1L)).thenReturn(List.of());
        when(livestockRepository.findByFarmId(1L)).thenReturn(List.of(livestock(7L)));
        when(fenceRepository.findByFarmId(1L)).thenReturn(List.of());
        when(ioTQueryPort.findDeviceCodesByIds(any())).thenReturn(Map.of());
        when(healthEpisodeService.board(anyLong(), any(), any())).thenReturn(board);

        WorkbenchResponse response = service().workbench(1L, 9L, "all",
                List.of("livestock"), null, null, 1, 50);

        assertThat(response.total()).isEqualTo(1);
        WorkbenchItem item = response.items().get(0);
        assertThat(item.bucket()).isEqualTo("observe");
        assertThat(item.status()).isNull();
        assertThat(item.reasons()).isEmpty();
        assertThat(item.ai().band()).isEqualTo("watch");
    }

    @Test
    void needsOnSiteJoinsTheFieldBucketAsACurrentRow() {
        // Farm caliber (spec §2.1 / §3.2): NEEDS_ON_SITE is an on-site to-do —
        // it buckets into "field" with a NEEDS_ON_SITE status and keeps the
        // read/dismiss actions, even though aging rows carry a resolvedAt.
        Alert alert = alert(30L, AlertType.DEVICE_OFFLINE, Severity.WARNING,
                "NEEDS_ON_SITE", null, null, 21L);
        alert.setResolvedType("OFFLINE_AGING");
        alert.setResolvedAt(Instant.now());
        when(alertRepository.findByFarmId(1L)).thenReturn(List.of(alert));
        stubCommonLookups(List.of(), List.of(), Map.of(21L, "CAP-21"));

        WorkbenchResponse response = service().workbench(1L, 9L, "all",
                List.of("all"), null, null, 1, 50);

        assertThat(response.total()).isEqualTo(1);
        WorkbenchItem item = response.items().get(0);
        assertThat(item.bucket()).isEqualTo("field");
        assertThat(item.status()).isEqualTo("NEEDS_ON_SITE");
        assertThat(item.actions()).contains("MARK_READ", "DISMISS");
        assertThat(bucketTotal(response, "field")).isEqualTo(1);
        assertThat(bucketTotal(response, "resolved")).isZero();
    }

    @Test
    void needsOnSiteIsNeverHandledTodayEvenWhenResolvedAtIsOld() {
        // Regression: the old filter put any non-ACTIVE row with a resolvedAt
        // into "handled today", so aged NEEDS_ON_SITE rows vanished from the
        // ranch view on the day they aged (spec §1.3).
        Alert alert = alert(31L, AlertType.DEVICE_OFFLINE, Severity.WARNING,
                "NEEDS_ON_SITE", null, null, 21L);
        alert.setResolvedType("OFFLINE_AGING");
        alert.setResolvedAt(Instant.parse("2026-09-20T00:00:00Z"));
        when(alertRepository.findByFarmId(1L)).thenReturn(List.of(alert));
        stubCommonLookups(List.of(), List.of(), Map.of(21L, "CAP-21"));

        WorkbenchResponse currentView = service().workbench(1L, 9L, "field",
                List.of("all"), null, null, 1, 50);
        WorkbenchResponse handledView = service().workbench(1L, 9L, "resolved",
                List.of("all"), null, null, 1, 50);

        assertThat(currentView.total()).isEqualTo(1);
        assertThat(handledView.total()).isZero();
    }

    @Test
    void suppressedNeedsOnSiteIsHiddenFromTheFarmWorkbench() {
        // Ranch-side exclusion (spec §2.2): the suppressed NEEDS_ON_SITE row
        // disappears for the farm; the platform device-alert view keeps it.
        Alert alert = alert(32L, AlertType.DEVICE_OFFLINE, Severity.WARNING,
                "NEEDS_ON_SITE", null, null, 21L);
        alert.setResolvedType("OFFLINE_AGING");
        alert.setResolvedAt(Instant.now());
        when(alertRepository.findByFarmId(1L)).thenReturn(List.of(alert));
        when(suppressionRepository.findActiveSuppressedAlertIds(1L)).thenReturn(Set.of(32L));
        stubCommonLookups(List.of(), List.of(), Map.of(21L, "CAP-21"));

        WorkbenchResponse response = service().workbench(1L, 9L, "all",
                List.of("all"), null, null, 1, 50);

        assertThat(response.total()).isZero();
        assertThat(response.items()).isEmpty();
    }

    @Test
    void mixedActiveAndNeedsOnSiteGroupCarriesTheNeedsOnSiteStatus() {
        // Same device holding an ACTIVE and a NEEDS_ON_SITE alert: one
        // current row; the pending-on-site status wins the display.
        Alert active = alert(33L, AlertType.DEVICE_LOW_BATTERY, Severity.WARNING,
                "ACTIVE", null, null, 21L);
        Alert aged = alert(34L, AlertType.DEVICE_OFFLINE, Severity.WARNING,
                "NEEDS_ON_SITE", null, null, 21L);
        aged.setResolvedType("OFFLINE_AGING");
        aged.setResolvedAt(Instant.now());
        when(alertRepository.findByFarmId(1L)).thenReturn(List.of(active, aged));
        stubCommonLookups(List.of(), List.of(), Map.of(21L, "CAP-21"));

        WorkbenchResponse response = service().workbench(1L, 9L, "all",
                List.of("all"), null, null, 1, 50);

        assertThat(response.total()).isEqualTo(1);
        WorkbenchItem item = response.items().get(0);
        assertThat(item.bucket()).isEqualTo("field");
        assertThat(item.status()).isEqualTo("NEEDS_ON_SITE");
        assertThat(item.reasons()).hasSize(2);
    }

    @Test
    void dismissedAndArchivedTodayStillCountAsHandled() {
        // The explicit handled set: DISMISSED / AUTO_RESOLVED / ARCHIVED with
        // today's resolvedAt stay in the "resolved" bucket.
        Alert dismissed = alert(40L, AlertType.DEVICE_LOW_BATTERY, Severity.WARNING,
                "DISMISSED", null, null, 21L);
        dismissed.setResolvedType("MANUAL_DISMISS");
        dismissed.setResolvedAt(Instant.now());
        Alert archived = alert(41L, AlertType.DEVICE_OFFLINE, Severity.WARNING,
                "ARCHIVED", null, null, 22L);
        archived.setResolvedType("OFFLINE_ARCHIVE");
        archived.setResolvedAt(Instant.now());
        when(alertRepository.findByFarmId(1L)).thenReturn(List.of(dismissed, archived));
        stubCommonLookups(List.of(), List.of(), Map.of(21L, "CAP-21", 22L, "CAP-22"));

        WorkbenchResponse response = service().workbench(1L, 9L, "all",
                List.of("all"), null, null, 1, 50);

        assertThat(response.total()).isEqualTo(2);
        assertThat(response.items()).allSatisfy(item -> {
            assertThat(item.bucket()).isEqualTo("resolved");
            assertThat(item.actions()).noneMatch(action ->
                    action.equals("MARK_READ") || action.equals("DISMISS"));
        });
        assertThat(bucketTotal(response, "resolved")).isEqualTo(2);
        assertThat(response.items().stream().map(WorkbenchItem::status))
                .containsExactlyInAnyOrder("DISMISSED", "ARCHIVED");
    }

    @Test
    void typesFilterKeepsOnlyGroupsWithAMatchingAlert() {
        // Spec §6 workbench / #34 exit entry: filter by the two presence
        // types; groups without a matching alert drop out, the summary does
        // not change.
        Alert exit = alert(50L, AlertType.RETURN_HOME, Severity.INFO,
                "ACTIVE", 7L, null, null);
        Alert outlier = alert(52L, AlertType.OUTLIER, Severity.INFO,
                "ACTIVE", 9L, null, null);
        Alert health = alert(51L, AlertType.TEMPERATURE_ABNORMAL, Severity.WARNING,
                "ACTIVE", 8L, null, null);
        when(alertRepository.findByFarmId(1L)).thenReturn(List.of(exit, outlier, health));
        stubCommonLookups(List.of(livestock(7L), livestock(8L), livestock(9L)), List.of(), Map.of());

        WorkbenchResponse filtered = service().workbench(1L, 9L, "all",
                List.of("all"), null, Set.of("RETURN_HOME"), 1, 50);
        WorkbenchResponse exitOnly = service().workbench(1L, 9L, "all",
                List.of("all"), null, Set.of("OUTLIER"), 1, 50);
        WorkbenchResponse unfiltered = service().workbench(1L, 9L, "all",
                List.of("all"), null, null, 1, 50);

        assertThat(filtered.total()).isEqualTo(1);
        assertThat(filtered.items().get(0).asset().id()).isEqualTo("7");
        // Both presence types resolve: OUTLIER anchors to its own row. The
        // service matches exact enum names; case normalisation is the
        // controller's job (parseTypes upper-cases before filtering).
        assertThat(exitOnly.total()).isEqualTo(1);
        assertThat(exitOnly.items().get(0).asset().id()).isEqualTo("9");
        // No types param = unchanged behaviour.
        assertThat(unfiltered.total()).isEqualTo(3);
        // The bucket summary is computed from all items, not the filtered list.
        assertThat(bucketTotal(filtered, "field")).isEqualTo(3);
    }

    @Test
    void allFiveDeviceTypesBucketCorrectly() {
        // Tamper stays immediate (severity/type rule); the other four device
        // types — including the previously missing LINK_QUALITY and
        // DEVICE_CLOCK_ABNORMAL — go to the field bucket.
        Alert tamper = alert(60L, AlertType.DEVICE_TAMPER, Severity.WARNING,
                "ACTIVE", null, null, 21L);
        Alert battery = alert(61L, AlertType.DEVICE_LOW_BATTERY, Severity.WARNING,
                "ACTIVE", null, null, 22L);
        Alert offline = alert(62L, AlertType.DEVICE_OFFLINE, Severity.WARNING,
                "ACTIVE", null, null, 23L);
        Alert link = alert(63L, AlertType.LINK_QUALITY, Severity.WARNING,
                "ACTIVE", null, null, 24L);
        Alert clock = alert(64L, AlertType.DEVICE_CLOCK_ABNORMAL, Severity.WARNING,
                "ACTIVE", null, null, 25L);
        when(alertRepository.findByFarmId(1L)).thenReturn(List.of(tamper, battery, offline, link, clock));
        stubCommonLookups(List.of(), List.of(), Map.of(
                21L, "CAP-21", 22L, "CAP-22", 23L, "CAP-23", 24L, "CAP-24", 25L, "CAP-25"));

        WorkbenchResponse response = service().workbench(1L, 9L, "all",
                List.of("all"), null, null, 1, 50);

        assertThat(response.total()).isEqualTo(5);
        Map<String, String> bucketByDevice = response.items().stream()
                .collect(Collectors.toMap(item -> item.asset().id(),
                        WorkbenchItem::bucket, (left, right) -> left));
        assertThat(bucketByDevice)
                .containsEntry("21", "immediate")
                .containsEntry("22", "field")
                .containsEntry("23", "field")
                .containsEntry("24", "field")
                .containsEntry("25", "field");
        assertThat(response.items().stream().map(WorkbenchItem::status))
                .allMatch(AlertStatus.ACTIVE.name()::equals);
    }

    @Test
    void typesFilterWithNoMatchReturnsEmptyPageButKeepsSummary() {
        Alert exit = alert(70L, AlertType.RETURN_HOME, Severity.INFO,
                "ACTIVE", 7L, null, null);
        when(alertRepository.findByFarmId(1L)).thenReturn(List.of(exit));
        stubCommonLookups(List.of(livestock(7L)), List.of(), Map.of());

        WorkbenchResponse response = service().workbench(1L, 9L, "all",
                List.of("all"), null, Set.of("DEVICE_OFFLINE"), 1, 50);

        assertThat(response.total()).isZero();
        assertThat(response.items()).isEmpty();
        assertThat(bucketTotal(response, "field")).isEqualTo(1);
    }

    @Test
    void fenceScopeIncludesGroupsAnchoredToTheLivestock() {
        // GitLab #34 / REQ-LVS-002.1: the fence scope is "any group carrying a
        // fence-type alert". The dual-id breach anchors to livestock 7, yet it
        // must show up under the fence chip together with the fence-only zone
        // row; the health and device rows stay out.
        Alert breach = alert(80L, AlertType.FENCE_BREACH, Severity.CRITICAL,
                "ACTIVE", 7L, 3L, null);
        Alert zone = alert(81L, AlertType.ZONE_APPROACH, Severity.WARNING,
                "ACTIVE", null, 4L, null);
        Alert health = alert(82L, AlertType.TEMPERATURE_ABNORMAL, Severity.WARNING,
                "ACTIVE", 8L, null, null);
        Alert offline = alert(83L, AlertType.DEVICE_OFFLINE, Severity.WARNING,
                "ACTIVE", null, null, 21L);
        when(alertRepository.findByFarmId(1L)).thenReturn(List.of(breach, zone, health, offline));
        stubCommonLookups(List.of(livestock(7L), livestock(8L)), List.of(fence(3L), fence(4L)),
                Map.of(21L, "CAP-21"));

        WorkbenchResponse fenceScope = service().workbench(1L, 9L, "all",
                List.of("fence"), null, null, 1, 50);
        WorkbenchResponse livestockScope = service().workbench(1L, 9L, "all",
                List.of("livestock"), null, null, 1, 50);
        WorkbenchResponse everything = service().workbench(1L, 9L, "all",
                List.of("all"), null, null, 1, 50);

        assertThat(fenceScope.total()).isEqualTo(2);
        assertThat(kindAndId(fenceScope)).containsExactlyInAnyOrder("livestock:7", "fence:4");
        // The chip counter uses the fence scope too (2 rows, both unread).
        assertThat(assetTotal(fenceScope, "fence")).isEqualTo(2);
        assertThat(assetUnread(fenceScope, "fence")).isEqualTo(2);
        // Other kinds keep matching the primary asset: livestock 7 (breach)
        // and livestock 8 (health).
        assertThat(livestockScope.total()).isEqualTo(2);
        assertThat(assetTotal(livestockScope, "livestock")).isEqualTo(2);
        // No asset filter = unchanged.
        assertThat(everything.total()).isEqualTo(4);
        assertThat(bucketTotal(fenceScope, "immediate")).isEqualTo(1);
    }

    @Test
    void fenceScopeWithFenceIdKeepsOnlyThatFenceAndExcludesHandledRowsFromTheChip() {
        // Zone-row badge entry: asset=fence&fenceId=3 — only fence 3 rows, in
        // every bucket. Handled-today rows show in the "resolved" bucket only
        // and never enter the chip counters.
        Alert breachFence3 = alert(90L, AlertType.FENCE_BREACH, Severity.CRITICAL,
                "ACTIVE", 7L, 3L, null);
        Alert approachFence4 = alert(91L, AlertType.FENCE_APPROACH, Severity.WARNING,
                "ACTIVE", 9L, 4L, null);
        Alert dismissedFence3 = alert(92L, AlertType.ZONE_APPROACH, Severity.WARNING,
                "DISMISSED", 10L, 3L, null);
        dismissedFence3.setResolvedAt(Instant.now());
        when(alertRepository.findByFarmId(1L)).thenReturn(
                List.of(breachFence3, approachFence4, dismissedFence3));
        stubCommonLookups(List.of(livestock(7L), livestock(9L), livestock(10L)),
                List.of(fence(3L), fence(4L)), Map.of());

        WorkbenchResponse fence3 = service().workbench(1L, 9L, "all",
                List.of("fence"), 3L, null, 1, 50);
        WorkbenchResponse handledFence3 = service().workbench(1L, 9L, "resolved",
                List.of("fence"), 3L, null, 1, 50);

        assertThat(fence3.total()).isEqualTo(2);
        assertThat(fence3.items().stream()
                        .map(item -> item.bucket() + ":" + item.asset().kind() + ":" + item.asset().id()))
                .containsExactlyInAnyOrder("immediate:livestock:7", "resolved:livestock:10");
        assertThat(assetTotal(fence3, "fence")).isEqualTo(1);
        assertThat(handledFence3.total()).isEqualTo(1);
        assertThat(kindAndId(handledFence3)).containsExactly("livestock:10");
    }
}
