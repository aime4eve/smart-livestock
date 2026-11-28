package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.FenceValidationAlertReview;
import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.L3Verdict;
import com.smartlivestock.ranch.domain.model.ReviewVerdict;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure calculation of the eight pilot metrics and the tri-state conclusion
 * (spec §7.1 / §7.2). No Spring dependency: every input is a pre-loaded
 * domain collection, so the class is unit-testable with fixed fixtures.
 *
 * <p>Rates are expressed in percent (0-100), latency in seconds and the
 * daily false-alarm rate in alerts per calendar day. Percentile uses the
 * PostgreSQL {@code percentile_cont} interpolation semantics.</p>
 */
public final class FenceValidationMetricsCalculator {

    public static final String PASS = "PASS";
    public static final String FAIL = "FAIL";
    public static final String INSUFFICIENT_SAMPLE = "INSUFFICIENT_SAMPLE";

    public static final String KEY_DETECT_RATE = "detectRate";
    public static final String KEY_MISS_RATE = "missRate";
    public static final String KEY_FALSE_ALARM_RATE = "falseAlarmRate";
    public static final String KEY_FALSE_ALARMS_PER_DAY = "falseAlarmsPerDay";
    public static final String KEY_P95_LATENCY = "p95Latency";
    public static final String KEY_RECOVERY_RATE = "recoveryRate";
    public static final String KEY_TYPE_ACCURACY = "typeAccuracy";
    public static final String KEY_DUPLICATE_RATE = "duplicateRate";

    public static final String DIRECTION_GTE = "GTE";
    public static final String DIRECTION_LTE = "LTE";
    public static final String DIRECTION_REFERENCE = "REFERENCE";

    public static final String UNIT_PERCENT = "PERCENT";
    public static final String UNIT_SECONDS = "SECONDS";
    public static final String UNIT_COUNT_PER_DAY = "COUNT_PER_DAY";

    public static final String REASON_EFFECTIVE_EXITS = "effectiveExits";
    public static final String REASON_RETURNS = "returns";
    public static final String REASON_NATURAL_REVIEW_COVERAGE = "naturalReviewCoverage";
    public static final String REASON_HITS = "hits";

    static final long MIN_RETURNS = 5;
    static final double MIN_NATURAL_REVIEW_COVERAGE = 0.5;
    static final double RECOVERY_RATE_THRESHOLD = 90.0;
    static final double TYPE_ACCURACY_THRESHOLD = 95.0;
    static final double DUPLICATE_RATE_THRESHOLD = 10.0;
    static final String SOURCE_RULE = "RULE";

    private FenceValidationMetricsCalculator() {
    }

    /** Session thresholds, defaulted when a historical row has nulls. */
    public record Thresholds(
            double minDetectRate,
            double maxFalseAlarmRate,
            double maxFalseAlarmsPerDay,
            int maxLatencySeconds,
            int minControlledEvents,
            int observationHours) {

        public static Thresholds of(FenceValidationSession session) {
            return new Thresholds(
                    decimal(session.getMinDetectRate(), 95.0),
                    decimal(session.getMaxFalseAlarmRate(), 5.0),
                    decimal(session.getMaxFalseAlarmsPerDay(), 2.0),
                    integer(session.getMaxLatencySeconds(), 90),
                    integer(session.getMinControlledEvents(), 10),
                    integer(session.getObservationHours(), 72));
        }

        public static Thresholds defaults() {
            return new Thresholds(95.0, 5.0, 2.0, 90, 10, 72);
        }

        public long observationDays() {
            return Math.max(1L, (long) Math.ceil(observationHours / 24.0));
        }

        private static double decimal(BigDecimal value, double fallback) {
            return value != null ? value.doubleValue() : fallback;
        }

        private static int integer(Integer value, int fallback) {
            return value != null ? value : fallback;
        }
    }

    /**
     * Pre-loaded inputs.
     *
     * @param events           all session events (any outcome); VOID rows are ignored
     * @param controlledAlerts RULE FENCE_BREACH/FENCE_APPROACH alerts raised while RUNNING
     * @param ruleAlerts       every RULE FENCE_* alert of the validation window (superset
     *                         of controlled and natural alerts; used for duplicate/recovery)
     * @param naturalAlerts    RULE FENCE_* alerts attributed to this session while NATURAL
     *                         (the review queue, i.e. the natural review denominator)
     * @param reviews          all reviews of the session
     */
    public record Input(
            List<FenceValidationEvent> events,
            List<Alert> controlledAlerts,
            List<Alert> ruleAlerts,
            List<Alert> naturalAlerts,
            List<FenceValidationAlertReview> reviews,
            Thresholds thresholds,
            int datagenExcluded) {
    }

