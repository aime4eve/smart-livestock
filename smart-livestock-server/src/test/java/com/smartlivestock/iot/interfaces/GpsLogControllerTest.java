package com.smartlivestock.iot.interfaces;

import com.smartlivestock.iot.application.DeviceApplicationService;
import com.smartlivestock.iot.application.GpsLogApplicationService;
import com.smartlivestock.iot.application.InstallationApplicationService;
import com.smartlivestock.iot.application.dto.DeviceDto;
import com.smartlivestock.iot.application.dto.InstallationDto;
import com.smartlivestock.iot.application.dto.TrajectoryPointDto;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.domain.LivestockSpecies;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GpsLogControllerTest {

    @Mock
    private GpsLogApplicationService gpsLogApplicationService;

    @Mock
    private InstallationApplicationService installationApplicationService;

    @Mock
    private DeviceApplicationService deviceApplicationService;

    @Mock
    private RanchQueryPort ranchQueryPort;

    @InjectMocks
    private GpsLogController controller;

    @Test
    void getDeviceGpsHistory_rejectsCapsule() {
        when(deviceApplicationService.getDevice(7L)).thenReturn(device(DeviceType.CAPSULE));

        assertThatThrownBy(() -> controller.getDeviceGpsHistory(1L, 7L, null, null, null))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                    assertThat(apiEx.getMessage()).isEqualTo("error.deviceGpsUnsupported");
                });

        verifyNoInteractions(gpsLogApplicationService);
    }

    // ── Livestock GPS history request modes (GitLab issue #122) ───────
    //
    // Only the livestock endpoint is exercised here: page / pageSize became
    // optional so the controller can tell a client that pages on purpose
    // apart from one that just names a time window (or nothing at all).

    private static final long DEVICE_ID = 7L;
    private static final long LIVESTOCK_ID = 38L;
    private static final Instant WINDOW_START = Instant.parse("2026-12-14T00:00:00Z");
    private static final Instant WINDOW_END = Instant.parse("2026-12-14T01:00:00Z");
    private static final String WINDOW_START_PARAM = "2026-12-14T00:00:00.000Z";
    private static final String WINDOW_END_PARAM = "2026-12-14T01:00:00.000Z";
    private static final double CATTLE_CEILING = LivestockSpecies.CATTLE.normalMaxSpeedMps();

    @Test
    void getLivestockGpsHistory_windowOnly_returnsWholeWindowSample() {
        stubTrackedLivestock();
        List<TrajectoryPointDto> sample = points(512);
        when(gpsLogApplicationService.getTrustedTrajectory(DEVICE_ID, WINDOW_START, WINDOW_END,
                GpsLogController.DEFAULT_TRAJECTORY_POINTS, CATTLE_CEILING)).thenReturn(sample);

        Map<String, Object> data = dataOf(controller.getLivestockGpsHistory(
                1L, LIVESTOCK_ID, WINDOW_START_PARAM, WINDOW_END_PARAM, null, null, null, request()));

        // 512 rows used to come back as the oldest 100; now the whole window does.
        assertThat(data).containsOnlyKeys("items", "total");
        assertThat(itemsOf(data)).hasSize(512).isEqualTo(sample);
        assertThat(data.get("total")).isEqualTo(512);
    }

    @Test
    void getLivestockGpsHistory_explicitPage_keepsOldestFirstPaging() {
        stubTrackedLivestock();
        when(gpsLogApplicationService.getTrustedTrajectory(
                DEVICE_ID, WINDOW_START, WINDOW_END, null, CATTLE_CEILING))
                .thenReturn(points(250));

        Map<String, Object> data = dataOf(controller.getLivestockGpsHistory(
                1L, LIVESTOCK_ID, WINDOW_START_PARAM, WINDOW_END_PARAM, 2, 100, null, request("page", "pageSize")));

        assertThat(data).containsOnlyKeys("items", "page", "pageSize", "total");
        assertThat(data.get("page")).isEqualTo(2);
        assertThat(data.get("pageSize")).isEqualTo(100);
        assertThat(data.get("total")).isEqualTo(250);
        assertThat(itemsOf(data)).extracting(TrajectoryPointDto::id)
                .startsWith(100L)
                .endsWith(199L)
                .hasSize(100);
    }

    @Test
    void getLivestockGpsHistory_explicitPageSizeOnly_defaultsPageToOne() {
        stubTrackedLivestock();
        when(gpsLogApplicationService.getTrustedTrajectory(
                DEVICE_ID, WINDOW_START, WINDOW_END, null, CATTLE_CEILING))
                .thenReturn(points(250));

        Map<String, Object> data = dataOf(controller.getLivestockGpsHistory(
                1L, LIVESTOCK_ID, WINDOW_START_PARAM, WINDOW_END_PARAM, null, 50, null, request("pageSize")));

        assertThat(data).containsOnlyKeys("items", "page", "pageSize", "total");
        assertThat(data.get("page")).isEqualTo(1);
        assertThat(data.get("pageSize")).isEqualTo(50);
        assertThat(itemsOf(data)).extracting(TrajectoryPointDto::id)
                .startsWith(0L)
                .endsWith(49L)
                .hasSize(50);
    }

    @Test
    void getLivestockGpsHistory_noWindowWithExplicitPage_keepsWholeDevicePaging() {
        stubTrackedLivestock();
        when(gpsLogApplicationService.getTrustedTrajectory(DEVICE_ID, null, null, null, CATTLE_CEILING))
                .thenReturn(points(250));

        Map<String, Object> data = dataOf(controller.getLivestockGpsHistory(
                1L, LIVESTOCK_ID, null, null, 1, 100, null, request("page", "pageSize")));

        assertThat(data).containsOnlyKeys("items", "page", "pageSize", "total");
        assertThat(data.get("total")).isEqualTo(250);
        assertThat(itemsOf(data)).extracting(TrajectoryPointDto::id)
                .startsWith(0L)
                .endsWith(99L)
                .hasSize(100);
    }

    @Test
    void getLivestockGpsHistory_explicitSampleSize_isReturnedWhole() {
        stubTrackedLivestock();
        when(gpsLogApplicationService.getTrustedTrajectory(
                DEVICE_ID, WINDOW_START, WINDOW_END, 50, CATTLE_CEILING))
                .thenReturn(points(60));

        Map<String, Object> data = dataOf(controller.getLivestockGpsHistory(
                1L, LIVESTOCK_ID, WINDOW_START_PARAM, WINDOW_END_PARAM, null, null, 50, request()));

        assertThat(data).containsOnlyKeys("items", "total");
        assertThat(itemsOf(data)).hasSize(60);
        assertThat(data.get("total")).isEqualTo(60);
    }

    @Test
    void getLivestockGpsHistory_sampleSizeWinsOverExplicitPaging() {
        stubTrackedLivestock();
        when(gpsLogApplicationService.getTrustedTrajectory(
                DEVICE_ID, WINDOW_START, WINDOW_END, 50, CATTLE_CEILING))
                .thenReturn(points(60));

        Map<String, Object> data = dataOf(controller.getLivestockGpsHistory(
                1L, LIVESTOCK_ID, WINDOW_START_PARAM, WINDOW_END_PARAM, 3, 20, 50, request("page", "pageSize")));

        assertThat(data).containsOnlyKeys("items", "total");
        assertThat(itemsOf(data)).hasSize(60);
    }

    @Test
    void getLivestockGpsHistory_noWindowNoPaging_returnsNewestFixes() {
        stubTrackedLivestock();
        List<TrajectoryPointDto> newest = points(500);
        when(gpsLogApplicationService.getRecentTrustedTrajectory(
                DEVICE_ID, GpsLogController.DEFAULT_TRAJECTORY_POINTS, CATTLE_CEILING))
                .thenReturn(newest);

        Map<String, Object> data = dataOf(controller.getLivestockGpsHistory(
                1L, LIVESTOCK_ID, null, null, null, null, null, request()));

        assertThat(data).containsOnlyKeys("items", "total");
        assertThat(itemsOf(data)).hasSize(500).isEqualTo(newest);
        verify(gpsLogApplicationService, never()).getTrustedTrajectory(
                anyLong(), any(), any(), any(), anyDouble());
    }

    @Test
    void getLivestockGpsHistory_noActiveInstallation_returnsEmptyPage() {
        when(installationApplicationService.getActiveInstallationByLivestock(LIVESTOCK_ID))
                .thenReturn(Optional.empty());
        when(ranchQueryPort.findMovementThresholdMps(LIVESTOCK_ID)).thenReturn(Optional.empty());

        Map<String, Object> data = dataOf(controller.getLivestockGpsHistory(
                1L, LIVESTOCK_ID, WINDOW_START_PARAM, WINDOW_END_PARAM, null, null, null, request()));

        assertThat(data).containsOnlyKeys("items", "page", "pageSize", "total");
        assertThat(itemsOf(data)).isEmpty();
        assertThat(data.get("page")).isEqualTo(1);
        assertThat(data.get("pageSize")).isEqualTo(100);
        assertThat(data.get("total")).isEqualTo(0);
        verifyNoInteractions(gpsLogApplicationService);
    }

    @Test
    void getLivestockGpsHistory_emptyPageParameter_stillPagesWithDefaults() {
        // `page=` (empty value) has always meant "page 1": presence is the intent.
        stubTrackedLivestock();
        when(gpsLogApplicationService.getTrustedTrajectory(
                DEVICE_ID, WINDOW_START, WINDOW_END, null, CATTLE_CEILING))
                .thenReturn(points(250));

        Map<String, Object> data = dataOf(controller.getLivestockGpsHistory(
                1L, LIVESTOCK_ID, WINDOW_START_PARAM, WINDOW_END_PARAM, null, null, null, request("page")));

        assertThat(data).containsOnlyKeys("items", "page", "pageSize", "total");
        assertThat(data.get("page")).isEqualTo(1);
        assertThat(data.get("pageSize")).isEqualTo(100);
        assertThat(itemsOf(data)).extracting(TrajectoryPointDto::id)
                .startsWith(0L)
                .endsWith(99L)
                .hasSize(100);
    }

    @Test
    void getLivestockGpsHistory_loneWindowBound_treatedAsNoWindow() {
        stubTrackedLivestock();
        when(gpsLogApplicationService.getRecentTrustedTrajectory(
                DEVICE_ID, GpsLogController.DEFAULT_TRAJECTORY_POINTS, CATTLE_CEILING))
                .thenReturn(points(500));

        Map<String, Object> data = dataOf(controller.getLivestockGpsHistory(
                1L, LIVESTOCK_ID, WINDOW_START_PARAM, null, null, null, null, request()));

        assertThat(data).containsOnlyKeys("items", "total");
        assertThat(itemsOf(data)).hasSize(500);
    }

    /** A request whose query carries the given parameter names (their values are passed as method arguments). */
    private static HttpServletRequest request(String... pagingParams) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        for (String name : pagingParams) {
            req.setParameter(name, "");
        }
        return req;
    }

    private void stubTrackedLivestock() {
        when(installationApplicationService.getActiveInstallationByLivestock(LIVESTOCK_ID))
                .thenReturn(Optional.of(new InstallationDto(
                        1L, DEVICE_ID, LIVESTOCK_ID, null, WINDOW_START, null, true)));
        when(ranchQueryPort.findMovementThresholdMps(LIVESTOCK_ID)).thenReturn(Optional.empty());
    }

    /** count ascending fixes one minute apart; the list id equals its index. */
    private static List<TrajectoryPointDto> points(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> new TrajectoryPointDto(
                        (long) i, DEVICE_ID,
                        new BigDecimal("28.2400000"), new BigDecimal("113.0000000"),
                        new BigDecimal("5.00"),
                        WINDOW_START.plusSeconds(60L * i), true, null))
                .toList();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> dataOf(
            org.springframework.http.ResponseEntity<
                    com.smartlivestock.shared.common.ApiResponse<Map<String, Object>>> response) {
        return response.getBody().getData();
    }

    @SuppressWarnings("unchecked")
    private static List<TrajectoryPointDto> itemsOf(Map<String, Object> data) {
        return (List<TrajectoryPointDto>) data.get("items");
    }

    private DeviceDto device(DeviceType deviceType) {
        return new DeviceDto(
                7L, 1L, "DEV-007", null, deviceType.name(), "ACTIVE", "online",
                null, null, null, null, null, false, null, null, null, null,
                null, null, null, null, null, null, null, false
        );
    }
}
