package com.smartlivestock.ranch.infrastructure.adapter;

import com.smartlivestock.health.domain.repository.ActivityLogRepository;
import com.smartlivestock.health.domain.repository.ActivityLogRepository.StepWindowSum;
import com.smartlivestock.health.domain.repository.ContactTraceRepository;
import com.smartlivestock.health.domain.repository.HealthSnapshotRepository;
import com.smartlivestock.health.domain.port.RanchQueryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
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

    private HealthQueryPortAdapter adapter() {
        return new HealthQueryPortAdapter(snapshotRepository, contactTraceRepository,
                ranchQueryPort, activityLogRepository);
    }

    /**
     * Stubs one aggregate per local day. The adapter queries oldest → today,
     * so call #n (0-based) is day {@code 7 - n}; keys are days before today (0 = today).
     */
    private void stubDays(Map<Integer, StepWindowSum> byDay) {
        AtomicInteger call = new AtomicInteger();
        when(activityLogRepository.sumStepsInWindow(eq(10L), any(), any())).thenAnswer(inv -> {
            int day = 7 - call.getAndIncrement();
            return byDay.getOrDefault(day, StepWindowSum.EMPTY);
        });
    }

    @Test
    void sumsTodayAndAveragesOnlyBaselineDaysThatCarriedSteps() {
        stubDays(Map.of(
                6, new StepWindowSum(250, 12),    // day -6
                4, new StepWindowSum(300, 20),    // day -4
                0, new StepWindowSum(100, 9)));   // today

        var summary = adapter().stepSummary(10L, TODAY_START, SHANGHAI, 7);

        assertThat(summary.todaySteps()).isEqualTo(100L);
        // Two baseline days carried steps: 250 and 300 (today is excluded).
        assertThat(summary.baselineDailyAvgSteps()).isEqualTo(275.0);
        assertThat(summary.stepsReported()).isTrue();
        // One aggregate per local day, never a row fetch.
        verify(activityLogRepository, times(8)).sumStepsInWindow(eq(10L), any(), any());
    }

    @Test
    void dayWindowsAreLocalCalendarDays_notRolling24Hours() {
        // Europe/Berlin left DST on 2026-10-25: that day has 25 hours. A rolling
        // 24h window would start an hour off local midnight and blunt the baseline.
        ZoneId berlin = ZoneId.of("Europe/Berlin");
        Instant berlinTodayStart = Instant.parse("2026-10-27T23:00:00Z");   // 2026-10-28 00:00 +01:00
        stubDays(new HashMap<>());

        adapter().stepSummary(10L, berlinTodayStart, berlin, 7);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> to = ArgumentCaptor.forClass(Instant.class);
        verify(activityLogRepository, times(8)).sumStepsInWindow(eq(10L), from.capture(), to.capture());
        List<Instant> starts = new ArrayList<>(from.getAllValues());
        List<Instant> ends = new ArrayList<>(to.getAllValues());
        // windows are queried oldest (2026-10-21) → today (2026-10-28);
        // index 4 is the DST day 2026-10-25, index 3 the ordinary day before it
        assertThat(starts.get(4)).isEqualTo(Instant.parse("2026-10-24T22:00:00Z"));   // 00:00 +02:00
        assertThat(ends.get(4)).isEqualTo(Instant.parse("2026-10-25T23:00:00Z"));     // next midnight +01:00 = 23:00Z
        assertThat(Duration.between(starts.get(4), ends.get(4)).toHours()).isEqualTo(25L);
        assertThat(Duration.between(starts.get(3), ends.get(3)).toHours()).isEqualTo(24L);
        assertThat(starts.get(7)).isEqualTo(berlinTodayStart);
        assertThat(ends.get(7)).isEqualTo(Instant.parse("2026-10-28T23:00:00Z"));     // next midnight +01:00
    }

    @Test
    void aDayBoundaryInFarmLocalTimeNotUtc() {
        // The local day 11-29 is entirely "baseline" even though it ends at
        // 2026-11-29T16:00Z: steps at 23:30 UTC on 11-29 are 11-30 07:30 local → today.
        stubDays(Map.of(
                1, new StepWindowSum(500, 30),    // 11-29 local → baseline
                0, new StepWindowSum(70, 4)));   // 11-30 local → today

        var summary = adapter().stepSummary(10L, TODAY_START, SHANGHAI, 7);

        assertThat(summary.todaySteps()).isEqualTo(70L);
        assertThat(summary.baselineDailyAvgSteps()).isEqualTo(500.0);
    }

    @Test
    void deviceWithoutStepReports_isDistinguishedFromAZeroStepDay() {
        stubDays(new HashMap<>());

        var summary = adapter().stepSummary(10L, TODAY_START, SHANGHAI, 7);

        assertThat(summary.stepsReported()).isFalse();
        assertThat(summary.todaySteps()).isNull();
        assertThat(summary.baselineDailyAvgSteps()).isNull();
    }

    @Test
    void aRealZeroStepDayReportsZeroNotNull() {
        stubDays(Map.of(0, new StepWindowSum(0, 5)));   // five frames, all zero steps

        var summary = adapter().stepSummary(10L, TODAY_START, SHANGHAI, 7);

        assertThat(summary.stepsReported()).isTrue();
        assertThat(summary.todaySteps()).isEqualTo(0L);
        assertThat(summary.baselineDailyAvgSteps()).isNull();
    }

    @Test
    void steplessFramesAreInvisibleToTheSummary() {
        // A day whose frames carry no step at all (samples == 0) is "no data",
        // not a zero day, and does not drag the baseline down.
        stubDays(Map.of(
                2, new StepWindowSum(300, 0),    // step-less frames only
                1, new StepWindowSum(400, 10),
                0, new StepWindowSum(100, 9)));

        var summary = adapter().stepSummary(10L, TODAY_START, SHANGHAI, 7);

        assertThat(summary.baselineDailyAvgSteps()).isEqualTo(400.0);
    }
}