    public record MetricItem(
            String key,
            Double value,
            Double threshold,
            String direction,
            Boolean met,
            boolean insufficientSample,
            String unit) {
    }

    public record FailedItem(String key, Double actual, Double threshold, String direction) {
    }

    public record Result(
            String conclusion,
            List<MetricItem> metrics,
            List<FailedItem> failed,
            List<String> insufficientReasons,
            long effectiveExits,
            long hits,
            long misses,
            long structuralMisses,
            long returns,
            long reviewedNaturalAlerts,
            long naturalAlerts,
            double naturalReviewCoverage) {
    }

    public static Result evaluate(Input input) {
        List<FenceValidationEvent> events = input.events() != null ? input.events() : List.of();
        Thresholds thresholds = input.thresholds() != null ? input.thresholds() : Thresholds.defaults();
        List<Alert> controlledAlerts = ruleAlerts(input.controlledAlerts());
        List<Alert> ruleAlerts = ruleAlerts(input.ruleAlerts());
        List<FenceValidationAlertReview> reviews =
                input.reviews() != null ? input.reviews() : List.of();

        List<FenceValidationEvent> exits = events.stream()
                .filter(event -> !isVoid(event))
                .filter(event -> event.getKind() == ValidationEventKind.EXIT)
                .toList();
        long hits = exits.stream().filter(event -> event.getOutcome() == ValidationOutcome.HIT).count();
        long misses = exits.stream().filter(event -> event.getOutcome() == ValidationOutcome.MISS).count();
        long structuralMisses = exits.stream()
                .filter(event -> event.getOutcome() == ValidationOutcome.MISS)
                .filter(FenceValidationMetricsCalculator::isStructuralMiss)
                .count();
        long denominator = hits + misses - structuralMisses;
        long effectiveExits = exits.stream()
                .filter(event -> event.getOutcome() == ValidationOutcome.HIT
                        || (event.getOutcome() == ValidationOutcome.MISS && !isStructuralMiss(event)))
                .count();

        Double detectRate = denominator >= 1 ? percent(hits, denominator) : null;
        Double missRate = detectRate == null ? null : 100.0 - detectRate;

        Map<Long, Alert> alertsById = indexById(controlledAlerts, ruleAlerts);
        Set<Long> matchedAlertIds = new HashSet<>();
        for (FenceValidationEvent event : events) {
            if (!isVoid(event) && event.getMatchedAlertId() != null) {
                matchedAlertIds.add(event.getMatchedAlertId());
            }
        }
        List<FenceValidationEvent> hitExits = exits.stream()
                .filter(event -> event.getOutcome() == ValidationOutcome.HIT)
                .toList();

        long falseAlarms = controlledAlerts.stream()
                .filter(alert -> alert.getId() == null || !matchedAlertIds.contains(alert.getId()))
                .filter(alert -> !isSameWindowDuplicate(alert, hitExits))
                .count();
        Double falseAlarmRate = controlledAlerts.isEmpty()
                ? null : percent(falseAlarms, controlledAlerts.size());

        Set<Long> naturalAlertIds = new HashSet<>();
        if (input.naturalAlerts() != null) {
            for (Alert alert : input.naturalAlerts()) {
                if (alert.getId() != null) {
                    naturalAlertIds.add(alert.getId());
                }
            }
        }
        // Only the natural-observation queue feeds the daily false-alarm rate;
        // reviews collected during the controlled phase are not part of it.
        long falseReviews = reviews.stream()
                .filter(review -> review.getVerdict() == ReviewVerdict.FALSE)
                .filter(review -> review.getAlertId() == null || naturalAlertIds.contains(review.getAlertId()))
                .count();
        double falseAlarmsPerDay = falseReviews / (double) thresholds.observationDays();

        List<Integer> latencies = hitExits.stream()
                .map(FenceValidationEvent::getLatencySeconds)
                .filter(Objects::nonNull)
                .sorted()
                .toList();
        Double p95Latency = latencies.isEmpty() ? null : percentileCont(latencies, 0.95);

        List<FenceValidationEvent> returns = events.stream()
                .filter(event -> !isVoid(event))
                .filter(event -> event.getKind() == ValidationEventKind.RETURN)
                .sorted(Comparator.comparing(FenceValidationEvent::getOccurredAt,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        long recovered = returns.stream().filter(event -> isRecovered(event, ruleAlerts)).count();
        Double recoveryRate = returns.isEmpty() ? null : percent(recovered, returns.size());

        long typeCorrect = hitExits.stream()
                .filter(event -> {
                    Alert alert = alertsById.get(event.getMatchedAlertId());
                    return alert != null && alert.getType() != null
                            && event.getExpectedAlertType() != null
                            && event.getExpectedAlertType().equals(alert.getType().name());
                })
                .count();
        Double typeAccuracy = hits == 0 ? null : percent(typeCorrect, hits);

        long duplicateExits = exits.stream()
                .filter(event -> countBreachInWindow(event, ruleAlerts) >= 2)
                .count();
        Double duplicateRate = exits.isEmpty() ? null : percent(duplicateExits, exits.size());

        List<MetricItem> metrics = List.of(
                new MetricItem(KEY_DETECT_RATE, detectRate, thresholds.minDetectRate(),
                        DIRECTION_GTE, metAtLeast(detectRate, thresholds.minDetectRate(), denominator < 1),
                        denominator < 1, UNIT_PERCENT),
                new MetricItem(KEY_MISS_RATE, missRate, null, DIRECTION_REFERENCE, null,
                        detectRate == null, UNIT_PERCENT),
                new MetricItem(KEY_FALSE_ALARM_RATE, falseAlarmRate, thresholds.maxFalseAlarmRate(),
                        DIRECTION_LTE, metAtMost(falseAlarmRate, thresholds.maxFalseAlarmRate(),
                        controlledAlerts.isEmpty()),
                        controlledAlerts.isEmpty(), UNIT_PERCENT),
                new MetricItem(KEY_FALSE_ALARMS_PER_DAY, falseAlarmsPerDay,
                        thresholds.maxFalseAlarmsPerDay(), DIRECTION_LTE,
                        falseAlarmsPerDay <= thresholds.maxFalseAlarmsPerDay(), false, UNIT_COUNT_PER_DAY),
                new MetricItem(KEY_P95_LATENCY, p95Latency, (double) thresholds.maxLatencySeconds(),
                        DIRECTION_LTE, metAtMost(p95Latency, thresholds.maxLatencySeconds(),
                        latencies.isEmpty()), latencies.isEmpty(), UNIT_SECONDS),
                new MetricItem(KEY_RECOVERY_RATE, recoveryRate, RECOVERY_RATE_THRESHOLD, DIRECTION_GTE,
                        metAtLeast(recoveryRate, RECOVERY_RATE_THRESHOLD, returns.isEmpty()),
                        returns.isEmpty(), UNIT_PERCENT),
                new MetricItem(KEY_TYPE_ACCURACY, typeAccuracy, TYPE_ACCURACY_THRESHOLD, DIRECTION_GTE,
                        metAtLeast(typeAccuracy, TYPE_ACCURACY_THRESHOLD, hits == 0), hits == 0,
                        UNIT_PERCENT),
                new MetricItem(KEY_DUPLICATE_RATE, duplicateRate, DUPLICATE_RATE_THRESHOLD,
                        DIRECTION_LTE, metAtMost(duplicateRate, DUPLICATE_RATE_THRESHOLD, exits.isEmpty()),
                        exits.isEmpty(), UNIT_PERCENT));

        long naturalAlerts = input.naturalAlerts() != null ? input.naturalAlerts().size() : 0;
        long reviewedNaturalAlerts = reviews.stream()
                .filter(review -> review.getAlertId() != null && naturalAlertIds.contains(review.getAlertId()))
                .count();
        double naturalReviewCoverage = naturalAlerts == 0
                ? 1.0 : reviewedNaturalAlerts / (double) naturalAlerts;

        List<String> insufficientReasons = new ArrayList<>();
        if (effectiveExits < thresholds.minControlledEvents() || effectiveExits < 1) {
            insufficientReasons.add(REASON_EFFECTIVE_EXITS);
        }
        if (returns.size() < MIN_RETURNS) {
            insufficientReasons.add(REASON_RETURNS);
        }
        if (naturalReviewCoverage < MIN_NATURAL_REVIEW_COVERAGE) {
            insufficientReasons.add(REASON_NATURAL_REVIEW_COVERAGE);
        }
        if (hits == 0) {
            insufficientReasons.add(REASON_HITS);
        }

        String conclusion;
        List<FailedItem> failed = new ArrayList<>();
        if (!insufficientReasons.isEmpty()) {
            conclusion = INSUFFICIENT_SAMPLE;
        } else {
            for (MetricItem metric : metrics) {
                // A metric without enough samples judges nothing: keep it out of the
                // failed list so the report never says "— % over by 5 pts".
                if (metric.threshold() != null
                        && !metric.insufficientSample()
                        && !Boolean.TRUE.equals(metric.met())) {
                    failed.add(new FailedItem(metric.key(), metric.value(), metric.threshold(),
                            metric.direction()));
                }
            }
            conclusion = failed.isEmpty() ? PASS : FAIL;
        }

        return new Result(conclusion, metrics, failed, insufficientReasons, effectiveExits, hits, misses,
                structuralMisses, returns.size(), reviewedNaturalAlerts, naturalAlerts,
                naturalReviewCoverage);
    }

    private static List<Alert> ruleAlerts(List<Alert> alerts) {
        if (alerts == null || alerts.isEmpty()) {
            return List.of();
        }
        return alerts.stream()
                .filter(Objects::nonNull)
                .filter(alert -> SOURCE_RULE.equals(alert.getSource()))
                .toList();
    }

    private static Map<Long, Alert> indexById(List<Alert> controlled, List<Alert> ruleAlerts) {
        Map<Long, Alert> byId = new HashMap<>();
        for (Alert alert : controlled) {
            if (alert.getId() != null) {
                byId.put(alert.getId(), alert);
            }
        }
        for (Alert alert : ruleAlerts) {
            if (alert.getId() != null) {
                byId.putIfAbsent(alert.getId(), alert);
            }
        }
        return byId;
    }

    private static boolean isVoid(FenceValidationEvent event) {
        return event == null || event.getOutcome() == ValidationOutcome.VOID;
    }

    private static boolean isStructuralMiss(FenceValidationEvent event) {
        return event.getL3Verdict() == L3Verdict.STRUCTURAL_MISS;
    }

    private static boolean isSameWindowDuplicate(Alert alert, List<FenceValidationEvent> hitExits) {
        if (alert.getCreatedAt() == null) {
            return false;
        }
        for (FenceValidationEvent hit : hitExits) {
            if (hit.getOccurredAt() == null || hit.getWindowEndAt() == null) {
                continue;
            }
            if (!Objects.equals(hit.getLivestockId(), alert.getLivestockId())) {
                continue;
            }
            if (!alert.getCreatedAt().isBefore(hit.getOccurredAt())
                    && !alert.getCreatedAt().isAfter(hit.getWindowEndAt())) {
                return true;
            }
        }
        return false;
    }

    private static long countBreachInWindow(FenceValidationEvent event, List<Alert> ruleAlerts) {
        if (event.getOccurredAt() == null || event.getWindowEndAt() == null) {
            return 0L;
        }
        return ruleAlerts.stream()
                .filter(alert -> alert.getType() == AlertType.FENCE_BREACH)
                .filter(alert -> Objects.equals(alert.getLivestockId(), event.getLivestockId()))
                .filter(alert -> alert.getCreatedAt() != null
                        && !alert.getCreatedAt().isBefore(event.getOccurredAt())
                        && !alert.getCreatedAt().isAfter(event.getWindowEndAt()))
                .count();
    }

    /**
     * A RETURN confirms recovery when the breach alert that was raised while the
     * animal was still outside gets resolved no later than the end of the return
     * window. Looking for alerts created <em>inside</em> the window would always
     * miss them: the alert predates the return.
     */
    private static boolean isRecovered(FenceValidationEvent event, List<Alert> ruleAlerts) {
        if (event.getOccurredAt() == null || event.getWindowEndAt() == null) {
            return false;
        }
        Alert breach = ruleAlerts.stream()
                .filter(alert -> alert.getType() == AlertType.FENCE_BREACH)
                .filter(alert -> Objects.equals(alert.getLivestockId(), event.getLivestockId()))
                .filter(alert -> alert.getCreatedAt() != null
                        && !alert.getCreatedAt().isAfter(event.getOccurredAt()))
                .max(Comparator.comparing(Alert::getCreatedAt))
                .orElse(null);
        if (breach == null) {
            return false;
        }
        if (breach.getResolvedAt() != null) {
            return !breach.getResolvedAt().isAfter(event.getWindowEndAt());
        }
        return breach.getStatus() != null && breach.getStatus() != AlertStatus.ACTIVE;
    }

    private static Boolean metAtLeast(Double value, double threshold, boolean insufficient) {
        if (insufficient || value == null) {
            return null;
        }
        return value >= threshold - 1e-9;
    }

    private static Boolean metAtMost(Double value, double threshold, boolean insufficient) {
        if (insufficient || value == null) {
            return null;
        }
        return value <= threshold + 1e-9;
    }

    private static double percent(long numerator, long denominator) {
        return denominator == 0 ? 0.0 : numerator * 100.0 / denominator;
    }

    /** PostgreSQL {@code percentile_cont} linear interpolation over a sorted list. */
    static double percentileCont(List<Integer> sorted, double percentile) {
        int size = sorted.size();
        if (size == 1) {
            return sorted.get(0);
        }
        double rank = percentile * (size - 1);
        int lower = (int) Math.floor(rank);
        int upper = (int) Math.ceil(rank);
        if (lower == upper) {
            return sorted.get(lower);
        }
        double weight = rank - lower;
        return sorted.get(lower) + weight * (sorted.get(upper) - sorted.get(lower));
    }
}
