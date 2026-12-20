package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Single authority for a device's static positioning error E_static
 * (issue #141, spec §5.6): the two e_static write paths — the session-finish
 * synchronous {@code recompute(deviceId)} and the nightly 03:20 fleet
 * recompute, both via {@code DeviceGpsQualityRecomputeService} →
 * {@link HistoricalRestQualityProvider} → this resolver — converge on the
 * same chain, so a periodic recompute can never structurally overwrite a
 * session value with a lower-priority source (same data, same logic, same
 * result).
 *
 * <p>Priority chain (first hit wins; an empty source falls through; the
 * chain itself is never empty — spec §1/B2):</p>
 * <ol>
 *   <li>{@code CALIBRATION_SESSION} — the most recent COMPLETED row of
 *       {@code device_calibration_sessions} whose {@code ended_at} is inside
 *       the rolling 30 days; its clamped e_p90 applies (explicit calibration
 *       beats every passive estimate, §5.6).</li>
 *   <li>{@code CALIBRATION_POINT} — the !111 near-point estimator
 *       ({@link CalibrationPointStaticSource}); LOOKBACK 30-day rolling
 *       rest-frame semantics unchanged (§5.6 R2).</li>
 *   <li>{@code REPORTED_ACCURACY} — P6 {@link ReportedAccuracyStaticSource},
 *       only when {@code smartlivestock.gps-quality.p6-enabled=true}
 *       (grey-scale default off, B6); never part of the AUTO envelope
 *       chain (B2).</li>
 *   <li>{@code MODEL_DEFAULT} — the model-level RTK constant
 *       {@code smartlivestock.gps-quality.static-model-meters}.</li>
 * </ol>
 */
@Component
@RequiredArgsConstructor
public class StaticErrorResolver {

    /**
     * Rolling validity window of a COMPLETED calibration session (§5.6 R2):
     * the former {@code SESSION_LOOKBACK = 30d} constant is gone — freshness
     * reads {@code smartlivestock.calibration.session-validity-days} via
     * {@link CalibrationProperties} so the resolver and the binding check
     * share ONE authority (lifecycle review ISS-05; a config change moves
     * both boundaries together instead of splitting E-freshness from
     * bind-gating).
     */
    static final String STATUS_COMPLETED = "COMPLETED";

    private final DeviceCalibrationSessionRepository sessionRepository;
    private final CalibrationPointStaticSource calibrationPointSource;
    private final ReportedAccuracyStaticSource reportedAccuracySource;
    private final GpsQualityProperties properties;
    private final CalibrationProperties calibrationProperties;

    /** E_static value plus its {@code e_static_source} provenance. */
    public record StaticEstimation(BigDecimal eStaticM, String source) {}

    /**
     * Full chain for one device; the CALIBRATION_POINT source fetches its
     * own rest frames when it is reached.
     */
    public StaticEstimation resolve(Long deviceId) {
        return resolve(deviceId, null);
    }

    /**
     * Provider path: the caller has already loaded the device's 30-day rest
     * frames, so priority 2 reuses them instead of issuing the same query
     * twice per estimate (§5.6 R2 — the resolver consumes the provider's
     * very frames, semantics unchanged). In sliding mode (lifecycle plan
     * Task 9) the provider hands over its window-set frames only, so the
     * near-point count stays inside the sliding set (risk R4).
     *
     * @param restFrames rest frames within the provider LOOKBACK window
     *                   (sliding: the window-set frames only); {@code null}
     *                   on the standalone path
     */
    public StaticEstimation resolve(Long deviceId,
                                    List<DeviceSignalPort.RestFrame> restFrames) {
        // 1. CALIBRATION_SESSION: explicit calibration beats passive estimates.
        // The repository query itself excludes invalidated sessions (lifecycle
        // spec §1.5, S1) — an invalidated newest session falls through here
        // without any resolver-side filtering.
        Optional<DeviceCalibrationSession> session = deviceId == null
                ? Optional.empty()
                : sessionRepository.findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                        deviceId, STATUS_COMPLETED);
        if (session.isPresent() && isFresh(session.get())
                && session.get().getEP90M() != null) {
            return new StaticEstimation(
                    GpsQualityProperties.clampStatic(session.get().getEP90M()),
                    "CALIBRATION_SESSION");
        }
        // 2. CALIBRATION_POINT: passive near-point estimate over rest frames.
        Optional<BigDecimal> point = restFrames != null
                ? calibrationPointSource.estimate(restFrames)
                : calibrationPointSource.estimate(deviceId);
        if (point.isPresent()) {
            return new StaticEstimation(point.get(), "CALIBRATION_POINT");
        }
        // 3. REPORTED_ACCURACY: P6 grey-scale (default off).
        if (deviceId != null && properties.isP6Enabled()) {
            Optional<BigDecimal> reported = reportedAccuracySource.estimate(deviceId);
            if (reported.isPresent()) {
                return new StaticEstimation(reported.get(), "REPORTED_ACCURACY");
            }
        }
        // 4. MODEL_DEFAULT: the chain is never empty (B2).
        return new StaticEstimation(
                GpsQualityProperties.clampStatic(properties.getStaticModelMeters()),
                "MODEL_DEFAULT");
    }

    /** A session is valid only while its ended_at sits inside the configured rolling validity window. */
    private boolean isFresh(DeviceCalibrationSession session) {
        Duration validity = Duration.ofDays(calibrationProperties.getSessionValidityDays());
        return session.getEndedAt() != null
                && session.getEndedAt().isAfter(Instant.now().minus(validity));
    }
}
