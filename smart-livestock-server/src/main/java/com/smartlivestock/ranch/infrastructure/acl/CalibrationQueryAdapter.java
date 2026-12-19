package com.smartlivestock.ranch.infrastructure.acl;

import com.smartlivestock.iot.domain.port.CalibrationQueryPort;
import com.smartlivestock.iot.domain.port.dto.CalibrationStatusInfo;
import com.smartlivestock.ranch.application.quality.CalibrationProperties;
import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Ranch-side implementation of the iot-defined {@link CalibrationQueryPort}
 * (lifecycle plan 2026-12-19 Task 3, spec §3.4): reads derive from the SAME
 * repository finder the {@code StaticErrorResolver} priority-1 source uses
 * (the T2 invalidated-excluding top-session query — binding check and
 * resolver are same-source by construction, review S1) plus the configured
 * validity window ({@code smartlivestock.calibration.session-validity-days},
 * review ISS-05 single-authority) and a non-null e_p90.
 *
 * <p>{@link #markTrustStart} is the bind-time writer of
 * {@code device_gps_quality.effective_since} (spec §2.1 writer 1). Its
 * responsibilities are exactly two — the bidirectional clamp and the
 * "write only while NULL" rebinding semantics; the row-existence INSERT vs
 * UPDATE discrimination is NOT duplicated here, it stays inside the
 * {@code DeviceGpsQualityRepository#updateEffectiveSince} carrier (T2:
 * existsById → targeted UPDATE, else minimal-row INSERT with
 * {@code ON CONFLICT (device_id) DO NOTHING} against the recomputeAll batch
 * race, review P2-1/P3-1).</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CalibrationQueryAdapter implements CalibrationQueryPort {

    /**
     * Hard floor for every trust start (spec §2.1 lower clamp): the moment
     * {@code V20261219100000__gps_hdop_satellites.sql} took effect — before
     * it hdop presence is indistinguishable (four NULL causes mixed), so no
     * trust start may reach earlier history. {@code public} so the Task 6
     * admin writers (A5 invalidation / A6 manual trust start) clamp through
     * the same constant instead of restating the timestamp.
     */
    public static final Instant TRUST_START_LOWER_BOUND =
            Instant.parse("2026-12-18T12:00:00Z");

    /** Only COMPLETED sessions carry a usable e_p90 — resolver's same authority. */
    private static final String STATUS_COMPLETED = "COMPLETED";

    private final DeviceCalibrationSessionRepository sessionRepository;
    private final DeviceGpsQualityRepository qualityRepository;
    private final CalibrationProperties properties;

    @Override
    public boolean hasValidCalibration(Long deviceId) {
        if (deviceId == null) {
            return false;
        }
        // Same finder as the resolver priority-1 source (invalidated sessions
        // are excluded by the repository query itself, review S1).
        return sessionRepository
                .findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                        deviceId, STATUS_COMPLETED)
                .map(this::usable)
                .orElse(false);
    }

    @Override
    public CalibrationStatusInfo calibrationStatus(Long deviceId) {
        if (deviceId == null) {
            return new CalibrationStatusInfo(null,
                    CalibrationStatusInfo.Status.MISSING, null, null);
        }
        Optional<DeviceCalibrationSession> top = sessionRepository
                .findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                        deviceId, STATUS_COMPLETED);
        if (top.isPresent()) {
            DeviceCalibrationSession session = top.get();
            // Fresh + usable → VALID; otherwise the calibration history exists
            // but no longer qualifies (outside the validity window, or the
            // degenerate no-e_p90 COMPLETED row) → EXPIRED.
            CalibrationStatusInfo.Status status = usable(session)
                    ? CalibrationStatusInfo.Status.VALID
                    : CalibrationStatusInfo.Status.EXPIRED;
            return new CalibrationStatusInfo(deviceId, status,
                    session.getEndedAt(), eStaticSource(deviceId));
        }
        if (sessionRepository.existsByDeviceIdAndInvalidatedAtIsNotNull(deviceId)) {
            // Every COMPLETED session is invalidated: the device WAS
            // calibrated. lastSessionAt points at the most recent session of
            // any kind (e.g. a re-calibration session already in progress).
            Instant lastSessionAt = sessionRepository
                    .findByDeviceIdOrderByStartedAtDesc(deviceId, 1).stream()
                    .findFirst()
                    .map(CalibrationQueryAdapter::sessionActivityTime)
                    .orElse(null);
            return new CalibrationStatusInfo(deviceId,
                    CalibrationStatusInfo.Status.INVALIDATED, lastSessionAt,
                    eStaticSource(deviceId));
        }
        return new CalibrationStatusInfo(deviceId,
                CalibrationStatusInfo.Status.MISSING, null, eStaticSource(deviceId));
    }

    @Override
    @Transactional
    public void markTrustStart(Long deviceId, Instant trustStart) {
        if (deviceId == null || trustStart == null) {
            log.info("markTrustStart skipped: degenerate arguments (deviceId={})",
                    deviceId);
            return;
        }
        Instant clamped = clamp(trustStart);
        // Rebind must not reset (review ISS-05): an existing trust start means
        // no invalidation happened since the last bind, so the environment
        // trust is unchanged and the E sample window must be preserved.
        // Anything else — row absent (first bind ever) or row present with a
        // NULL trust start — goes to the targeted carrier, which decides
        // INSERT vs UPDATE by itself (never duplicate that discrimination here).
        Optional<DeviceGpsQuality> existing = qualityRepository.findById(deviceId);
        if (existing.isPresent() && existing.get().getEffectiveSince() != null) {
            log.info("markTrustStart no-op: device [{}] already has a trust start "
                            + "({}), kept as-is (rebind must not reset)",
                    deviceId, existing.get().getEffectiveSince());
            return;
        }
        qualityRepository.updateEffectiveSince(deviceId, clamped);
        log.info("markTrustStart: device [{}] trust start set to {} (requested {})",
                deviceId, clamped, trustStart);
    }

    /**
     * Bidirectional clamp (spec §2.1, review S4): never in the future — a
     * future start would cut off every frame and silently drop E to
     * MODEL_DEFAULT; never before the hdop-column moment — earlier history
     * cannot be classified. Clamp order is irrelevant (the bounds cannot
     * both bite unless the host clock is before the migration moment).
     */
    private Instant clamp(Instant requested) {
        Instant upper = requested.isAfter(Instant.now()) ? Instant.now() : requested;
        return upper.isBefore(TRUST_START_LOWER_BOUND) ? TRUST_START_LOWER_BOUND : upper;
    }

    /** Validity + usability of a COMPLETED session: fresh and e_p90 non-null. */
    private boolean usable(DeviceCalibrationSession session) {
        return isFresh(session) && session.getEP90M() != null;
    }

    /** Rolling validity window from configuration — one authority with the resolver (ISS-05). */
    private boolean isFresh(DeviceCalibrationSession session) {
        Duration validity = Duration.ofDays(properties.getSessionValidityDays());
        return session.getEndedAt() != null
                && session.getEndedAt().isAfter(Instant.now().minus(validity));
    }

    /** Current e_static provenance off the quality row; null before the first recompute. */
    private String eStaticSource(Long deviceId) {
        return qualityRepository.findById(deviceId)
                .map(DeviceGpsQuality::getEStaticSource)
                .orElse(null);
    }

    /** Last observable session activity: started_at, falling back to ended_at. */
    private static Instant sessionActivityTime(DeviceCalibrationSession session) {
        return session.getStartedAt() != null ? session.getStartedAt() : session.getEndedAt();
    }
}
