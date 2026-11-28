package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.ReadinessDeviceInfo;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.shared.common.MessageResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

/**
 * Readiness gate semantics (spec §6.2): hard gates block, soft gates force.
 */
@ExtendWith(MockitoExtension.class)
class FenceValidationReadinessCheckerTest {

    private static final Long FARM_ID = 7L;
    private static final Long FENCE_ID = 11L;
    private static final Long LIVESTOCK_ID = 101L;

    @Mock
    private FenceRepository fenceRepository;
    @Mock
    private IoTQueryPort iotQueryPort;

    private FenceValidationReadinessChecker checker;
    private final Instant now = Instant.parse("2026-11-27T09:00:00Z");

    @BeforeEach
    void setUp() {
        ReloadableResourceBundleMessageSource messageSource =
                new ReloadableResourceBundleMessageSource();
        messageSource.setBasename("classpath:messages");
        messageSource.setDefaultEncoding("UTF-8");
        messageSource.setUseCodeAsDefaultMessage(true);
        checker = new FenceValidationReadinessChecker(
                fenceRepository, iotQueryPort, new MessageResolver(messageSource));
        // Readiness copy is localized; pin English so assertions do not depend on the JVM locale.
        LocaleContextHolder.setLocale(Locale.ENGLISH);
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void selfIntersectingFenceBlocksOnGeometry() {
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of());
        when(iotQueryPort.findReadinessDevicesByLivestockIds(anyList())).thenReturn(List.of());
        when(iotQueryPort.findGpsAccuraciesByLivestockIds(anyList(), any(), any()))
                .thenReturn(List.of());

        Fence bowtie = fence(FENCE_ID, FARM_ID, List.of(
                coord(40.0000, 116.0000),
                coord(40.0020, 116.0020),
                coord(40.0020, 116.0000),
                coord(40.0000, 116.0020)));

        ReadinessCheckResult result = checker.check(bowtie, List.of(LIVESTOCK_ID), now);

        assertThat(result.blocked()).isTrue();
        assertThat(result.passed()).isFalse();
        assertThat(item(result, "GEOMETRY").passed()).isFalse();
    }

    @Test
    void tooSmallFenceBlocksOnArea() {
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of());
        when(iotQueryPort.findReadinessDevicesByLivestockIds(anyList())).thenReturn(List.of());
        when(iotQueryPort.findGpsAccuraciesByLivestockIds(anyList(), any(), any()))
                .thenReturn(List.of());

        Fence tiny = fence(FENCE_ID, FARM_ID, square(0.00009, 0.00009));

        ReadinessCheckResult result = checker.check(tiny, List.of(LIVESTOCK_ID), now);

