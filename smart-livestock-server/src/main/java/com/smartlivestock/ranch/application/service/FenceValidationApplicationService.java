package com.smartlivestock.ranch.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.ranch.application.dto.ActiveSessionDto;
import com.smartlivestock.ranch.application.dto.CreateFenceValidationSessionRequest;
import com.smartlivestock.ranch.application.dto.FenceValidationConclusionSnapshot;
import com.smartlivestock.ranch.application.dto.FenceValidationSessionDto;
import com.smartlivestock.ranch.application.dto.PatchFenceValidationSessionRequest;
import com.smartlivestock.ranch.application.dto.ReadinessCheckDto;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.Livestock;
import com.smartlivestock.ranch.domain.model.ValidationEventKind;
import com.smartlivestock.ranch.domain.model.ValidationOutcome;
import com.smartlivestock.ranch.domain.model.ValidationSessionStatus;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationEventRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationSessionRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.service.FenceValidationMetricsCalculator;
import com.smartlivestock.ranch.domain.service.FenceValidationReadinessChecker;
import com.smartlivestock.ranch.domain.service.FenceValidationTimeoutSweeper;
import com.smartlivestock.ranch.domain.service.ReadinessCheckResult;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.common.MessageResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Application service for the fence-validation pilot session lifecycle
 * (spec §5.2 / §6.1). Event pairing lives in {@code FenceValidationPairingService};
 * metrics, report, CSV export and alert reviews live in
 * {@link FenceValidationReportService}, which {@link #complete} calls to freeze
 * the conclusion snapshot (spec §7.2).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FenceValidationApplicationService {

    private static final List<ValidationSessionStatus> NON_TERMINAL_STATUSES = List.of(
            ValidationSessionStatus.DRAFT,
            ValidationSessionStatus.READY,
            ValidationSessionStatus.RUNNING,
            ValidationSessionStatus.NATURAL);
    private static final List<ValidationSessionStatus> ACTIVE_STATUSES = List.of(
            ValidationSessionStatus.RUNNING,
            ValidationSessionStatus.NATURAL);
    private static final int MAX_PAGE_SIZE = 100;

    private final FenceValidationSessionRepository sessionRepository;
    private final FenceValidationEventRepository eventRepository;
    private final FenceRepository fenceRepository;
    private final LivestockRepository livestockRepository;
    private final FenceValidationReadinessChecker readinessChecker;
    private final FenceValidationTimeoutSweeper timeoutSweeper;
    private final ObjectMapper objectMapper;
    private final MessageResolver messageResolver;
    private final FenceValidationReportService reportService;

    // ── create / read ────────────────────────────────────────────────────────

    @Transactional
    public FenceValidationSessionDto create(
            Long farmId, CreateFenceValidationSessionRequest request, Long createdBy) {
        if (request == null || request.siteFenceId() == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceValidation.fenceNotFound");
        }
        String siteSource = request.siteSource() == null ? "EXISTING" : request.siteSource();
        if (!"EXISTING".equals(siteSource)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceValidation.paramOutOfRange",
                    new Object[]{"siteSource", "EXISTING"});
        }

        Fence fence = requireActiveFence(farmId, request.siteFenceId());

        List<Long> participants = normalizeParticipants(request.participantLivestockIds());
        validateParticipants(farmId, participants);

        if (sessionRepository.existsByFarmIdAndStatusIn(farmId, NON_TERMINAL_STATUSES)) {
            throw new ApiException(
                    ErrorCode.FENCE_VALIDATION_ALREADY_ACTIVE, "error.fenceValidation.alreadyActive");
        }

        FenceValidationSession session = new FenceValidationSession();
        session.setFarmId(farmId);
        session.setSiteFenceId(fence.getId());
        session.setSiteFenceName(fence.getName());
        session.setSiteFenceOriginalId(fence.getId());
        session.setSiteSource(siteSource);
        session.setStatus(ValidationSessionStatus.DRAFT);
        session.setParticipantLivestockIds(participants);
        session.setCreatedBy(createdBy);
        applyParams(session, request.params(), true);

        FenceValidationSession saved;
        try {
            saved = sessionRepository.save(session);
        } catch (DataIntegrityViolationException e) {
            // uq_fvs_active_per_farm guards the RUNNING/NATURAL pair only; the
            // broad non-terminal check above is the primary guard.
            throw new ApiException(
                    ErrorCode.FENCE_VALIDATION_ALREADY_ACTIVE, "error.fenceValidation.alreadyActive");
        }
        return toDto(saved, fence.getName());
    }

    @Transactional(readOnly = true)
    public FenceValidationSessionDto get(Long farmId, Long sessionId) {
        FenceValidationSession session = requireSession(farmId, sessionId);
        return toDto(session, fenceName(session));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> list(Long farmId, String status, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safePageSize = Math.min(Math.max(1, pageSize), MAX_PAGE_SIZE);
        ValidationSessionStatus filter = parseStatus(status);
        List<FenceValidationSessionDto> items = sessionRepository
                .findPageByFarmId(farmId, filter, safePage, safePageSize).stream()
                .map(session -> toDto(session, fenceName(session)))
                .toList();
        long total = sessionRepository.countByFarmId(farmId, filter);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        data.put("page", safePage);
        data.put("pageSize", safePageSize);
        data.put("total", total);
        return data;
    }

    /**
     * Active-session banner (spec §5.3). Returns {@code null} when the farm has
     * no RUNNING/NATURAL session, so the endpoint answers 200 with an empty
     * payload instead of a 404 the app would read as a failed request.
     */
    @Transactional(readOnly = true)
    public ActiveSessionDto getActive(Long farmId) {
        return sessionRepository.findActiveByFarmId(farmId)
                .map(this::toActiveDto)
                .orElse(null);
    }

    private ActiveSessionDto toActiveDto(FenceValidationSession session) {
        ReadinessCheckDto readiness = readSnapshot(session.getReadinessSnapshot());
        long controlledRounds = eventRepository.countBySessionIdAndKindAndOutcomeNot(
                session.getId(), ValidationEventKind.EXIT, ValidationOutcome.VOID);
        boolean forced = readiness != null && readiness.forced();
        Double median = readiness == null ? null : readiness.gpsAccuracyMedianMeters();
        return new ActiveSessionDto(
                session.getId(),
                session.getSiteFenceId(),
                fenceName(session),
                session.getStatus().name(),
                controlledRounds,
                session.getMinControlledEvents(),
                gpsAccuracyLabel(median),
                forced);
    }

    // ── lifecycle ────────────────────────────────────────────────────────────

    @Transactional
    public FenceValidationSessionDto patch(
            Long farmId, Long sessionId, PatchFenceValidationSessionRequest request) {
        FenceValidationSession session = requireSession(farmId, sessionId);
        requireStatusIn(session, "PATCH", ValidationSessionStatus.DRAFT, ValidationSessionStatus.READY);

        boolean hasParams = request != null
                && request.params() != null
                && !isEmptyParams(request.params());
        boolean hasSiteFence = request != null && request.siteFenceId() != null;
        boolean hasParticipants = request != null && request.participantLivestockIds() != null;
        if (!hasParams && !hasSiteFence && !hasParticipants) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceValidation.patchEmpty");
        }

        // The site fence and participants are editable in DRAFT/READY (§6.1)
        // and validated exactly like create, so a session cannot be patched
        // into an unstartable configuration.
        if (hasSiteFence) {
            Fence fence = requireActiveFence(farmId, request.siteFenceId());
            session.setSiteFenceId(fence.getId());
            session.setSiteFenceName(fence.getName());
            session.setSiteFenceOriginalId(fence.getId());
        }
        if (hasParticipants) {
            List<Long> participants = normalizeParticipants(request.participantLivestockIds());
            validateParticipants(farmId, participants);
            session.setParticipantLivestockIds(participants);
        }
        if (hasParams) {
            applyParams(session, request.params(), false);
        }

        // Any edit invalidates the previous readiness verdict (§6.1).
        session.setReadinessSnapshot(null);
        session.setStatus(ValidationSessionStatus.DRAFT);
        FenceValidationSession saved = sessionRepository.save(session);
        return toDto(saved, fenceName(saved));
    }

    @Transactional
    public ReadinessCheckDto readinessCheck(Long farmId, Long sessionId) {
        FenceValidationSession session = requireSession(farmId, sessionId);
        requireStatusIn(session, "READINESS_CHECK",
                ValidationSessionStatus.DRAFT, ValidationSessionStatus.READY);
        Fence fence = fenceRepository.findById(session.getSiteFenceId())
                .orElseThrow(() -> new ApiException(
                        ErrorCode.VALIDATION_ERROR, "error.fenceValidation.fenceNotFound"));

        ReadinessCheckResult result = readinessChecker.check(
                fence, session.getParticipantLivestockIds());
        ReadinessCheckDto dto = ReadinessCheckDto.from(result);
        session.setReadinessSnapshot(writeSnapshot(dto));
        session.setStatus(result.blocked()
                ? ValidationSessionStatus.DRAFT
                : ValidationSessionStatus.READY);
        sessionRepository.save(session);
        return dto;
    }

    @Transactional
    public FenceValidationSessionDto start(Long farmId, Long sessionId) {
        FenceValidationSession session = requireSession(farmId, sessionId);
        if (session.getStatus() == ValidationSessionStatus.DRAFT) {
            throw new ApiException(ErrorCode.FENCE_VALIDATION_NOT_READY, "error.fenceValidation.notReady");
        }
        requireStatusIn(session, "START", ValidationSessionStatus.READY);

        ReadinessCheckDto readiness = readSnapshot(session.getReadinessSnapshot());
        if (readiness == null || readiness.blocked()) {
            throw new ApiException(ErrorCode.FENCE_VALIDATION_NOT_READY, "error.fenceValidation.notReady");
        }
        sessionRepository.findActiveByFarmId(farmId)
                .filter(other -> !Objects.equals(other.getId(), session.getId()))
                .ifPresent(other -> {
                    throw new ApiException(
                            ErrorCode.FENCE_VALIDATION_ALREADY_ACTIVE,
                            "error.fenceValidation.alreadyActive");
                });

        session.setStatus(ValidationSessionStatus.RUNNING);
        session.setStartedAt(Instant.now());
        FenceValidationSession saved;
        try {
            saved = sessionRepository.save(session);
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(
                    ErrorCode.FENCE_VALIDATION_ALREADY_ACTIVE, "error.fenceValidation.alreadyActive");
        }
        return toDto(saved, fenceName(saved));
    }

    @Transactional
    public FenceValidationSessionDto enterNatural(Long farmId, Long sessionId) {
        FenceValidationSession session = requireSession(farmId, sessionId);
        requireStatusIn(session, "ENTER_NATURAL", ValidationSessionStatus.RUNNING);

        // Force a timeout pass first: expired PENDING rounds must be judged
        // MISS/STRUCTURAL_MISS before the controlled phase closes (spec §6.4).
        timeoutSweeper.sweepSession(session.getId());

        long validExits = eventRepository.countValidControlledExits(session.getId());
        int threshold = session.getMinControlledEvents();
        if (validExits < threshold) {
            throw new ApiException(
                    ErrorCode.FENCE_VALIDATION_INSUFFICIENT_EVENTS,
                    "error.fenceValidation.insufficientEvents",
                    new Object[]{validExits, threshold});
        }
        Instant now = Instant.now();
        session.setStatus(ValidationSessionStatus.NATURAL);
        session.setControlledEndedAt(now);
        session.setNaturalStartedAt(now);
        FenceValidationSession saved = sessionRepository.save(session);
        return toDto(saved, fenceName(saved));
    }

    @Transactional
    public FenceValidationSessionDto complete(Long farmId, Long sessionId) {
        FenceValidationSession session = requireSession(farmId, sessionId);
        requireStatusIn(session, "COMPLETE", ValidationSessionStatus.NATURAL);

        Instant now = Instant.now();
        Instant earliest = session.getNaturalStartedAt() == null
                ? now
                : session.getNaturalStartedAt().plus(Duration.ofHours(session.getObservationHours()));
        if (now.isBefore(earliest)) {
            throw new ApiException(
                    ErrorCode.FENCE_VALIDATION_ILLEGAL_STATE,
                    "error.fenceValidation.completeTooEarly",
                    new Object[]{earliest.toString()});
        }
        session.setStatus(ValidationSessionStatus.COMPLETED);
        session.setCompletedAt(now);

        // Freeze the eight metrics and the tri-state conclusion at completion time
        // (spec §7.2); the report reads this snapshot instead of recomputing, so a
        // historical conclusion never drifts when alert reviews arrive later.
        FenceValidationConclusionSnapshot snapshot = reportService.computeSnapshot(session);
        session.setConclusion(snapshot.conclusion());
        session.setConclusionSnapshot(writeConclusionSnapshot(snapshot));

        FenceValidationSession saved = sessionRepository.save(session);
        return toDto(saved, fenceName(saved));
    }

    @Transactional
    public FenceValidationSessionDto abort(Long farmId, Long sessionId, String reason) {
        FenceValidationSession session = requireSession(farmId, sessionId);
        requireStatusIn(session, "ABORT",
                ValidationSessionStatus.DRAFT,
                ValidationSessionStatus.READY,
                ValidationSessionStatus.RUNNING,
                ValidationSessionStatus.NATURAL);
        if (session.getStatus() == ValidationSessionStatus.RUNNING
                || session.getStatus() == ValidationSessionStatus.NATURAL) {
            // Same forced sweep as enter-natural: no PENDING event may outlive
            // the session it belongs to (spec §6.4).
            timeoutSweeper.sweepSession(session.getId());
        }
        session.setStatus(ValidationSessionStatus.ABORTED);
        session.setAbortReason(reason);
        FenceValidationSession saved = sessionRepository.save(session);
        return toDto(saved, fenceName(saved));
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    /**
     * Deletion hook: abort every session of the fence that is not terminal yet,
     * so deleting a fence never fails on the session FK. Terminal sessions
     * (COMPLETED/ABORTED) are left untouched; their {@code siteFenceId} is
     * nulled by the database {@code ON DELETE SET NULL}, while the name/id
     * snapshot keeps the history readable.
     *
     * @return number of sessions aborted by this call
     */
    @Transactional
    public int abortSessionsForFenceDeletion(Long farmId, Long fenceId) {
        List<FenceValidationSession> sessions = sessionRepository.findBySiteFenceId(fenceId);
        int aborted = 0;
        for (FenceValidationSession session : sessions) {
            if (!Objects.equals(session.getFarmId(), farmId)) {
                continue;
            }
            if (session.getStatus() == ValidationSessionStatus.COMPLETED
                    || session.getStatus() == ValidationSessionStatus.ABORTED) {
                continue;
            }
            if (session.getStatus() == ValidationSessionStatus.RUNNING
                    || session.getStatus() == ValidationSessionStatus.NATURAL) {
                // No PENDING event may outlive the session; same forced sweep
                // as the explicit abort path.
                timeoutSweeper.sweepSession(session.getId());
            }
            session.setStatus(ValidationSessionStatus.ABORTED);
            session.setAbortReason("FENCE_DELETED");
            sessionRepository.save(session);
            aborted++;
        }
        return aborted;
    }

    /**
     * Auto-abort never-started sessions (DRAFT/READY) older than 24h — the
     * wizard was abandoned mid-way and no other lifecycle transition can
     * reach them. Returns the number of aborted sessions.
     */
    @Transactional
    public int cleanupOrphanSessions() {
        Instant cutoff = Instant.now().minus(Duration.ofHours(24));
        List<FenceValidationSession> orphans = sessionRepository.findOrphansCreatedBefore(
                List.of(ValidationSessionStatus.DRAFT, ValidationSessionStatus.READY), cutoff);
        for (FenceValidationSession session : orphans) {
            session.setStatus(ValidationSessionStatus.ABORTED);
            session.setAbortReason("Orphan session auto-cleaned: never started within 24h");
            sessionRepository.save(session);
        }
        return orphans.size();
    }

    private FenceValidationSession requireSession(Long farmId, Long sessionId) {
        if (sessionId == null) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "error.fenceValidation.notFound");
        }
        return sessionRepository.findByIdAndFarmId(sessionId, farmId)
                .orElseThrow(() -> new ApiException(
                        ErrorCode.RESOURCE_NOT_FOUND, "error.fenceValidation.notFound"));
    }

    private void requireStatusIn(
            FenceValidationSession session, String operation, ValidationSessionStatus... allowed) {
        for (ValidationSessionStatus status : allowed) {
            if (session.getStatus() == status) {
                return;
            }
        }
        throw new ApiException(
                ErrorCode.FENCE_VALIDATION_ILLEGAL_STATE,
                "error.fenceValidation.illegalState",
                new Object[]{session.getStatus() != null ? session.getStatus().name() : "UNKNOWN"});
    }

    /** Site fence must exist, belong to the farm and still be active (§6.1). */
    private Fence requireActiveFence(Long farmId, Long fenceId) {
        if (fenceId == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceValidation.fenceNotFound");
        }
        Fence fence = fenceRepository.findById(fenceId)
                .orElseThrow(() -> new ApiException(
                        ErrorCode.VALIDATION_ERROR, "error.fenceValidation.fenceNotFound"));
        if (!Objects.equals(fence.getFarmId(), farmId)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceValidation.fenceNotFound");
        }
        if (!fence.isActive()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceValidation.fenceInactive");
        }
        return fence;
    }

    private static List<Long> normalizeParticipants(List<Long> ids) {
        return ids == null ? List.of()
                : ids.stream().filter(Objects::nonNull).distinct().toList();
    }

    private void validateParticipants(Long farmId, List<Long> participants) {
        if (participants.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.fenceValidation.participantEmpty");
        }
        List<Livestock> livestock = livestockRepository.findAllByIdIn(participants);
        Map<Long, Livestock> byId = new LinkedHashMap<>();
        for (Livestock l : livestock) {
            byId.put(l.getId(), l);
        }
        for (Long id : participants) {
            Livestock l = byId.get(id);
            if (l == null || !Objects.equals(l.getFarmId(), farmId)) {
                throw new ApiException(
                        ErrorCode.VALIDATION_ERROR,
                        "error.fenceValidation.participantNotInFarm",
                        new Object[]{id});
            }
        }
    }

    private void applyParams(
            FenceValidationSession session,
            FenceValidationSessionDto.Params params,
            boolean useDefaults) {
        FenceValidationSessionDto.Params defaults = defaultParams();
        FenceValidationSessionDto.Params p = params == null ? defaults : params;

        Integer alertTimeout = p.alertTimeoutSeconds() != null
                ? p.alertTimeoutSeconds() : (useDefaults ? defaults.alertTimeoutSeconds() : null);
        if (alertTimeout != null) {
            requireRange("alertTimeoutSeconds", alertTimeout, 10, 600);
            session.setAlertTimeoutSeconds(alertTimeout);
        }

        BigDecimal minDetect = p.minDetectRate() != null
                ? p.minDetectRate() : (useDefaults ? defaults.minDetectRate() : null);
        if (minDetect != null) {
            requireRange("minDetectRate", minDetect, 0, 100);
            session.setMinDetectRate(minDetect);
        }

        BigDecimal maxFalseRate = p.maxFalseAlarmRate() != null
                ? p.maxFalseAlarmRate() : (useDefaults ? defaults.maxFalseAlarmRate() : null);
        if (maxFalseRate != null) {
            requireRange("maxFalseAlarmRate", maxFalseRate, 0, 100);
            session.setMaxFalseAlarmRate(maxFalseRate);
        }

        BigDecimal maxPerDay = p.maxFalseAlarmsPerDay() != null
                ? p.maxFalseAlarmsPerDay() : (useDefaults ? defaults.maxFalseAlarmsPerDay() : null);
        if (maxPerDay != null) {
            requireRange("maxFalseAlarmsPerDay", maxPerDay, 0, 100);
            session.setMaxFalseAlarmsPerDay(maxPerDay);
        }

        Integer minEvents = p.minControlledEvents() != null
                ? p.minControlledEvents() : (useDefaults ? defaults.minControlledEvents() : null);
        if (minEvents != null) {
            requireRange("minControlledEvents", minEvents, 1, 1000);
            session.setMinControlledEvents(minEvents);
        }

        Integer observationHours = p.observationHours() != null
                ? p.observationHours() : (useDefaults ? defaults.observationHours() : null);
        if (observationHours != null) {
            requireRange("observationHours", observationHours, 1, 720);
            session.setObservationHours(observationHours);
        }

        Integer maxLatency = p.maxLatencySeconds() != null
                ? p.maxLatencySeconds() : (useDefaults ? defaults.maxLatencySeconds() : null);
        if (maxLatency != null) {
            requireRange("maxLatencySeconds", maxLatency, 1, 3600);
            session.setMaxLatencySeconds(maxLatency);
        }
    }

    private static FenceValidationSessionDto.Params defaultParams() {
        return new FenceValidationSessionDto.Params(
                90,
                new BigDecimal("95.00"),
                new BigDecimal("5.00"),
                new BigDecimal("2.00"),
                10,
                72,
                90);
    }

    private static boolean isEmptyParams(FenceValidationSessionDto.Params p) {
        return p.alertTimeoutSeconds() == null
                && p.minDetectRate() == null
                && p.maxFalseAlarmRate() == null
                && p.maxFalseAlarmsPerDay() == null
                && p.minControlledEvents() == null
                && p.observationHours() == null
                && p.maxLatencySeconds() == null;
    }

    private static void requireRange(String name, int value, int min, int max) {
        if (value < min || value > max) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "error.fenceValidation.paramOutOfRange",
                    new Object[]{name, min + ".." + max});
        }
    }

    private static void requireRange(String name, BigDecimal value, double min, double max) {
        double v = value.doubleValue();
        if (v < min || v > max) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "error.fenceValidation.paramOutOfRange",
                    new Object[]{name, min + ".." + max});
        }
    }

    private ValidationSessionStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return ValidationSessionStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "error.fenceValidation.paramOutOfRange",
                    new Object[]{"status", "DRAFT..ABORTED"});
        }
    }

    private FenceValidationSessionDto toDto(FenceValidationSession session, String siteFenceName) {
        long controlledRounds = eventRepository.countBySessionIdAndKindAndOutcomeNot(
                session.getId(), ValidationEventKind.EXIT, ValidationOutcome.VOID);
        long validExits = eventRepository.countValidControlledExits(session.getId());
        return FenceValidationSessionDto.of(
                session,
                siteFenceName,
                readSnapshot(session.getReadinessSnapshot()),
                controlledRounds,
                validExits,
                summarizeConclusion(session));
    }

    /**
     * Lifts the three headline metrics out of the frozen conclusion snapshot so
     * the history list can render them without a report call per row. Returns
     * {@code null} for sessions that never completed (nothing frozen yet).
     */
    private FenceValidationSessionDto.Summary summarizeConclusion(FenceValidationSession session) {
        String json = session.getConclusionSnapshot();
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            FenceValidationConclusionSnapshot snapshot =
                    objectMapper.readValue(json, FenceValidationConclusionSnapshot.class);
            if (snapshot == null || snapshot.metrics() == null) {
                return null;
            }
            return new FenceValidationSessionDto.Summary(
                    snapshot.conclusion(),
                    metricValue(snapshot.metrics(), FenceValidationMetricsCalculator.KEY_DETECT_RATE),
                    metricValue(snapshot.metrics(), FenceValidationMetricsCalculator.KEY_P95_LATENCY),
                    metricValue(snapshot.metrics(),
                            FenceValidationMetricsCalculator.KEY_FALSE_ALARM_RATE));
        } catch (JsonProcessingException e) {
            // A corrupt snapshot must not break the session list.
            return null;
        }
    }

    private static Double metricValue(
            List<FenceValidationMetricsCalculator.MetricItem> metrics, String key) {
        return metrics.stream()
                .filter(item -> key.equals(item.key()))
                .map(FenceValidationMetricsCalculator.MetricItem::value)
                // A null value (e.g. a metric judged INSUFFICIENT_SAMPLE) would make
                // Stream.findFirst() wrap it in Optional.of(null) and throw NPE.
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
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

    private String writeConclusionSnapshot(FenceValidationConclusionSnapshot snapshot) {
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize conclusion snapshot", e);
        }
    }

    private String writeSnapshot(ReadinessCheckDto dto) {
        try {
            return objectMapper.writeValueAsString(dto);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize readiness snapshot", e);
        }
    }

    private ReadinessCheckDto readSnapshot(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, ReadinessCheckDto.class);
        } catch (JsonProcessingException e) {
            log.warn("Ignoring unreadable readiness snapshot: {}", e.getMessage());
            return null;
        }
    }

    private String gpsAccuracyLabel(Double medianMeters) {
        String key;
        if (medianMeters == null) {
            key = "fenceValidation.gpsAccuracy.unknown";
        } else if (medianMeters <= 15.0) {
            key = "fenceValidation.gpsAccuracy.good";
        } else if (medianMeters <= 30.0) {
            key = "fenceValidation.gpsAccuracy.fair";
        } else {
            key = "fenceValidation.gpsAccuracy.poor";
        }
        return messageResolver.resolve(key, null, LocaleContextHolder.getLocale());
    }
}
