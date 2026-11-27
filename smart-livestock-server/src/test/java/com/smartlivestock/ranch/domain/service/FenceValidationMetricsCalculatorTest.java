package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.FenceValidationAlertReview;
import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.L3Verdict;
import com.smartlivestock.ranch.domain.model.ReviewVerdict;
import com.smartlivestock.ranch.domain.model.Severity;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Fixed-fixture checks for the eight metrics and the §7.2 conclusion order.
 * The normal fixture deliberately fails four thresholds so the FAIL branch and
 * the failed-item list are exercised end to end.
 */
class FenceValidationMetricsCalculatorTest {

    private static final Instant BASE = Instant.parse("2026-11-27T00:00:00Z");
    private static final Long SESSION_ID = 21L;
    private static final Long LIVESTOCK_ID = 101L;

    // ── normal fixture: 12 EXITs (10 HIT, 1 MISS, 1 STRUCTURAL_MISS, +1 VOID) ──

    @Test
    void normalFixtureComputesAllEightMetrics() {
        List<FenceValidationEvent> events = new ArrayList<>();
        List<Alert> controlled = new ArrayList<>();
        List<Alert> allAlerts = new ArrayList<>();

        // 10 HIT exits, latency 5..50s, one matched with the wrong alert type.
        for (int i = 0; i < 10; i++) {
            Instant occurred = BASE.plusSeconds(i * 3600L);
            long alertId = 1000 + i;
            events.add(event(100 + i, LIVESTOCK_ID, ValidationEventKind.EXIT, occurred,
                    ValidationOutcome.HIT, L3Verdict.NONE, alertId,
                    (i + 1) * 5, "FENCE_BREACH"));
            AlertType matchedType = i == 9 ? AlertType.FENCE_APPROACH : AlertType.FENCE_BREACH;
            Alert matched = alert(alertId, matchedType,
                    occurred.plusSeconds((i + 1) * 5L));
            controlled.add(matched);
            allAlerts.add(matched);
        }
        // 1 algorithmic MISS + 1 structural MISS (excluded from the denominator).
        events.add(event(200, LIVESTOCK_ID, ValidationEventKind.EXIT,
                BASE.plusSeconds(10 * 3600L), ValidationOutcome.MISS,
                L3Verdict.ALGORITHM, null, null, "FENCE_BREACH"));
        events.add(event(201, LIVESTOCK_ID, ValidationEventKind.EXIT,
                BASE.plusSeconds(11 * 3600L), ValidationOutcome.MISS,
                L3Verdict.STRUCTURAL_MISS, null, null, "FENCE_BREACH"));
        // 1 VOID exit must not affect duplicate rate or exits.
        events.add(event(202, LIVESTOCK_ID, ValidationEventKind.EXIT,
                BASE.plusSeconds(12 * 3600L), ValidationOutcome.VOID,
                L3Verdict.NONE, null, null, "FENCE_BREACH"));

        // Duplicate BREACH inside the first HIT window (not a false alarm).
        Alert duplicate = alert(3000, AlertType.FENCE_BREACH, BASE.plusSeconds(42));
        controlled.add(duplicate);
        allAlerts.add(duplicate);
        // 2 spontaneous false alarms outside every window.
        Alert spontaneous1 = alert(3001, AlertType.FENCE_BREACH, BASE.plusSeconds(1800));
        Alert spontaneous2 = alert(3002, AlertType.FENCE_BREACH, BASE.plusSeconds(5400));
        controlled.add(spontaneous1);
        controlled.add(spontaneous2);
        allAlerts.add(spontaneous1);
        allAlerts.add(spontaneous2);

        // 5 RETURN events. Each return clears the breach alert raised while the
        // animal was still outside (10 min earlier); 3 of them resolve within the
        // 90 s return window → 60%.
        for (int i = 0; i < 5; i++) {
            Instant occurred = BASE.plusSeconds((13 + i) * 3600L);
            events.add(event(300 + i, LIVESTOCK_ID, ValidationEventKind.RETURN, occurred,
                    ValidationOutcome.PENDING, L3Verdict.NONE, null, null, null));
            Alert returned = alert(3003 + i, AlertType.FENCE_BREACH,
                    occurred.minusSeconds(600));
            if (i < 3) {
                returned.setResolvedAt(occurred.plusSeconds(60));
                returned.setStatus(AlertStatus.AUTO_RESOLVED);
            }
            controlled.add(returned);
            allAlerts.add(returned);
        }

        // 8 natural alerts, 5 reviewed (4 FALSE + 1 TRUE) → coverage 62.5%.
        List<Alert> natural = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            Alert alert = alert(4000 + i, AlertType.FENCE_BREACH,
                    BASE.plusSeconds((18 + i) * 3600L));
            natural.add(alert);
            allAlerts.add(alert);
        }
        List<FenceValidationAlertReview> reviews = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            reviews.add(review(4000 + i, ReviewVerdict.FALSE));
        }
        reviews.add(review(4004, ReviewVerdict.TRUE));

        FenceValidationMetricsCalculator.Result result = FenceValidationMetricsCalculator.evaluate(
                new FenceValidationMetricsCalculator.Input(
                        events, controlled, allAlerts, natural, reviews,
                        new FenceValidationMetricsCalculator.Thresholds(95.0, 5.0, 2.0, 90, 10, 72),
                        7));

        assertThat(result.conclusion()).isEqualTo(FenceValidationMetricsCalculator.FAIL);
        assertThat(result.effectiveExits()).isEqualTo(11L);
        assertThat(result.hits()).isEqualTo(10L);
        assertThat(result.misses()).isEqualTo(2L);
        assertThat(result.structuralMisses()).isEqualTo(1L);
        assertThat(result.returns()).isEqualTo(5L);
        assertThat(result.naturalReviewCoverage()).isCloseTo(0.625, within(0.001));

        // 10 / (10 + 2 - 1) = 90.9091%
        assertMetric(result, FenceValidationMetricsCalculator.KEY_DETECT_RATE, 90.9091);
        assertMetric(result, FenceValidationMetricsCalculator.KEY_MISS_RATE, 9.0909);
        // 7 false alarms / 18 controlled alerts = 38.8889%
        assertMetric(result, FenceValidationMetricsCalculator.KEY_FALSE_ALARM_RATE, 38.8889);
        // 4 FALSE reviews / ceil(72/24) = 1.3333
        assertMetric(result, FenceValidationMetricsCalculator.KEY_FALSE_ALARMS_PER_DAY, 1.3333);
        // percentile_cont(0.95) over 5..50 → 47.75s
        assertMetric(result, FenceValidationMetricsCalculator.KEY_P95_LATENCY, 47.75);
        assertMetric(result, FenceValidationMetricsCalculator.KEY_RECOVERY_RATE, 60.0);
        assertMetric(result, FenceValidationMetricsCalculator.KEY_TYPE_ACCURACY, 90.0);
        // 1 duplicate EXIT / 12 exits = 8.3333%
        assertMetric(result, FenceValidationMetricsCalculator.KEY_DUPLICATE_RATE, 8.3333);

        assertThat(result.failed()).extracting(FenceValidationMetricsCalculator.FailedItem::key)
                .containsExactly(
                        FenceValidationMetricsCalculator.KEY_DETECT_RATE,
                        FenceValidationMetricsCalculator.KEY_FALSE_ALARM_RATE,
                        FenceValidationMetricsCalculator.KEY_RECOVERY_RATE,
                        FenceValidationMetricsCalculator.KEY_TYPE_ACCURACY);
        assertThat(result.insufficientReasons()).isEmpty();
    }

    // ── all MISS: detect rate 0, HIT=0 is insufficient ──────────────────────

    @Test
    void allMissYieldsZeroDetectRateAndInsufficientHits() {
        List<FenceValidationEvent> events = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            events.add(event(500 + i, LIVESTOCK_ID, ValidationEventKind.EXIT,
                    BASE.plusSeconds(i * 3600L), ValidationOutcome.MISS,
                    L3Verdict.ALGORITHM, null, null, "FENCE_BREACH"));
        }
        for (int i = 0; i < 5; i++) {
            events.add(event(600 + i, LIVESTOCK_ID, ValidationEventKind.RETURN,
                    BASE.plusSeconds((20 + i) * 3600L), ValidationOutcome.PENDING,
                    L3Verdict.NONE, null, null, null));
        }

        FenceValidationMetricsCalculator.Result result = evaluate(events, List.of(), List.of(),
                List.of(), List.of());

        assertThat(result.conclusion()).isEqualTo(FenceValidationMetricsCalculator.INSUFFICIENT_SAMPLE);
        assertMetric(result, FenceValidationMetricsCalculator.KEY_DETECT_RATE, 0.0);
        assertMetric(result, FenceValidationMetricsCalculator.KEY_MISS_RATE, 100.0);
        assertThat(result.insufficientReasons())
                .containsExactly(FenceValidationMetricsCalculator.REASON_HITS);
        assertThat(metric(result, FenceValidationMetricsCalculator.KEY_TYPE_ACCURACY).value())
                .isNull();
        assertThat(metric(result, FenceValidationMetricsCalculator.KEY_TYPE_ACCURACY)
                .insufficientSample()).isTrue();
        assertThat(result.failed()).isEmpty();
    }

    // ── all STRUCTURAL_MISS: detection denominator is zero ──────────────────

    @Test
    void allStructuralMissLeavesNoDetectRateDenominator() {
        List<FenceValidationEvent> events = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            events.add(event(700 + i, LIVESTOCK_ID, ValidationEventKind.EXIT,
                    BASE.plusSeconds(i * 3600L), ValidationOutcome.MISS,
                    L3Verdict.STRUCTURAL_MISS, null, null, "FENCE_BREACH"));
        }

        FenceValidationMetricsCalculator.Result result = evaluate(events, List.of(), List.of(),
                List.of(), List.of());

        assertThat(result.conclusion()).isEqualTo(FenceValidationMetricsCalculator.INSUFFICIENT_SAMPLE);
        assertThat(result.structuralMisses()).isEqualTo(12L);
        assertThat(result.effectiveExits()).isZero();
        assertThat(metric(result, FenceValidationMetricsCalculator.KEY_DETECT_RATE).value()).isNull();
        assertThat(metric(result, FenceValidationMetricsCalculator.KEY_DETECT_RATE)
                .insufficientSample()).isTrue();
        assertThat(result.insufficientReasons())
                .contains(FenceValidationMetricsCalculator.REASON_EFFECTIVE_EXITS,
                        FenceValidationMetricsCalculator.REASON_HITS);
    }

    // ── FAIL must not blame a metric that had no samples ────────────────────

    @Test
    void failedListExcludesMetricsJudgedInsufficientSample() {
        List<FenceValidationEvent> events = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            events.add(event(800 + i, LIVESTOCK_ID, ValidationEventKind.EXIT,
                    BASE.plusSeconds(i * 3600L), ValidationOutcome.HIT, null,
                    500L + i, 10, "FENCE_BREACH"));
            events.add(event(850 + i, LIVESTOCK_ID, ValidationEventKind.RETURN,
                    BASE.plusSeconds(i * 3600L + 120), ValidationOutcome.MISS, null,
                    null, null, null));
        }
        events.add(event(900, LIVESTOCK_ID, ValidationEventKind.EXIT,
                BASE.plusSeconds(12 * 3600L), ValidationOutcome.MISS, null, null, null,
                "FENCE_BREACH"));

        FenceValidationMetricsCalculator.Result result = evaluate(events, List.of(), List.of(),
                List.of(), List.of());

        assertThat(result.conclusion()).isEqualTo(FenceValidationMetricsCalculator.FAIL);
        assertThat(metric(result, FenceValidationMetricsCalculator.KEY_FALSE_ALARM_RATE)
                .insufficientSample()).isTrue();
        assertThat(result.failed())
                .extracting(FenceValidationMetricsCalculator.FailedItem::key)
                .doesNotContain(FenceValidationMetricsCalculator.KEY_FALSE_ALARM_RATE);
        assertThat(result.failed())
                .extracting(FenceValidationMetricsCalculator.FailedItem::key)
                .contains(FenceValidationMetricsCalculator.KEY_DETECT_RATE);
    }

    // ── empty session: every denominator is zero ───────────────────────────

    @Test
    void emptySessionReportsInsufficientSampleWithoutDividingByZero() {
        FenceValidationMetricsCalculator.Result result = evaluate(List.of(), List.of(), List.of(),
                List.of(), List.of());

        assertThat(result.conclusion()).isEqualTo(FenceValidationMetricsCalculator.INSUFFICIENT_SAMPLE);
        assertThat(result.metrics()).hasSize(8);
        for (FenceValidationMetricsCalculator.MetricItem item : result.metrics()) {
            if (FenceValidationMetricsCalculator.DIRECTION_REFERENCE.equals(item.direction())
                    || FenceValidationMetricsCalculator.UNIT_COUNT_PER_DAY.equals(item.unit())) {
                continue;
            }
            assertThat(item.value()).as(item.key()).isNull();
            assertThat(item.insufficientSample()).as(item.key()).isTrue();
            assertThat(item.met()).as(item.key()).isNull();
        }
        // A review-count rate has a defined denominator (>= 1 day): zero reviews → 0/day.
        assertMetric(result, FenceValidationMetricsCalculator.KEY_FALSE_ALARMS_PER_DAY, 0.0);
        assertThat(result.insufficientReasons())
                .containsExactly(FenceValidationMetricsCalculator.REASON_EFFECTIVE_EXITS,
                        FenceValidationMetricsCalculator.REASON_RETURNS,
                        FenceValidationMetricsCalculator.REASON_HITS);
    }

    // ── HIT present but zero controlled alerts: false-alarm denominator 0 ──

    @Test
    void noControlledAlertsLeavesFalseAlarmRateUndefined() {
        List<FenceValidationEvent> events = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            events.add(event(800 + i, LIVESTOCK_ID, ValidationEventKind.EXIT,
                    BASE.plusSeconds(i * 3600L), ValidationOutcome.HIT, L3Verdict.NONE,
                    900 + (long) i, 10, "FENCE_BREACH"));
        }
        for (int i = 0; i < 5; i++) {
            events.add(event(850 + i, LIVESTOCK_ID, ValidationEventKind.RETURN,
                    BASE.plusSeconds((20 + i) * 3600L), ValidationOutcome.PENDING,
                    L3Verdict.NONE, null, null, null));
        }

        FenceValidationMetricsCalculator.Result result = evaluate(events, List.of(), List.of(),
                List.of(), List.of());

        assertThat(metric(result, FenceValidationMetricsCalculator.KEY_FALSE_ALARM_RATE).value())
                .isNull();
        assertThat(metric(result, FenceValidationMetricsCalculator.KEY_FALSE_ALARM_RATE)
                .insufficientSample()).isTrue();
        // 10 HITs without any attributable alert → type accuracy 0%.
        assertMetric(result, FenceValidationMetricsCalculator.KEY_TYPE_ACCURACY, 0.0);
        assertThat(result.conclusion()).isEqualTo(FenceValidationMetricsCalculator.FAIL);
    }

    // ── helpers ─────────────────────────────────────────────────────────────

    private FenceValidationMetricsCalculator.Result evaluate(
            List<FenceValidationEvent> events,
            List<Alert> controlled,
            List<Alert> ruleAlerts,
            List<Alert> natural,
            List<FenceValidationAlertReview> reviews) {
        return FenceValidationMetricsCalculator.evaluate(
                new FenceValidationMetricsCalculator.Input(
                        events, controlled, ruleAlerts, natural, reviews,
                        FenceValidationMetricsCalculator.Thresholds.defaults(), 0));
    }

    private static FenceValidationMetricsCalculator.MetricItem metric(
            FenceValidationMetricsCalculator.Result result, String key) {
        return result.metrics().stream()
                .filter(item -> key.equals(item.key()))
                .findFirst()
                .orElseThrow();
    }

    private static void assertMetric(
            FenceValidationMetricsCalculator.Result result, String key, double expected) {
        assertThat(metric(result, key).value())
                .as(key)
                .isCloseTo(expected, within(0.01));
    }

    private static FenceValidationEvent event(
            long id, Long livestockId, ValidationEventKind kind, Instant occurredAt,
            ValidationOutcome outcome, L3Verdict l3Verdict, Long matchedAlertId,
            Integer latencySeconds, String expectedAlertType) {
        FenceValidationEvent event = new FenceValidationEvent();
        event.setId(id);
        event.setSessionId(SESSION_ID);
        event.setLivestockId(livestockId);
        event.setKind(kind);
        event.setOccurredAt(occurredAt);
        event.setWindowEndAt(occurredAt.plusSeconds(90));
        event.setExpectedAlertType(expectedAlertType);
        event.setOutcome(outcome);
        event.setL3Verdict(l3Verdict);
        event.setMatchedAlertId(matchedAlertId);
        event.setMatchedAt(matchedAlertId != null ? occurredAt.plusSeconds(latencySeconds) : null);
        event.setLatencySeconds(latencySeconds);
        return event;
    }

    private static Alert alert(long id, AlertType type, Instant createdAt) {
        Alert alert = new Alert(7L, LIVESTOCK_ID, 11L, type, Severity.WARNING, "test");
        alert.setId(id);
        alert.setSource("RULE");
        alert.setCreatedAt(createdAt);
        alert.setStatus(AlertStatus.ACTIVE);
        return alert;
    }

    private static FenceValidationAlertReview review(long alertId, ReviewVerdict verdict) {
        FenceValidationAlertReview review = new FenceValidationAlertReview();
        review.setSessionId(SESSION_ID);
        review.setAlertId(alertId);
        review.setVerdict(verdict);
        return review;
    }
}
