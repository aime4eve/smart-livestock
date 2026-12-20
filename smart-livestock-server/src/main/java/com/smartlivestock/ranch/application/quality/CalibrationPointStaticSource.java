package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.shared.domain.MovementPhysics;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Priority-2 static source of the {@link StaticErrorResolver} (issue #141,
 * Task 5): the near-point estimator around configured RTK-surveyed
 * calibration points. Extracted verbatim from the former
 * {@code HistoricalRestQualityProvider.staticEstimate} so the provider path
 * and the resolver's standalone path share ONE implementation instead of
 * forming a provider/resolver dependency cycle; the !111 semantics are
 * untouched — 30-day rolling rest frames
 * ({@link HistoricalRestQualityProvider#LOOKBACK}), at least
 * {@code staticMinFrames} frames within the configured
 * {@code calibration-radius-m} of a point, median of the per-window P90
 * distance-to-truth, clamped [5, 50] m.
 *
 * <p>Returns empty when no point qualifies — deciding on MODEL_DEFAULT is
 * the resolver's job, not this source's.</p>
 *
 * <p>Lifecycle spec §2.1 (plan Task 8): the standalone query honors the
 * per-device trust start —
 * {@code max(now − LOOKBACK, effective_since)} — so pre-trust frames cannot
 * feed the near-point count. The provider-path overload needs no bound of
 * its own: it consumes the frames the provider already cut.</p>
 */
@Component
@RequiredArgsConstructor
class CalibrationPointStaticSource {

    private final DeviceSignalPort deviceSignalPort;
    private final GpsQualityProperties properties;
    private final DeviceGpsQualityRepository qualityRepository;
    /** Plan Task 11: GNSS-link device tiering behind the GNSS-only window
     *  filter (spec §2.4, review ISS-06) — runtime verdict per lookup. */
    private final GnssLinkTierService gnssLinkTierService;

    /**
     * Standalone resolver path (no provider frames available): fetches the
     * same 30-day rest frames the provider would use, cut at the trust
     * start (lifecycle spec §2.1, plan Task 8). In sliding mode (plan Task
     * 9, risk R4) the near-point count then lives inside the SAME window
     * set the estimate uses — the provider path gets this for free because
     * it consumes the frames the provider already cut. GNSS-tier devices
     * (plan Task 11, spec §2.4) additionally read through the hdop presence
     * gate over the same span; LEGACY devices and the switch-off state keep
     * the unfiltered query.
     */
    Optional<BigDecimal> estimate(Long deviceId) {
        if (deviceId == null) {
            return Optional.empty();
        }
        Instant now = Instant.now();
        Instant from = TrustStartPolicy.sampleWindowFrom(
                now.minus(HistoricalRestQualityProvider.LOOKBACK), trustStart(deviceId));
        List<DeviceSignalPort.RestFrame> frames = gnssLinkTierService
                .filterAppliesOverTelemetry(deviceId, from, now)
                ? deviceSignalPort.findRestFramesGnssOnly(
                        deviceId, from, now,
                        BigDecimal.valueOf(HistoricalRestQualityProvider.MAX_MOTION_G))
                : deviceSignalPort.findRestFrames(
                        deviceId, from, now,
                        BigDecimal.valueOf(HistoricalRestQualityProvider.MAX_MOTION_G));
        if (properties.isSlidingWindow()) {
            frames = HistoricalRestQualityProvider.slidingSetFrames(frames, now, properties);
        }
        return estimate(frames);
    }

    /** The stored trust start for the device; null when unset or no row yet. */
    private Instant trustStart(Long deviceId) {
        return qualityRepository.findById(deviceId)
                .map(DeviceGpsQuality::getEffectiveSince)
                .orElse(null);
    }

    /**
     * Provider path: reuses the frames the provider already loaded so the
     * rest-window query is not issued twice per estimate.
     */
    Optional<BigDecimal> estimate(List<DeviceSignalPort.RestFrame> frames) {
        List<GpsQualityProperties.StaticCalibrationPoint> points =
                properties.getStaticCalibrationPoints();
        if (frames == null || points == null || points.isEmpty()) {
            return Optional.empty();
        }
        Map<Long, List<DeviceSignalPort.RestFrame>> windows = new HashMap<>();
        int nearFrames = 0;
        for (DeviceSignalPort.RestFrame frame : frames) {
            if (frame.latitude() == null || frame.longitude() == null) {
                continue;
            }
            GpsQualityProperties.StaticCalibrationPoint point = nearestPoint(frame, points);
            if (point == null || MovementPhysics.haversineMeters(
                    frame.latitude().doubleValue(), frame.longitude().doubleValue(),
                    point.getLat(), point.getLng())
                    > properties.getCalibrationRadiusM()) {
                continue;
            }
            long bucket = frame.reportTime().getEpochSecond()
                    / HistoricalRestQualityProvider.WINDOW.getSeconds();
            windows.computeIfAbsent(bucket, key -> new ArrayList<>()).add(frame);
            nearFrames++;
        }
        if (nearFrames < properties.getStaticMinFrames()) {
            return Optional.empty();
        }
        List<Double> windowP90s = new ArrayList<>();
        for (List<DeviceSignalPort.RestFrame> window : windows.values()) {
            if (window.size() < HistoricalRestQualityProvider.MIN_FRAMES_PER_WINDOW) {
                continue;
            }
            GpsQualityProperties.StaticCalibrationPoint point =
                    nearestPoint(window.get(0), points);
            List<Double> distances = new ArrayList<>(window.size());
            for (DeviceSignalPort.RestFrame frame : window) {
                distances.add(MovementPhysics.haversineMeters(
                        frame.latitude().doubleValue(), frame.longitude().doubleValue(),
                        point.getLat(), point.getLng()));
            }
            windowP90s.add(HistoricalRestQualityProvider.percentile(
                    distances, HistoricalRestQualityProvider.ESTIMATE_WINDOW_PERCENTILE));
        }
        if (windowP90s.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(GpsQualityProperties.clampStatic(
                HistoricalRestQualityProvider.percentile(windowP90s, 0.5)));
    }

    private static GpsQualityProperties.StaticCalibrationPoint nearestPoint(
            DeviceSignalPort.RestFrame frame,
            List<GpsQualityProperties.StaticCalibrationPoint> points) {
        GpsQualityProperties.StaticCalibrationPoint nearest = null;
        double best = Double.MAX_VALUE;
        for (GpsQualityProperties.StaticCalibrationPoint point : points) {
            double distance = MovementPhysics.haversineMeters(
                    frame.latitude().doubleValue(), frame.longitude().doubleValue(),
                    point.getLat(), point.getLng());
            if (distance < best) {
                best = distance;
                nearest = point;
            }
        }
        return nearest;
    }
}