        assertThat(result.blocked()).isTrue();
        assertThat(item(result, "AREA").passed()).isFalse();
        assertThat(item(result, "GEOMETRY").passed()).isTrue();
    }

    @Test
    void fenceTooCloseToNeighbourBlocksOnIndependence() {
        Fence target = fence(FENCE_ID, FARM_ID, square(0.0018, 0.00234));
        Fence neighbour = fence(99L, FARM_ID, shift(square(0.0018, 0.00234), 0.00010));
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of(target, neighbour));
        when(iotQueryPort.findReadinessDevicesByLivestockIds(anyList())).thenReturn(List.of());
        when(iotQueryPort.findGpsAccuraciesByLivestockIds(anyList(), any(), any()))
                .thenReturn(List.of());

        ReadinessCheckResult result = checker.check(target, List.of(LIVESTOCK_ID), now);

        assertThat(result.blocked()).isTrue();
        assertThat(item(result, "FENCE_INDEPENDENCE").passed()).isFalse();
    }

    @Test
    void allChecksPassingIsNotForced() {
        Fence target = fence(FENCE_ID, FARM_ID, square(0.0018, 0.00234));
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of(target));
        when(iotQueryPort.findReadinessDevicesByLivestockIds(List.of(LIVESTOCK_ID)))
                .thenReturn(List.of(new ReadinessDeviceInfo(
                        LIVESTOCK_ID, 5L, "DEV-1", "ACTIVE", "online", now)));
        when(iotQueryPort.findGpsAccuraciesByLivestockIds(anyList(), any(), any()))
                .thenReturn(medianSamples(40, 5.0));

        ReadinessCheckResult result = checker.check(target, List.of(LIVESTOCK_ID), now);

        assertThat(result.passed()).isTrue();
        assertThat(result.blocked()).isFalse();
        assertThat(result.forced()).isFalse();
        assertThat(result.gpsAccuracyMedianMeters()).isEqualTo(5.0);
    }

    @Test
    void offlineDeviceAndMissingGpsForceButDoNotBlock() {
        Fence target = fence(FENCE_ID, FARM_ID, square(0.0018, 0.00234));
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of(target));
        when(iotQueryPort.findReadinessDevicesByLivestockIds(List.of(LIVESTOCK_ID)))
                .thenReturn(List.of(new ReadinessDeviceInfo(
                        LIVESTOCK_ID, 5L, "DEV-1", "ACTIVE", "offline",
                        now.minusSeconds(3600))));
        when(iotQueryPort.findGpsAccuraciesByLivestockIds(anyList(), any(), any()))
                .thenReturn(List.of());

        ReadinessCheckResult result = checker.check(target, List.of(LIVESTOCK_ID), now);

        assertThat(result.blocked()).isFalse();
        assertThat(result.forced()).isTrue();
        assertThat(result.passed()).isFalse();
        assertThat(item(result, "DEVICE_ONLINE").passed()).isFalse();
        assertThat(item(result, "GPS_ACCURACY").passed()).isFalse();
    }

    @Test
    void highGpsMedianIsSoftFailure() {
        Fence target = fence(FENCE_ID, FARM_ID, square(0.0018, 0.00234));
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of(target));
        when(iotQueryPort.findReadinessDevicesByLivestockIds(List.of(LIVESTOCK_ID)))
                .thenReturn(List.of(new ReadinessDeviceInfo(
                        LIVESTOCK_ID, 5L, "DEV-1", "ACTIVE", "online", now)));
        when(iotQueryPort.findGpsAccuraciesByLivestockIds(anyList(), any(), any()))
                .thenReturn(medianSamples(30, 25.0));

        ReadinessCheckResult result = checker.check(target, List.of(LIVESTOCK_ID), now);

        assertThat(result.blocked()).isFalse();
        assertThat(result.forced()).isTrue();
        assertThat(item(result, "GPS_ACCURACY").passed()).isFalse();
    }

    @Test
    void readinessNamesAndDetailsResolveFromMessageBundle() {
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of());
        when(iotQueryPort.findReadinessDevicesByLivestockIds(anyList())).thenReturn(List.of());
        when(iotQueryPort.findGpsAccuraciesByLivestockIds(anyList(), any(), any()))
                .thenReturn(List.of());

        Fence tiny = fence(FENCE_ID, FARM_ID, square(0.00009, 0.00009));

        ReadinessCheckResult result = checker.check(tiny, List.of(LIVESTOCK_ID), now);

        assertThat(item(result, "GEOMETRY").name()).isEqualTo("Fence geometry");
        assertThat(item(result, "AREA").name()).isEqualTo("Fence area");
        assertThat(item(result, "AREA").detail()).contains("2 hectares");
        assertThat(item(result, "DEVICE_ONLINE").name()).isEqualTo("Device online");
        assertThat(item(result, "GPS_ACCURACY").name()).isEqualTo("GPS accuracy");
    }

    @Test
    void readinessCopyFollowsRequestLocale() {
        when(fenceRepository.findByFarmId(FARM_ID)).thenReturn(List.of());
        when(iotQueryPort.findReadinessDevicesByLivestockIds(anyList())).thenReturn(List.of());
        when(iotQueryPort.findGpsAccuraciesByLivestockIds(anyList(), any(), any()))
                .thenReturn(List.of());
        Fence tiny = fence(FENCE_ID, FARM_ID, square(0.00009, 0.00009));
        LocaleContextHolder.setLocale(Locale.SIMPLIFIED_CHINESE);

        ReadinessCheckResult result = checker.check(tiny, List.of(LIVESTOCK_ID), now);

        assertThat(item(result, "AREA").name()).isEqualTo("围栏面积");
        assertThat(item(result, "AREA").detail()).contains("2");
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private static ReadinessCheckResult.Item item(ReadinessCheckResult result, String key) {
        return result.items().stream()
                .filter(i -> key.equals(i.key()))
                .findFirst()
                .orElseThrow();
    }

    private static List<BigDecimal> medianSamples(int count, double value) {
        List<BigDecimal> samples = new ArrayList<>();
        BigDecimal v = BigDecimal.valueOf(value);
        for (int i = 0; i < count; i++) {
            samples.add(v);
        }
        return samples;
    }

    private static Fence fence(Long id, Long farmId, List<GpsCoordinate> vertices) {
        Fence fence = new Fence();
        fence.setId(id);
        fence.setFarmId(farmId);
        fence.setName("fence-" + id);
        fence.setVertices(new ArrayList<>(vertices));
        fence.enable();
        fence.setBufferDistance(50);
        return fence;
    }

    /** ~200m x ~200m (about 4 ha) by default. */
    private static List<GpsCoordinate> square(double dLat, double dLng) {
        return List.of(
                coord(40.0000, 116.0000),
                coord(40.0000, 116.0000 + dLng),
                coord(40.0000 + dLat, 116.0000 + dLng),
                coord(40.0000 + dLat, 116.0000));
    }

    private static List<GpsCoordinate> shift(List<GpsCoordinate> ring, double dLng) {
        return ring.stream()
                .map(p -> coord(p.latitude().doubleValue(), p.longitude().doubleValue() + dLng))
                .toList();
    }

    private static GpsCoordinate coord(double lat, double lng) {
        return new GpsCoordinate(
                BigDecimal.valueOf(lat).setScale(7, java.math.RoundingMode.HALF_UP),
                BigDecimal.valueOf(lng).setScale(7, java.math.RoundingMode.HALF_UP));
    }
}
