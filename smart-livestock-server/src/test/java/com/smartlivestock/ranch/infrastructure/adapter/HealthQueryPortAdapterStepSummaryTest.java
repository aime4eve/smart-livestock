package com.smartlivestock.ranch.infrastructure.adapter;

import com.smartlivestock.health.domain.model.ActivityLog;
import com.smartlivestock.health.domain.repository.ActivityLogRepository;
import com.smartlivestock.health.domain.repository.ContactTraceRepository;
import com.smartlivestock.health.domain.repository.HealthSnapshotRepository;
import com.smartlivestock.health.domain.port.RanchQueryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** issue #23: today's steps against the animal's own baseline. */
@ExtendWith(MockitoExtension.class)
class HealthQueryPortAdapterStepSummaryTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    /** 2026-11-30 00:00 in the farm's zone. */
    private static final Instant TODAY_START = Instant.parse("2026-11-29T16:00:00Z");

    @Mock private HealthSnapshotRepository snapshotRepository;
    @Mock private ContactTraceRepository contactTraceRepository;
    @Mock private RanchQueryPort ranchQueryPort;
    @Mock private ActivityLogRepository activityLogRepository;

    @Test
    void sumsTodayAndAveragesOnlyBaselineDaysThatCarriedSteps() {
        when(activityLogRepository.findWindowByLivestockId(eq(10L), any(), any())).thenReturn(List.of(
                steps("2026-11-23T02:00:00Z", 100),   // day -6 (10:00 local)
                steps("2026-11-23T10:00:00Z", 150),   // day -6 (18:00 local, same farm-local day)
                steps("2026-11-25T10:00:00Z", 300),   // day -4
                steps("2026-11-28T10:00:00Z", null),  // step-less frame: ignored
                steps("2026-11-29T17:00:00Z", 40),    // TODAY (01:00 on 11-30 local)
                steps("2026-11-29T23:30:00Z", 60)));  // TODAY

        var summary = new HealthQueryPortAdapter(snapshotRepository, contactTraceRepository,
                ranchQueryPort, activityLogRepository)
                .stepSummary(10L, TODAY_START, SHANGHAI, 7);

        assertThat(summary.todaySteps()).isEqualTo(100L);
        // Three days carried steps: 250, 300, and today's 100 is excluded from the baseline.
        assertThat(summary.baselineDailyAvgSteps()).isEqualTo(275.0);
        assertThat(summary.stepsReported()).isTrue();
    }

    @Test
    void aDayBoundaryInFarmLocalTimeNotUtc() {
        // 2026-11-29 23:30 UTC is still 11-30 07:30 in Shanghai → today, not baseline.
        when(activityLogRepository.findWindowByLivestockId(eq(10L), any(), any())).thenReturn(List.of(
                steps("2026-11-29T15:30:00Z", 500),   // 11-29 23:30 local → baseline
                steps("2026-11-29T16:30:00Z", 70)));  // 11-30 00:30 local → today

        var summary = new HealthQueryPortAdapter(snapshotRepository, contactTraceRepository,
                ranchQueryPort, activityLogRepository)
                .stepSummary(10L, TODAY_START, SHANGHAI, 7);

        assertThat(summary.todaySteps()).isEqualTo(70L);
        assertThat(summary.baselineDailyAvgSteps()).isEqualTo(500.0);
    }

    @Test
    void deviceWithoutStepReports_isDistinguishedFromAZeroStepDay() {
        when(activityLogRepository.findWindowByLivestockId(eq(10L), any(), any())).thenReturn(List.of(
                steps("2026-11-29T20:00:00Z", null)));

        var summary = new HealthQueryPortAdapter(snapshotRepository, contactTraceRepository,
                ranchQueryPort, activityLogRepository)
                .stepSummary(10L, TODAY_START, SHANGHAI, 7);

        assertThat(summary.stepsReported()).isFalse();
        assertThat(summary.todaySteps()).isNull();
        assertThat(summary.baselineDailyAvgSteps()).isNull();
    }

    @Test
    void aRealZeroStepDayReportsZeroNotNull() {
        when(activityLogRepository.findWindowByLivestockId(eq(10L), any(), any())).thenReturn(List.of(
                steps("2026-11-29T20:00:00Z", 0)));

        var summary = new HealthQueryPortAdapter(snapshotRepository, contactTraceRepository,
                ranchQueryPort, activityLogRepository)
                .stepSummary(10L, TODAY_START, SHANGHAI, 7);

        assertThat(summary.stepsReported()).isTrue();
        assertThat(summary.todaySteps()).isEqualTo(0L);
        assertThat(summary.baselineDailyAvgSteps()).isNull();
    }

    private static ActivityLog steps(String recordedAt, Integer count) {
        ActivityLog log = new ActivityLog();
        log.setRecordedAt(Instant.parse(recordedAt));
        log.setStepCount(count);
        return log;
    }
}
