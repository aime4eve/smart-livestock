package com.smartlivestock.iot.infrastructure.persistence;

import com.smartlivestock.iot.domain.model.GpsLog;
import com.smartlivestock.iot.domain.model.TelemetrySource;
import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Real-database tests (Testcontainers, lesson #19) for the trajectory read
 * queries behind GitLab issue #122: the newest-fixes read, and the stride
 * sampling that must keep both endpoints of the window (issue #29). Also
 * covers the in-box prefiltered read behind the issue #140 location
 * evidence. Fixtures go through the repository's own upsert so they are
 * bound exactly like production writes.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
// @DataJpaTest only registers Spring Data repository interfaces; the domain
// repository is a hand-written @Repository class and must be imported explicitly.
@Import(JpaGpsLogRepositoryImpl.class)
class GpsLogRepositoryIntegrationTest {

    private static final BigDecimal LAT = new BigDecimal("28.2400000");
    private static final BigDecimal LNG = new BigDecimal("113.0000000");
    private static final BigDecimal ACCURACY = new BigDecimal("5.00");
    private static final Duration STEP = Duration.ofSeconds(10);
    private static final BigDecimal BOX_LAT_MIN = new BigDecimal("28.2000000");
    private static final BigDecimal BOX_LAT_MAX = new BigDecimal("28.3000000");
    private static final BigDecimal BOX_LNG_MIN = new BigDecimal("113.0000000");
    private static final BigDecimal BOX_LNG_MAX = new BigDecimal("113.1000000");

    @Autowired
    private GpsLogRepository gpsLogRepository;

    @PersistenceContext
    private EntityManager entityManager;

    /** Unique suffix so repeated runs never collide with seed device codes. */
    private static final AtomicLong CODE_SEQ = new AtomicLong(System.currentTimeMillis() % 1_000_000);

    @Test
    @DisplayName("不带时间窗的轨迹读取：只取最新 N 个点，新的在前，无定位帧不占名额")
    void findRecentByDeviceIdReturnsNewestFixesNewestFirst() {
        long deviceId = insertDevice();
        Instant start = trackStart();
        writeTrack(deviceId, start, 1_200, 3);

        List<GpsLog> recent = gpsLogRepository.findRecentByDeviceId(deviceId, 500);

        assertThat(recent).hasSize(500);
        assertThat(recent.get(0).getRecordedAt()).isEqualTo(start.plus(STEP.multipliedBy(1_199)));
        assertThat(recent.get(recent.size() - 1).getRecordedAt()).isEqualTo(start.plus(STEP.multipliedBy(700)));
        assertThat(recent).isSortedAccordingTo(Comparator.comparing(GpsLog::getRecordedAt).reversed());
    }

    @Test
    @DisplayName("点数不足 N 时全部返回")
    void findRecentByDeviceIdReturnsAllFixesWhenUnderLimit() {
        long deviceId = insertDevice();
        Instant start = trackStart();
        writeTrack(deviceId, start, 5, 0);

        List<GpsLog> recent = gpsLogRepository.findRecentByDeviceId(deviceId, 500);

        assertThat(recent).extracting(GpsLog::getRecordedAt).containsExactly(
                start.plus(STEP.multipliedBy(4)),
                start.plus(STEP.multipliedBy(3)),
                start.plus(STEP.multipliedBy(2)),
                start.plus(STEP.multipliedBy(1)),
                start);
    }

    @Test
    @DisplayName("整窗等距抽点保留首尾点，无定位帧不参与计数")
    void sampleByDeviceIdAndTimeRangeKeepsFirstAndLastFix() {
        long deviceId = insertDevice();
        Instant start = trackStart();
        writeTrack(deviceId, start, 1_200, 3);
        Instant windowStart = start.minusSeconds(60);
        Instant windowEnd = start.plus(STEP.multipliedBy(1_210));

        List<GpsLog> sampled = gpsLogRepository.sampleByDeviceIdAndTimeRange(
                deviceId, windowStart, windowEnd, 5L);

        // rn = 1, 6, ..., 1196 (240 rows) plus the last row rn = 1200.
        assertThat(sampled).hasSize(241);
        assertThat(sampled.get(0).getRecordedAt()).isEqualTo(start);
        assertThat(sampled.get(sampled.size() - 1).getRecordedAt())
                .isEqualTo(start.plus(STEP.multipliedBy(1_199)));
        assertThat(sampled).isSortedAccordingTo(Comparator.comparing(GpsLog::getRecordedAt));
        assertThat(gpsLogRepository.countByDeviceIdAndRecordedAtBetween(deviceId, windowStart, windowEnd))
                .isEqualTo(1_200L);
    }

    @Test
    @DisplayName("围栏位置证据读取：时间窗闭区间，端点行返回，窗外行过滤")
    void inBoxReadKeepsBothWindowEndpoints() {
        long deviceId = insertDevice();
        Instant from = trackStart();
        Instant to = from.plusSeconds(30);
        writeFix(deviceId, LAT, LNG, ACCURACY, null, null, from.minusSeconds(10),
                TelemetrySource.AGENTIC_PLATFORM);
        writeFix(deviceId, LAT, LNG, ACCURACY, null, null, from, TelemetrySource.AGENTIC_PLATFORM);
        writeFix(deviceId, LAT, LNG, ACCURACY, null, null, to, TelemetrySource.AGENTIC_PLATFORM);
        writeFix(deviceId, LAT, LNG, ACCURACY, null, null, to.plusSeconds(10),
                TelemetrySource.AGENTIC_PLATFORM);

        List<GpsLog> fixes = gpsLogRepository.findByDeviceIdAndRecordedAtBetweenInBox(
                deviceId, from, to, BOX_LAT_MIN, BOX_LAT_MAX, BOX_LNG_MIN, BOX_LNG_MAX);

        assertThat(fixes).extracting(GpsLog::getRecordedAt).containsExactly(from, to);
    }

    @Test
    @DisplayName("围栏位置证据读取：纬度或经度任一出界的行被过滤")
    void inBoxReadFiltersRowsOutsideTheBox() {
        long deviceId = insertDevice();
        Instant t = trackStart();
        writeFix(deviceId, LAT, LNG, ACCURACY, null, null, t, TelemetrySource.AGENTIC_PLATFORM);
        writeFix(deviceId, new BigDecimal("28.3500000"), LNG, ACCURACY, null, null,
                t.plusSeconds(10), TelemetrySource.AGENTIC_PLATFORM);
        writeFix(deviceId, new BigDecimal("28.1000000"), LNG, ACCURACY, null, null,
                t.plusSeconds(20), TelemetrySource.AGENTIC_PLATFORM);
        writeFix(deviceId, LAT, new BigDecimal("113.2000000"), ACCURACY, null, null,
                t.plusSeconds(30), TelemetrySource.AGENTIC_PLATFORM);
        writeFix(deviceId, LAT, new BigDecimal("112.9000000"), ACCURACY, null, null,
                t.plusSeconds(40), TelemetrySource.AGENTIC_PLATFORM);

        List<GpsLog> fixes = gpsLogRepository.findByDeviceIdAndRecordedAtBetweenInBox(
                deviceId, t.minusSeconds(10), t.plusSeconds(50),
                BOX_LAT_MIN, BOX_LAT_MAX, BOX_LNG_MIN, BOX_LNG_MAX);

        assertThat(fixes).hasSize(1);
        assertThat(fixes.get(0).getRecordedAt()).isEqualTo(t);
    }

    @Test
    @DisplayName("围栏位置证据读取：MANUAL_IMPORT 来源的行被排除")
    void inBoxReadExcludesManualImportRows() {
        long deviceId = insertDevice();
        Instant t = trackStart();
        writeFix(deviceId, LAT, LNG, ACCURACY, null, null, t, TelemetrySource.AGENTIC_PLATFORM);
        writeFix(deviceId, LAT, LNG, ACCURACY, null, null, t.plusSeconds(10),
                TelemetrySource.MANUAL_IMPORT);

        List<GpsLog> fixes = gpsLogRepository.findByDeviceIdAndRecordedAtBetweenInBox(
                deviceId, t.minusSeconds(10), t.plusSeconds(20),
                BOX_LAT_MIN, BOX_LAT_MAX, BOX_LNG_MIN, BOX_LNG_MAX);

        assertThat(fixes).extracting(GpsLog::getRecordedAt).containsExactly(t);
        assertThat(fixes.get(0).getSource()).isEqualTo(TelemetrySource.AGENTIC_PLATFORM);
    }

    @Test
    @DisplayName("围栏位置证据读取：(0,0) 无定位帧即使落在框内也被排除")
    void inBoxReadDropsZeroZeroNoFixFrames() {
        long deviceId = insertDevice();
        Instant t = trackStart();
        writeFix(deviceId, BigDecimal.ZERO, BigDecimal.ZERO, null, null, null, t,
                TelemetrySource.AGENTIC_PLATFORM);
        writeFix(deviceId, LAT, LNG, ACCURACY, null, null, t.plusSeconds(10),
                TelemetrySource.AGENTIC_PLATFORM);

        // Box covers both the (0,0) no-fix frame and the (LAT, LNG) fix, so
        // the (0,0) row can only fall out through the (lat <> 0 OR lng <> 0)
        // clause — not through the box bounds.
        List<GpsLog> fixes = gpsLogRepository.findByDeviceIdAndRecordedAtBetweenInBox(
                deviceId, t.minusSeconds(10), t.plusSeconds(20),
                new BigDecimal("0"), new BigDecimal("30"), new BigDecimal("0"), new BigDecimal("114"));

        assertThat(fixes).hasSize(1);
        assertThat(fixes.get(0).getRecordedAt()).isEqualTo(t.plusSeconds(10));
    }

    @Test
    @DisplayName("围栏位置证据读取：精度/HDOP/卫星数/时间字段映射正确")
    void inBoxReadMapsTelemetryFields() {
        long deviceId = insertDevice();
        Instant recordedAt = trackStart();
        BigDecimal accuracy = new BigDecimal("3.50");
        BigDecimal hdop = new BigDecimal("1.2");
        writeFix(deviceId, LAT, LNG, accuracy, hdop, 12, recordedAt,
                TelemetrySource.AGENTIC_PLATFORM);

        List<GpsLog> fixes = gpsLogRepository.findByDeviceIdAndRecordedAtBetweenInBox(
                deviceId, recordedAt.minusSeconds(10), recordedAt.plusSeconds(10),
                BOX_LAT_MIN, BOX_LAT_MAX, BOX_LNG_MIN, BOX_LNG_MAX);

        assertThat(fixes).hasSize(1);
        GpsLog fix = fixes.get(0);
        assertThat(fix.getDeviceId()).isEqualTo(deviceId);
        assertThat(fix.getLatitude()).isEqualByComparingTo(LAT);
        assertThat(fix.getLongitude()).isEqualByComparingTo(LNG);
        assertThat(fix.getAccuracy()).isEqualByComparingTo(accuracy);
        assertThat(fix.getHdop()).isEqualByComparingTo(hdop);
        assertThat(fix.getSatelliteCount()).isEqualTo(12);
        assertThat(fix.getRecordedAt()).isEqualTo(recordedAt);
    }

    private static Instant trackStart() {
        // Whole seconds: the column keeps microseconds, so a finer start would not round-trip.
        return Instant.now().minus(Duration.ofHours(4)).truncatedTo(ChronoUnit.SECONDS);
    }

    private long insertDevice() {
        String deviceCode = "GPS-REC-" + CODE_SEQ.incrementAndGet();
        entityManager.createNativeQuery("""
                INSERT INTO devices (tenant_id, device_code, device_type, status)
                VALUES (1, ?, 'TRACKER', 'ACTIVE')
                """).setParameter(1, deviceCode).executeUpdate();
        return ((Number) entityManager.createNativeQuery(
                        "SELECT id FROM devices WHERE device_code = ?")
                .setParameter(1, deviceCode)
                .getSingleResult()).longValue();
    }

    /** fixes one STEP apart from start, then noFixFrames (0,0) no-fix frames after them. */
    private void writeTrack(long deviceId, Instant start, int fixes, int noFixFrames) {
        for (int i = 0; i < fixes; i++) {
            gpsLogRepository.save(new GpsLog(deviceId, LAT, LNG, ACCURACY, start.plus(STEP.multipliedBy(i))));
        }
        for (int i = 0; i < noFixFrames; i++) {
            gpsLogRepository.save(new GpsLog(deviceId, BigDecimal.ZERO, BigDecimal.ZERO, null,
                    start.plus(STEP.multipliedBy(fixes + i))));
        }
    }

    /** Single fix with full control over payload, timing and source. */
    private void writeFix(long deviceId, BigDecimal lat, BigDecimal lng, BigDecimal accuracy,
                          BigDecimal hdop, Integer satelliteCount, Instant recordedAt,
                          TelemetrySource source) {
        gpsLogRepository.save(new GpsLog(deviceId, lat, lng, accuracy, hdop, satelliteCount,
                recordedAt, source));
    }
}
