package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.identity.domain.model.AuditLog;
import com.smartlivestock.identity.domain.repository.AuditLogRepository;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Admin-side calibration lifecycle writers (lifecycle plan 2026-12-19
 * Task 6): A5 invalidation registration and A6 manual trust start — the
 * spec §2.1 writers 2/3. Both stay on the ranch side (spec §3.4: "写者
 * 2/3 本在 ranch 侧，不经此 Port") and share the Task 2 targeted-write
 * carrier {@code updateEffectiveSince} so no full-row save can ever carry
 * or clobber the column (review ISS-02).
 *
 * <p>Writer-2 semantics differ from the bind-time writer 1 on purpose: A5
 * RESETS {@code effective_since} to the event moment unconditionally
 * (spec §2.1 writer 2 — an invalidation event means the environment trust
 * is broken, so an existing value must be overwritten, "重置"而非"仅
 * NULL"), while writer 1 (markTrustStart) keeps the NULL-only rebinding
 * semantics (review ISS-05). The bidirectional clamp runs through the
 * shared {@link TrustStartPolicy#clamp} so all three writers clamp
 * identically.</p>
 *
 * <p>Both operations are PLATFORM_ADMIN-only (enforced at the controller,
 * review P2-4) and audit-mandatory (review S7): the {@code operator}
 * string from the request body plus the authenticated user id land in the
 * {@code AuditLog} — audit failure is logged, never blocks the business
 * write (same precedence as the device-tenant-transfer audit).</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CalibrationLifecycleAdminService {

    /** The four values the DB CHECK on {@code invalidation_reason} allows.
     * LinkedHashSet: the 400 message lists them, so the order must be stable. */
    public static final Set<String> ALLOWED_REASONS = java.util.Collections.unmodifiableSet(
            new java.util.LinkedHashSet<>(java.util.List.of(
                    "HARDWARE_SWAP", "FIRMWARE_UPGRADE", "LOCATION_PARAM_CHANGE", "MANUAL")));

    private final DeviceCalibrationSessionRepository sessionRepository;
    private final DeviceGpsQualityRepository qualityRepository;
    private final DeviceGpsQualityRecomputeService recomputeService;
    private final IoTQueryPort iotQueryPort;
    private final AuditLogRepository auditLogRepository;

    /** A5 response shape: rows invalidated, trust start actually in force. */
    public record InvalidationResult(Long deviceId, int invalidatedCount, Instant effectiveSince) {}

    /** A6 response shape: the trust start now in force ({@code null} = cleared). */
    public record TrustStartResult(Long deviceId, Instant effectiveSince) {}

    /** T1-A3: the quality row as it stands right after a manual recompute. */
    public record RecomputeResult(
            Long deviceId,
            String source,
            String confidence,
            BigDecimal eP95M,
            BigDecimal eP50M,
            BigDecimal eStaticM,
            String eStaticSource,
            Integer sampleCount,
            Integer restSampleCount,
            Instant windowStart,
            Instant windowEnd,
            Instant effectiveSince) {}

    /**
     * A5 (spec §3.2 A5): invalidate EVERY COMPLETED session of the device
     * (review S2 — only the newest would let the second-newest fall back
     * into resolver priority 1), write {@code effective_since = event
     * moment} through the targeted carrier, trigger a single-device
     * recompute (resolver fallthrough to CALIBRATION_POINT / P6 /
     * MODEL_DEFAULT becomes observable), and audit the whole event.
     */
    @Transactional
    public InvalidationResult invalidate(Long deviceId, String reason, String operator,
                                         Long operatorId) {
        if (deviceId == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.deviceNotFound");
        }
        requireOperator(operator);
        if (reason == null || !ALLOWED_REASONS.contains(reason)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "error.calibrationReasonInvalid",
                    new Object[]{reason, String.join("/", ALLOWED_REASONS)});
        }
        requireDeviceExists(deviceId);

        Instant eventTime = Instant.now();
        int invalidated = sessionRepository.invalidateCompletedSessions(deviceId, eventTime, reason);
        // Writer 2 (spec §2.1): unconditional reset to the event moment — the
        // clamp only guards the lower bound here (eventTime is never in the
        // future), and the carrier INSERT-vs-UPDATE discrimination is its own.
        Instant effectiveSince = TrustStartPolicy.clamp(eventTime);
        qualityRepository.updateEffectiveSince(deviceId, effectiveSince);
        recomputeService.recompute(deviceId);
        auditInvalidation(deviceId, reason, operator, operatorId, invalidated, effectiveSince);
        log.info("Calibration invalidation: device [{}] reason {} invalidated {} session(s), "
                        + "trust start reset to {}, by operator {} ({})",
                deviceId, reason, invalidated, effectiveSince, operator, operatorId);
        return new InvalidationResult(deviceId, invalidated, effectiveSince);
    }

    /**
     * A6 (spec §3.2 A6, review P2-3): manual trust start — the §2.1 writer 3
     * correction entry. {@code since == null} CLEARS the column (the §4.3
     * rollback hatch, mirroring the {@code updateThresholdOverride} "A null
     * clears the column" precedent). A future value is rejected 400 BEFORE
     * any write (review S4: an over-eager start would silently cut off every
     * frame and drop E to MODEL_DEFAULT — must not be silently clamped); a
     * pre-hdop value is clamped down to the floor instead. No synchronous
     * recompute: since Task 8 the live estimate path reads the trust start
     * directly (every E source queries from
     * {@code max(now − window, effective_since)}), so the cut applies on the
     * next estimate anyway; the persisted row layers (window_start / E)
     * refresh at the next scheduled or session-finish recompute.
     */
    @Transactional
    public TrustStartResult setTrustStart(Long deviceId, Instant since, String operator,
                                          Long operatorId) {
        if (deviceId == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.deviceNotFound");
        }
        requireOperator(operator);
        requireDeviceExists(deviceId);

        Instant effectiveSince;
        if (since == null) {
            effectiveSince = null;
        } else {
            if (since.isAfter(Instant.now())) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR,
                        "error.trustStartInFuture", new Object[]{since.toString()});
            }
            effectiveSince = TrustStartPolicy.clamp(since);
        }
        qualityRepository.updateEffectiveSince(deviceId, effectiveSince);
        auditTrustStart(deviceId, operator, operatorId, since, effectiveSince);
        log.info("Manual trust start: device [{}] set to {} (requested {}), by operator {} ({})",
                deviceId, effectiveSince, since, operator, operatorId);
        return new TrustStartResult(deviceId, effectiveSince);
    }

    /**
     * T1-A3 (2026-12-28): manual synchronous recompute of the persisted
     * quality row. A6 (setTrustStart) intentionally does not recompute — the
     * live alert path reads the trust start directly — but the persisted
     * row/quality page would otherwise wait for the nightly 03:20 UTC job or
     * the next session finish. This endpoint applies the trust-start change
     * immediately to the row, idempotently, and audits the action.
     */
    @Transactional
    public RecomputeResult recompute(Long deviceId, String operator, Long operatorId) {
        if (deviceId == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.deviceNotFound");
        }
        requireOperator(operator);
        requireDeviceExists(deviceId);
        DeviceGpsQuality row = recomputeService.recompute(deviceId);
        auditRecompute(deviceId, operator, operatorId, row);
        log.info("Manual GPS quality recompute: device [{}] E={}m source={} confidence={}, "
                        + "by operator {} ({})",
                deviceId, row.getEP95M(), row.getSource(), row.getConfidence(),
                operator, operatorId);
        return new RecomputeResult(
                deviceId,
                row.getSource(),
                row.getConfidence(),
                row.getEP95M(),
                row.getEP50M(),
                row.getEStaticM(),
                row.getEStaticSource(),
                row.getSampleCount(),
                row.getRestSampleCount(),
                row.getWindowStart(),
                row.getWindowEnd(),
                qualityRepository.findById(deviceId)
                        .map(DeviceGpsQuality::getEffectiveSince)
                        .orElse(null));
    }

    /** Review S7: the operator string is an audit field, not metadata — missing = 400. */
    private void requireOperator(String operator) {
        if (operator == null || operator.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "error.operatorRequired");
        }
    }

    /**
     * Platform-admin global scope: existence only, no tenant filter (the
     * controller's {@code @PreAuthorize} already restricts the caller; a
     * platform admin legitimately reaches cross-tenant devices, same as the
     * device-transfer admin path).
     */
    private void requireDeviceExists(Long deviceId) {
        if (iotQueryPort.findDeviceLifecycleStatus(deviceId).isEmpty()) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                    "error.deviceNotFound", new Object[]{deviceId});
        }
    }

    /** Review S7 audit trail; failure is logged, never propagated. */
    private void auditInvalidation(Long deviceId, String reason, String operator,
                                   Long operatorId, int invalidated, Instant effectiveSince) {
        try {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("deviceId", deviceId);
            details.put("reason", reason);
            details.put("operator", operator);
            details.put("invalidatedSessionCount", invalidated);
            details.put("effectiveSince", effectiveSince);
            saveAudit("CALIBRATION_INVALIDATED", operatorId, details);
        } catch (Exception e) {
            log.error("Failed to audit calibration invalidation for device {}", deviceId, e);
        }
    }

    private void auditTrustStart(Long deviceId, String operator, Long operatorId,
                                 Instant requested, Instant effectiveSince) {
        try {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("deviceId", deviceId);
            details.put("operator", operator);
            details.put("requested", requested);
            details.put("effectiveSince", effectiveSince);
            details.put("cleared", requested == null);
            saveAudit("CALIBRATION_TRUST_START_SET", operatorId, details);
        } catch (Exception e) {
            log.error("Failed to audit trust start for device {}", deviceId, e);
        }
    }

    private void auditRecompute(Long deviceId, String operator, Long operatorId,
                                DeviceGpsQuality row) {
        try {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("deviceId", deviceId);
            details.put("operator", operator);
            details.put("source", row.getSource());
            details.put("confidence", row.getConfidence());
            details.put("eP95M", row.getEP95M());
            details.put("eP50M", row.getEP50M());
            details.put("eStaticM", row.getEStaticM());
            details.put("eStaticSource", row.getEStaticSource());
            details.put("windowStart", row.getWindowStart());
            details.put("windowEnd", row.getWindowEnd());
            saveAudit("GPS_QUALITY_RECOMPUTED", operatorId, details);
        } catch (Exception e) {
            log.error("Failed to audit GPS quality recompute for device {}", deviceId, e);
        }
    }

    private void saveAudit(String action, Long operatorId, Map<String, Object> details) {
        auditLogRepository.save(new AuditLog(
                UUID.randomUUID().toString(),
                action,
                null,
                operatorId,
                action,
                details,
                Instant.now(),
                null,
                "PLATFORM_ADMIN"));
    }
}
