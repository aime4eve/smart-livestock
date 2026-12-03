package com.smartlivestock.ranch.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.dto.FenceValidationAlertReviewDto;
import com.smartlivestock.ranch.application.dto.FenceValidationAlertReviewRequest;
import com.smartlivestock.ranch.application.dto.FenceValidationCompareDto;
import com.smartlivestock.ranch.application.dto.FenceValidationConclusionSnapshot;
import com.smartlivestock.ranch.application.dto.FenceValidationReportDto;
import com.smartlivestock.ranch.application.dto.FenceValidationSessionAlertDto;
import com.smartlivestock.ranch.application.dto.FenceValidationSessionDto;
import com.smartlivestock.ranch.application.dto.ReadinessCheckDto;
import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertType;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceValidationAlertReview;
import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.L3Verdict;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.ReviewVerdict;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationAlertReviewRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationEventRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationSessionRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceValidationMetricsCalculator;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.common.MessageResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Report, CSV export, natural-alert review and cross-session comparison for the
 * fence-validation pilot (spec §5.2 #9/#14/#15/#17, §7). Metrics come from the
 * frozen {@code conclusion_snapshot} when present and fall back to a live
 * computation for historical rows that predate the snapshot.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FenceValidationReportService {

    public static final int MAX_CSV_ROWS = 10_000;

    private static final List<AlertType> FENCE_ALERT_TYPES =
            List.of(AlertType.FENCE_BREACH, AlertType.FENCE_APPROACH);
    private static final String SOURCE_RULE = "RULE";
    private static final String SOURCE_DATAGEN = "DATAGEN";
    private static final String UTF8_BOM = "\uFEFF";
    private static final String CSV_LINE_END = "\r\n";
    private static final DateTimeFormatter CSV_TIME = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private static final List<String> METRIC_KEYS = List.of(
            FenceValidationMetricsCalculator.KEY_DETECT_RATE,
            FenceValidationMetricsCalculator.KEY_MISS_RATE,
            FenceValidationMetricsCalculator.KEY_FALSE_ALARM_RATE,
            FenceValidationMetricsCalculator.KEY_FALSE_ALARMS_PER_DAY,
            FenceValidationMetricsCalculator.KEY_P95_LATENCY,
            FenceValidationMetricsCalculator.KEY_RECOVERY_RATE,
            FenceValidationMetricsCalculator.KEY_TYPE_ACCURACY,
            FenceValidationMetricsCalculator.KEY_DUPLICATE_RATE);

    private final FenceValidationSessionRepository sessionRepository;
    private final FenceValidationEventRepository eventRepository;
    private final FenceValidationAlertReviewRepository reviewRepository;
    private final AlertRepository alertRepository;
    private final FenceRepository fenceRepository;
    private final LivestockRepository livestockRepository;
    private final ObjectMapper objectMapper;
    private final MessageResolver messageResolver;

    /** Streamed CSV payload plus the download filename. */
    public record CsvExport(byte[] body, String filename) {
    }

    // ── report ──

    @Transactional(readOnly = true)
    public FenceValidationReportDto report(Long farmId, Long sessionId) {
        FenceValidationSession session = requireSession(farmId, sessionId);
        FenceValidationConclusionSnapshot stored = readSnapshot(session.getConclusionSnapshot());
        boolean fromSnapshot = stored != null;
        FenceValidationConclusionSnapshot snapshot = fromSnapshot ? stored : computeSnapshot(session);

        List<FenceValidationEvent> events = eventRepository.findBySessionId(sessionId);
        List<Alert> ruleAlerts = loadRuleAlerts(session);
        List<FenceValidationAlertReview> reviews = reviewRepository.findBySessionId(sessionId);

        Map<Long, Alert> alertById = new HashMap<>();
        for (Alert alert : ruleAlerts) {
            if (alert.getId() != null) {
                alertById.put(alert.getId(), alert);
            }
        }
        Map<Long, String> reviewByAlert = new HashMap<>();
        for (FenceValidationAlertReview review : reviews) {
            if (review.getAlertId() != null && review.getVerdict() != null) {
                reviewByAlert.put(review.getAlertId(), review.getVerdict().name());
            }
        }

        boolean aborted = session.getStatus() == ValidationSessionStatus.ABORTED;
        return new FenceValidationReportDto(
                sessionDto(session),
                participants(session),
                forced(session),
                aborted,
                aborted ? null : snapshot.conclusion(),
                snapshot.metrics() != null ? snapshot.metrics() : List.of(),
                snapshot.failed() != null ? snapshot.failed() : List.of(),
                snapshot.insufficientReasons() != null ? snapshot.insufficientReasons() : List.of(),
                snapshot.datagenExcluded(),
                snapshot.window() != null ? snapshot.window() : window(session),
                eventDetails(events, alertById, reviewByAlert),
                fromSnapshot);
    }

    // ── CSV export ──

    @Transactional(readOnly = true)
    public CsvExport exportCsv(Long farmId, Long sessionId, Locale locale) {
        FenceValidationReportDto report = report(farmId, sessionId);
        List<FenceValidationReportDto.EventDetail> details = report.events();
        if (details.size() > MAX_CSV_ROWS) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.fenceValidation.exportTooLarge", new Object[]{MAX_CSV_ROWS});
        }
        StringBuilder csv = new StringBuilder(UTF8_BOM);
        appendRow(csv,
                msg("fenceValidation.csv.header.eventTime", locale),
                msg("fenceValidation.csv.header.round", locale),
                msg("fenceValidation.csv.header.livestock", locale),
                msg("fenceValidation.csv.header.truth", locale),
                msg("fenceValidation.csv.header.matchedAlert", locale),
                msg("fenceValidation.csv.header.outcome", locale),
                msg("fenceValidation.csv.header.latency", locale),
                msg("fenceValidation.csv.header.structuralMiss", locale),
                msg("fenceValidation.csv.header.review", locale),
                msg("fenceValidation.csv.header.note", locale));

        List<FenceValidationReportDto.EventDetail> ascending = new ArrayList<>(details);
        Collections.reverse(ascending);
        for (FenceValidationReportDto.EventDetail detail : ascending) {
            appendRow(csv,
                    detail.occurredAt() != null ? CSV_TIME.format(detail.occurredAt()) : "",
                    Integer.toString(detail.round()),
                    detail.livestockId() != null ? detail.livestockId().toString() : "",
                    nullSafe(detail.kind()),
                    detail.matchedAlertId() != null ? detail.matchedAlertId().toString() : "",
                    nullSafe(detail.outcome()),
                    detail.latencySeconds() != null ? detail.latencySeconds().toString() : "",
                    yesNo(L3Verdict.STRUCTURAL_MISS.name().equals(detail.l3Verdict()), locale),
                    nullSafe(detail.reviewVerdict()),
                    nullSafe(detail.note()));
        }

        csv.append(CSV_LINE_END);
        appendRow(csv,
                msg("fenceValidation.csv.summary.metric", locale),
                msg("fenceValidation.csv.summary.value", locale),
                msg("fenceValidation.csv.summary.threshold", locale),
                msg("fenceValidation.csv.summary.result", locale));
        for (FenceValidationMetricsCalculator.MetricItem metric : report.metrics()) {
            appendRow(csv,
                    msg("fenceValidation.metric." + metric.key(), locale),
                    metricValue(metric.value(), metric.unit()),
                    metricValue(metric.threshold(), metric.unit()),
                    metricResult(metric, locale));
        }

        String filename = "fence-validation-" + sessionId + ".csv";
        return new CsvExport(csv.toString().getBytes(StandardCharsets.UTF_8), filename);
    }

    // ── alert review ──

    @Transactional
    public FenceValidationAlertReviewDto reviewAlert(Long farmId, Long sessionId,
                                                     FenceValidationAlertReviewRequest request,
                                                     Long reviewedBy) {
        requireSession(farmId, sessionId);
        if (request == null || request.alertId() == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceValidation.alertIdRequired");
        }
        Alert alert = alertRepository.findById(request.alertId())
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "error.fenceValidation.alertNotFound", new Object[]{request.alertId()}));
        if (!Objects.equals(alert.getValidationSessionId(), sessionId)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceValidation.alertNotInSession");
        }
        if (!SOURCE_RULE.equals(alert.getSource())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceValidation.alertNotRule");
        }
        ReviewVerdict verdict = parseVerdict(request.verdict());

        FenceValidationAlertReview review = reviewRepository
                .findBySessionIdAndAlertId(sessionId, request.alertId())
                .orElseGet(FenceValidationAlertReview::new);
        review.setSessionId(sessionId);
        review.setAlertId(request.alertId());
        review.setVerdict(verdict);
        review.setNote(request.note());
        review.setReviewedBy(reviewedBy);
        review.setReviewedAt(Instant.now());
        return FenceValidationAlertReviewDto.of(reviewRepository.save(review));
    }

    /**
     * Session-scoped alert list for the L2 review panel. Reviews are joined in
     * by alert id so the app can render the saved verdict without a second call
     * (spec §6.6).
     */
    @Transactional(readOnly = true)
    public List<FenceValidationSessionAlertDto> sessionAlerts(Long farmId, Long sessionId) {
        requireSession(farmId, sessionId);
        Map<Long, FenceValidationAlertReview> reviews = reviewRepository
                .findBySessionId(sessionId).stream()
                .collect(Collectors.toMap(FenceValidationAlertReview::getAlertId, r -> r, (a, b) -> a));
        List<Alert> alerts = alertRepository.findByValidationSessionId(sessionId);
        Map<Long, String> codes = livestockCodes(alerts);
        return alerts.stream()
                .map(alert -> FenceValidationSessionAlertDto.of(
                        alert, reviews.get(alert.getId()), codes.get(alert.getLivestockId())))
                .toList();
    }

    // ── compare ──

    @Transactional(readOnly = true)
    public FenceValidationCompareDto compare(Long farmId, Long sessionA, Long sessionB) {
        if (sessionA == null || sessionB == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.fenceValidation.compareParamsRequired");
        }
        FenceValidationSession a = requireSession(farmId, sessionA);
        FenceValidationSession b = requireSession(farmId, sessionB);
        FenceValidationConclusionSnapshot snapshotA = snapshotOrCompute(a);
        FenceValidationConclusionSnapshot snapshotB = snapshotOrCompute(b);

        Map<String, Double> valuesA = metricValues(snapshotA);
        Map<String, Double> valuesB = metricValues(snapshotB);
        List<FenceValidationCompareDto.MetricComparison> metrics = new ArrayList<>();
        for (String key : METRIC_KEYS) {
            Double left = valuesA.get(key);
            Double right = valuesB.get(key);
            metrics.add(new FenceValidationCompareDto.MetricComparison(
                    key, left, right, left != null && right != null ? right - left : null));
        }
        String conclusionA = a.getStatus() == ValidationSessionStatus.ABORTED
                ? null : snapshotA.conclusion();
        String conclusionB = b.getStatus() == ValidationSessionStatus.ABORTED
                ? null : snapshotB.conclusion();
        return new FenceValidationCompareDto(
                sessionA,
                sessionB,
                conclusionA,
                conclusionB,
                !Objects.equals(conclusionA, conclusionB),
                metrics,
                new FenceValidationCompareDto.Flags(
                        !Objects.equals(fenceIdentity(a), fenceIdentity(b)),
                        forced(a) || forced(b)));
    }

    // ── snapshot ──

    /**
     * Computes the eight metrics and the tri-state conclusion for the current data.
     * Also called by {@link FenceValidationApplicationService#complete} to freeze the
     * conclusion; the caller serialises the returned snapshot.
     */
    public FenceValidationConclusionSnapshot computeSnapshot(FenceValidationSession session) {
        Instant from = session.getStartedAt();
        Instant to = session.getCompletedAt() != null ? session.getCompletedAt() : Instant.now();
        List<Alert> windowAlerts = loadWindowAlerts(session, from, to);
        List<Alert> ruleAlerts = windowAlerts.stream()
                .filter(alert -> SOURCE_RULE.equals(alert.getSource()))
                .toList();
        int datagenExcluded = (int) windowAlerts.stream()
                .filter(alert -> SOURCE_DATAGEN.equals(alert.getSource()))
                .count();

        // Never fall back to the completion instant: that would leak natural-observation
        // alerts into the controlled false-alarm numerator.
        Instant controlledEnd = session.getControlledEndedAt() != null
                ? session.getControlledEndedAt()
                : (session.getNaturalStartedAt() != null ? session.getNaturalStartedAt() : to);
        List<Alert> controlledAlerts = ruleAlerts.stream()
                .filter(alert -> within(alert.getCreatedAt(), from, controlledEnd))
                .toList();
        List<Alert> naturalAlerts = naturalAlerts(session, ruleAlerts, to);
        List<FenceValidationAlertReview> reviews = reviewRepository.findBySessionId(session.getId());

        FenceValidationMetricsCalculator.Result result = FenceValidationMetricsCalculator.evaluate(
                new FenceValidationMetricsCalculator.Input(
                        eventRepository.findBySessionId(session.getId()),
                        controlledAlerts,
                        ruleAlerts,
                        naturalAlerts,
                        reviews,
                        FenceValidationMetricsCalculator.Thresholds.of(session),
                        datagenExcluded));

        return new FenceValidationConclusionSnapshot(
                result.conclusion(),
                result.metrics(),
                result.failed(),
                result.insufficientReasons(),
                datagenExcluded,
                forced(session),
                session.getObservationHours(),
                window(session),
                new FenceValidationConclusionSnapshot.Counts(
                        result.effectiveExits(),
                        result.hits(),
                        result.misses(),
                        result.structuralMisses(),
                        result.returns(),
                        result.reviewedNaturalAlerts(),
                        result.naturalAlerts(),
                        result.naturalReviewCoverage()));
    }

    /** Reads a persisted snapshot; returns {@code null} for missing or unreadable JSON. */
    public FenceValidationConclusionSnapshot readSnapshot(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, FenceValidationConclusionSnapshot.class);
        } catch (JsonProcessingException ex) {
            log.warn("Unreadable fence validation conclusion snapshot: {}", ex.getMessage());
            return null;
        }
    }

    // ── helpers ──

    private FenceValidationSession requireSession(Long farmId, Long sessionId) {
        return sessionRepository.findByIdAndFarmId(sessionId, farmId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "error.fenceValidation.notFound", new Object[]{sessionId}));
    }

    private FenceValidationConclusionSnapshot snapshotOrCompute(FenceValidationSession session) {
        FenceValidationConclusionSnapshot stored = readSnapshot(session.getConclusionSnapshot());
        return stored != null ? stored : computeSnapshot(session);
    }

    private List<Alert> loadWindowAlerts(FenceValidationSession session, Instant from, Instant to) {
        if (from == null || to == null || to.isBefore(from)) {
            return List.of();
        }
        List<Long> participants = session.getParticipantLivestockIds();
        if (participants == null || participants.isEmpty()) {
            return List.of();
        }
        return alertRepository.findFenceValidationAlerts(
                session.getFarmId(), session.getSiteFenceId(), participants,
                FENCE_ALERT_TYPES, from, to);
    }

    private List<Alert> loadRuleAlerts(FenceValidationSession session) {
        Instant from = session.getStartedAt();
        Instant to = session.getCompletedAt() != null ? session.getCompletedAt() : Instant.now();
        return loadWindowAlerts(session, from, to).stream()
                .filter(alert -> SOURCE_RULE.equals(alert.getSource()))
                .toList();
    }

    private List<Alert> naturalAlerts(FenceValidationSession session, List<Alert> ruleAlerts, Instant to) {
        Instant naturalStart = session.getNaturalStartedAt();
        if (naturalStart == null) {
            return List.of();
        }
        return ruleAlerts.stream()
                .filter(alert -> Objects.equals(alert.getValidationSessionId(), session.getId()))
                .filter(alert -> within(alert.getCreatedAt(), naturalStart, to))
                .toList();
    }

    private boolean within(Instant value, Instant from, Instant to) {
        return value != null && from != null && to != null
                && !value.isBefore(from) && !value.isAfter(to);
    }

    private ReadinessCheckDto readReadiness(FenceValidationSession session) {
        String json = session.getReadinessSnapshot();
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, ReadinessCheckDto.class);
        } catch (JsonProcessingException ex) {
            log.warn("Unreadable fence validation readiness snapshot: {}", ex.getMessage());
            return null;
        }
    }

    private boolean forced(FenceValidationSession session) {
        ReadinessCheckDto readiness = readReadiness(session);
        return readiness != null && Boolean.TRUE.equals(readiness.forced());
    }

    /**
     * Fence identity for cross-session compare. Once the fence is deleted the
     * live FK is null, so the original-id snapshot is the stable identity.
     */
    private static Long fenceIdentity(FenceValidationSession session) {
        return session.getSiteFenceOriginalId() != null
                ? session.getSiteFenceOriginalId()
                : session.getSiteFenceId();
    }

    private FenceValidationSessionDto sessionDto(FenceValidationSession session) {
        long controlledRounds = eventRepository.countBySessionIdAndKindAndOutcomeNot(
                session.getId(), ValidationEventKind.EXIT, ValidationOutcome.VOID);
        long validExits = eventRepository.countValidControlledExits(session.getId());
        return FenceValidationSessionDto.of(session, fenceName(session),
                readReadiness(session), controlledRounds, validExits);
    }

    private String fenceName(FenceValidationSession session) {
        Long fenceId = session.getSiteFenceId();
        if (fenceId != null) {
            String live = fenceRepository.findById(fenceId).map(Fence::getName).orElse(null);
            if (live != null) {
                return live;
            }
        }
        // The fence was deleted: fall back to the creation-time snapshot.
        return session.getSiteFenceName();
    }

    /** Livestock codes for the alerts of one session, so the review list shows ear tags. */
    private Map<Long, String> livestockCodes(List<Alert> alerts) {
        List<Long> ids = alerts.stream()
                .map(Alert::getLivestockId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> codes = new HashMap<>();
        for (Livestock livestock : livestockRepository.findAllByIdIn(ids)) {
            if (livestock.getId() != null) {
                codes.put(livestock.getId(), livestock.getLivestockCode());
            }
        }
        return codes;
    }

    private List<FenceValidationReportDto.Participant> participants(FenceValidationSession session) {
        List<Long> ids = session.getParticipantLivestockIds();
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        Map<Long, String> codes = new HashMap<>();
        for (Livestock livestock : livestockRepository.findAllByIdIn(ids)) {
            if (livestock.getId() != null) {
                codes.put(livestock.getId(), livestock.getLivestockCode());
            }
        }
        List<FenceValidationReportDto.Participant> participants = new ArrayList<>(ids.size());
        for (Long id : ids) {
            participants.add(new FenceValidationReportDto.Participant(id, codes.get(id)));
        }
        return participants;
    }

    private List<FenceValidationReportDto.EventDetail> eventDetails(
            List<FenceValidationEvent> events,
            Map<Long, Alert> alertById,
            Map<Long, String> reviewByAlert) {
        List<FenceValidationEvent> ordered = events.stream()
                .filter(Objects::nonNull)
                .sorted(Comparator
                        .comparing(FenceValidationEvent::getOccurredAt,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(FenceValidationEvent::getId,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        List<FenceValidationReportDto.EventDetail> ascending = new ArrayList<>(ordered.size());
        int round = 0;
        for (FenceValidationEvent event : ordered) {
            // A voided EXIT never counts as a controlled round (spec §7.1 excludes VOID).
            if (event.getKind() == ValidationEventKind.EXIT
                    && event.getOutcome() != ValidationOutcome.VOID) {
                round++;
            }
            Alert matched = event.getMatchedAlertId() != null
                    ? alertById.get(event.getMatchedAlertId()) : null;
            ascending.add(new FenceValidationReportDto.EventDetail(
                    event.getId(),
                    toOffset(event.getOccurredAt()),
                    Math.max(round, 1),
                    event.getLivestockId(),
                    event.getKind() != null ? event.getKind().name() : null,
                    event.getOutcome() != null ? event.getOutcome().name() : null,
                    event.getMatchedAlertId(),
                    matched != null && matched.getType() != null ? matched.getType().name() : null,
                    event.getLatencySeconds(),
                    event.getL3Verdict() != null ? event.getL3Verdict().name() : null,
                    event.getMatchedAlertId() != null ? reviewByAlert.get(event.getMatchedAlertId()) : null,
                    note(event)));
        }
        Collections.reverse(ascending);
        return ascending;
    }

    private String note(FenceValidationEvent event) {
        if (event.getVoidReason() != null && !event.getVoidReason().isBlank()) {
            return event.getVoidReason();
        }
        return event.getL3Note();
    }

    private FenceValidationConclusionSnapshot.Window window(FenceValidationSession session) {
        return new FenceValidationConclusionSnapshot.Window(
                toOffset(session.getStartedAt()),
                toOffset(session.getControlledEndedAt()),
                toOffset(session.getNaturalStartedAt()),
                toOffset(session.getCompletedAt()));
    }

    private static OffsetDateTime toOffset(Instant instant) {
        return instant != null ? OffsetDateTime.ofInstant(instant, ZoneOffset.UTC) : null;
    }

    private Map<String, Double> metricValues(FenceValidationConclusionSnapshot snapshot) {
        Map<String, Double> values = new HashMap<>();
        if (snapshot.metrics() == null) {
            return values;
        }
        for (FenceValidationMetricsCalculator.MetricItem metric : snapshot.metrics()) {
            values.put(metric.key(), metric.value());
        }
        return values;
    }

    private ReviewVerdict parseVerdict(String verdict) {
        if (verdict != null) {
            try {
                return ReviewVerdict.valueOf(verdict.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // falls through to the 400 below
            }
        }
        throw new ApiException(ErrorCode.VALIDATION_ERROR,
                "error.fenceValidation.reviewVerdictInvalid");
    }

    private String msg(String key, Locale locale) {
        return messageResolver.resolve(key, null, locale);
    }

    private String metricValue(Double value, String unit) {
        if (value == null) {
            return "";
        }
        String formatted = String.format(Locale.ROOT, "%.2f", value);
        return FenceValidationMetricsCalculator.UNIT_PERCENT.equals(unit) ? formatted + "%" : formatted;
    }

    private String metricResult(FenceValidationMetricsCalculator.MetricItem metric, Locale locale) {
        if (metric.insufficientSample()) {
            return msg("fenceValidation.csv.result.insufficient", locale);
        }
        if (metric.met() == null) {
            return msg("fenceValidation.csv.result.reference", locale);
        }
        return msg(metric.met()
                ? "fenceValidation.csv.result.met" : "fenceValidation.csv.result.notMet", locale);
    }

    private String yesNo(boolean value, Locale locale) {
        return msg(value ? "fenceValidation.boolean.yes" : "fenceValidation.boolean.no", locale);
    }

    private static String nullSafe(String value) {
        return value != null ? value : "";
    }

    private void appendRow(StringBuilder csv, String... fields) {
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                csv.append(',');
            }
            csv.append(escape(fields[i]));
        }
        csv.append(CSV_LINE_END);
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        if (value.indexOf(',') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            return '"' + value.replace("\"", "\"\"") + '"';
        }
        return value;
    }
}
