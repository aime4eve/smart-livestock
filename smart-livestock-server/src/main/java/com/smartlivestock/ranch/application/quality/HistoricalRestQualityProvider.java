package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import com.smartlivestock.shared.domain.MovementPhysics;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Issue #78 D5-1: transitional device GPS error E from historical rest
 * windows. A window qualifies when it is classified rest (query filter),
 * motion stays at or below {@code rest_max_motion} (default 0.15 g, N19),
 * the step counter does not advance and the GPS scatter p95 stays under the
 * loose 100 m ceiling. No qualifying window → null so
 * {@link AutoDeviceQualityProvider} falls back to DEFAULT/UNCALIBRATED
 * (spec §4.6 R6).
 *
 * <p>The 2 h window, 5-frame minimum and the 0.15 g default are the spec's
 * proposed values; the real calibration script lives outside this repository,
 * so these defaults are documented here instead of pretending to be calibrated
 * (N19).</p>
 *
 * <p>#141 (2026-12-18, RTK truth campaign): the estimate-side aggregation is
 * now the MEDIAN of per-window spreads (D1) with window spreads at P90 (D2)
 * plus outlier rejection (D3) — the old P95-of-P95s let a handful of
 * movement-contaminated windows set the whole device E (measured 93.94 m vs
 * 39.5 m median vs 9.9 m RTK truth for device 307). The separate static
 * positioning error {@code eStaticM} is resolved by the
 * {@link StaticErrorResolver} (single authority, spec §5.6) — the already
 * loaded rest frames are handed over so the CALIBRATION_POINT source does
 * not re-query them. {@link #candidates()} keeps the legacy P95 semantics
 * for the stationary-confirmation consumer (review B1) — and is DELIBERATELY
 * exempt from the trust-start cut (lifecycle review P2-2: the
 * stationary-confirmation path is not an E source; its query stays on the
 * plain calendar window, field-for-field identical output).</p>
 *
 * <p>Lifecycle spec §2.1 (plan Task 8): {@link #estimate(Long)} reads the
 * per-device trust start ({@code device_gps_quality.effective_since}) and
 * hard-cuts its rest-frame query at
 * {@code max(now − LOOKBACK, effective_since)} — independent of the
 * {@code e-window-semantics} switch (review ISS-04). A plain primary-key
 * read per estimate, no cache: the estimate already runs a 30-day range
 * scan, so the marginal cost is negligible, and no cache means an A6
 * correction (the §4.3 rollback hatch) takes effect on the very next
 * estimate with zero staleness window.</p>
 */
@Component
@RequiredArgsConstructor
public class HistoricalRestQualityProvider implements DeviceQualityProvider {

    public static final String SOURCE = "HISTORICAL_REST";
    static final Duration LOOKBACK = Duration.ofDays(30);
    static final Duration WINDOW = Duration.ofHours(2);
    static final int MIN_FRAMES_PER_WINDOW = 5;
    static final double MAX_WINDOW_SPREAD_M = 100.0;
    static final double MAX_MOTION_G = 0.15;
    static final double WINDOW_PERCENTILE = 0.95;
    static final double DEVICE_PERCENTILE = 0.95;

    /** #141 D2: estimate-side window spread percentile (was P95). */
    static final double ESTIMATE_WINDOW_PERCENTILE = 0.90;
    /** #141 D3: frames farther than this from the window centre are coarse
     *  fixes and are rejected (one re-centring iteration, review B2). */
    static final double OUTLIER_BOUND_M = 150.0;

    private final DeviceSignalPort deviceSignalPort;
    private final StaticErrorResolver staticErrorResolver;
    private final DeviceGpsQualityRepository qualityRepository;

    @Override
    public String source() {
        return SOURCE;
    }

    @Override
    public QualityEstimate estimate(Long deviceId) {
        if (deviceId == null) {
            return null;
        }
        Instant now = Instant.now();
        // Lifecycle spec §2.1 (plan Task 8): the trust start hard-cuts the
        // rest-frame window — pre-start frames never reach the estimate.
        // candidates() below is exempt (review P2-2).
        Instant from = TrustStartPolicy.sampleWindowFrom(
                now.minus(LOOKBACK), trustStart(deviceId));
        List<DeviceSignalPort.RestFrame> frames = deviceSignalPort.findRestFrames(
                deviceId, from, now, BigDecimal.valueOf(MAX_MOTION_G));
        if (frames.isEmpty()) {
            return null;
        }

        Map<Long, List<DeviceSignalPort.RestFrame>> windows = new HashMap<>();
        for (DeviceSignalPort.RestFrame frame : frames) {
            long bucket = frame.reportTime().getEpochSecond() / WINDOW.getSeconds();
            windows.computeIfAbsent(bucket, key -> new ArrayList<>()).add(frame);
        }

        List<Double> windowSpreads = new ArrayList<>();
        List<Double> windowP50s = new ArrayList<>();
        int qualifyingFrames = 0;
        for (List<DeviceSignalPort.RestFrame> window : windows.values()) {
            if (window.size() < MIN_FRAMES_PER_WINDOW || !stepUnchanged(window)) {
                continue;
            }
            WindowSpread spread = estimateWindowSpread(window);
            if (spread == null || spread.p90() > MAX_WINDOW_SPREAD_M) {
                continue;
            }
            windowSpreads.add(spread.p90());
            windowP50s.add(spread.p50());
            qualifyingFrames += window.size();
        }
        if (windowSpreads.isEmpty()) {
            return null;
        }

        // D1 (#141): median across windows instead of P95-of-P95s — the old
        // aggregation let the worst movement-contaminated window define E.
        double eP95 = percentile(windowSpreads, 0.5);
        double eP50 = percentile(windowP50s, 0.5);
        String confidence = confidence(frames.size(), qualifyingFrames);
        // #141 Task 5: the static layer comes from the single-authority
        // resolver chain (SESSION > POINT > P6 > MODEL), so a COMPLETED
        // calibration session beats this provider's own near-point estimate.
        StaticErrorResolver.StaticEstimation staticEstimation =
                staticErrorResolver.resolve(deviceId, frames);
        return new QualityEstimate(
                BigDecimal.valueOf(eP95).setScale(2, RoundingMode.HALF_UP),
                confidence,
                SOURCE,
                frames.size(),
                now,
                BigDecimal.valueOf(eP50).setScale(2, RoundingMode.HALF_UP),
                qualifyingFrames,
                staticEstimation.eStaticM(),
                staticEstimation.source());
    }

    /** The stored trust start for the device; null when unset or no row yet. */
    private Instant trustStart(Long deviceId) {
        return qualityRepository.findById(deviceId)
                .map(DeviceGpsQuality::getEffectiveSince)
                .orElse(null);
    }

    /** Backend-generated windows eligible for stationary confirmation (P5-T2). */
    public record StationaryWindow(
            Instant windowStart,
            Instant windowEnd,
            int frameCount,
            double spreadP95M
    ) {}

    public List<StationaryWindow> candidates(Long deviceId, Instant now) {
        if (deviceId == null) {
            return List.of();
        }
        List<DeviceSignalPort.RestFrame> frames = deviceSignalPort.findRestFrames(
                deviceId, now.minus(LOOKBACK), now, BigDecimal.valueOf(MAX_MOTION_G));
        if (frames.isEmpty()) {
            return List.of();
        }
        Map<Long, List<DeviceSignalPort.RestFrame>> windows = new HashMap<>();
        for (DeviceSignalPort.RestFrame frame : frames) {
            long bucket = frame.reportTime().getEpochSecond() / WINDOW.getSeconds();
            windows.computeIfAbsent(bucket, key -> new ArrayList<>()).add(frame);
        }
        List<StationaryWindow> result = new ArrayList<>();
        for (Map.Entry<Long, List<DeviceSignalPort.RestFrame>> entry : windows.entrySet()) {
            List<DeviceSignalPort.RestFrame> window = entry.getValue();
            if (window.size() < MIN_FRAMES_PER_WINDOW || !stepUnchanged(window)) {
                continue;
            }
            Double spread = scatterP95(window);
            if (spread == null || spread > MAX_WINDOW_SPREAD_M) {
                continue;
            }
            Instant start = Instant.ofEpochSecond(entry.getKey() * WINDOW.getSeconds());
            result.add(new StationaryWindow(
                    start, start.plus(WINDOW), window.size(), spread));
        }
        result.sort(java.util.Comparator.comparing(StationaryWindow::windowStart));
        return result;
    }

    // ── #141 estimate-side window spread (D2/D3) ─────────────────────────

    private record WindowSpread(double p90, double p50) {}

    /**
     * Estimate-only spread (#141 D2/D3, review B1/B2): drops null-coordinate
     * frames instead of the whole window, rejects {@code >OUTLIER_BOUND_M}
     * coarse fixes with one re-centring iteration, then reports P90/P50 of
     * the distances to the median centre. {@link #candidates()} keeps the
     * legacy {@link #scatterP95()} semantics untouched.
     */
    static WindowSpread estimateWindowSpread(List<DeviceSignalPort.RestFrame> window) {
        List<DeviceSignalPort.RestFrame> usable = new ArrayList<>();
        for (DeviceSignalPort.RestFrame frame : window) {
            if (frame.latitude() != null && frame.longitude() != null) {
                usable.add(frame);
            }
        }
        if (usable.size() < MIN_FRAMES_PER_WINDOW) {
            return null;
        }
        List<DeviceSignalPort.RestFrame> kept = usable;
        double cLat = median(latitudeOf(kept));
        double cLng = median(longitudeOf(kept));
        for (int round = 0; round < 2; round++) {
            List<DeviceSignalPort.RestFrame> next = new ArrayList<>();
            for (DeviceSignalPort.RestFrame frame : kept) {
                if (MovementPhysics.haversineMeters(
                        frame.latitude().doubleValue(), frame.longitude().doubleValue(),
                        cLat, cLng) <= OUTLIER_BOUND_M) {
                    next.add(frame);
                }
            }
            if (next.size() == kept.size() || next.size() < MIN_FRAMES_PER_WINDOW) {
                break;
            }
            kept = next;
            cLat = median(latitudeOf(kept));
            cLng = median(longitudeOf(kept));
        }
        if (kept.size() < MIN_FRAMES_PER_WINDOW) {
            return null;
        }
        List<Double> distances = new ArrayList<>(kept.size());
        for (DeviceSignalPort.RestFrame frame : kept) {
            distances.add(MovementPhysics.haversineMeters(
                    frame.latitude().doubleValue(), frame.longitude().doubleValue(),
                    cLat, cLng));
        }
        return new WindowSpread(
                percentile(distances, ESTIMATE_WINDOW_PERCENTILE),
                percentile(distances, 0.5));
    }

    // ── shared helpers ────────────────────────────────────────────────────

    private static List<Double> latitudeOf(List<DeviceSignalPort.RestFrame> frames) {
        List<Double> values = new ArrayList<>(frames.size());
        for (DeviceSignalPort.RestFrame frame : frames) {
            values.add(frame.latitude().doubleValue());
        }
        return values;
    }

    private static List<Double> longitudeOf(List<DeviceSignalPort.RestFrame> frames) {
        List<Double> values = new ArrayList<>(frames.size());
        for (DeviceSignalPort.RestFrame frame : frames) {
            values.add(frame.longitude().doubleValue());
        }
        return values;
    }

    private static boolean stepUnchanged(List<DeviceSignalPort.RestFrame> window) {
        Integer reference = null;
        for (DeviceSignalPort.RestFrame frame : window) {
            Integer step = frame.stepNumber();
            if (step == null) {
                continue;
            }
            if (reference == null) {
                reference = step;
            } else if (!Objects.equals(reference, step)) {
                return false;
            }
        }
        return true;
    }

    /** P95 of the distances from the window median centre; null on bad data. */
    private static Double scatterP95(List<DeviceSignalPort.RestFrame> window) {
        List<Double> lats = new ArrayList<>();
        List<Double> lngs = new ArrayList<>();
        for (DeviceSignalPort.RestFrame frame : window) {
            if (frame.latitude() == null || frame.longitude() == null) {
                return null;
            }
            lats.add(frame.latitude().doubleValue());
            lngs.add(frame.longitude().doubleValue());
        }
        double centerLat = median(lats);
        double centerLng = median(lngs);
        List<Double> distances = new ArrayList<>(window.size());
        for (DeviceSignalPort.RestFrame frame : window) {
            distances.add(MovementPhysics.haversineMeters(
                    frame.latitude().doubleValue(), frame.longitude().doubleValue(),
                    centerLat, centerLng));
        }
        return percentile(distances, WINDOW_PERCENTILE);
    }

    private static double median(List<Double> values) {
        List<Double> sorted = new ArrayList<>(values);
        java.util.Collections.sort(sorted);
        int size = sorted.size();
        if (size % 2 == 1) {
            return sorted.get(size / 2);
        }
        return (sorted.get(size / 2 - 1) + sorted.get(size / 2)) / 2.0;
    }

    /** Nearest-rank percentile; callers only pass non-empty lists. */
    static double percentile(List<Double> values, double percentile) {
        List<Double> sorted = new ArrayList<>(values);
        java.util.Collections.sort(sorted);
        int rank = (int) Math.ceil(percentile * sorted.size());
        int index = Math.min(Math.max(rank - 1, 0), sorted.size() - 1);
        return sorted.get(index);
    }

    private static String confidence(int sampleCount, int restSampleCount) {
        if (sampleCount >= 100 && restSampleCount >= 30) {
            return "HIGH";
        }
        if (sampleCount >= 50 && restSampleCount >= 15) {
            return "MEDIUM";
        }
        return "LOW";
    }
}
