package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.port.DeviceSignalPort;
import com.smartlivestock.ranch.domain.repository.DeviceCalibrationSessionRepository;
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
import java.util.Optional;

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
 *
 * <p>Lifecycle spec §2.2 (plan Task 9, {@code e-window-semantics} switch):
 * "rolling" (default) keeps the plain 30-day calendar window set — every
 * qualified 2 h window enters the cross-window median, byte-for-byte the
 * pre-Task-9 behaviour. "sliding" keeps only the most recent N qualified
 * windows within maxAge days (N/maxAge from
 * {@code smartlivestock.gps-quality.static-window.*}); the estimate then
 * carries {@code estimationWindowFrom} (the oldest kept window's start) so
 * the persisted {@code window_start} becomes the real dual-component bound
 * {@code max(effective_since, window-set start)} (review ISS-02), and the
 * frames handed to the {@link StaticErrorResolver} shrink to the window set
 * so the CALIBRATION_POINT near-point count lives inside the sliding set
 * (risk R4). A window set without a single qualified window returns empty —
 * the qualification bars are never loosened to make up numbers.</p>
 *
 * <p>Lifecycle spec §2.3 (plan Task 10, sliding mode only): on top of the
 * sliding set the regime-change rule compares the most recent K qualified
 * windows against the whole set — {@code recent < ratio × trailing}
 * (K/ratio from {@code static-window.changepoint-*}) ADOPTS the recent
 * regime: the window set shrinks to those K windows so every statistic is
 * computed from the recent set only ("只用最近 K 窗计算"). One-sided,
 * improvement direction only (OQ5 — a worsening shift is left to
 * recalibration + alerting); at most K windows no decision is made and the
 * full-set median stands (review S3); the trust-start hard cut runs first,
 * the changepoint second — hard cut and changepoint never substitute for
 * each other.</p>
 *
 * <p>T1-A1 (2026-12-28): the trust-start query cut gets ONE narrow exception
 * for the estimate path only — when a fresh, non-invalidated COMPLETED
 * calibration session STARTED before {@code effective_since}, the sample
 * window lower bound becomes {@code max(now − LOOKBACK, session.startedAt)}
 * (the session's own window already predates the trust start, and the
 * binding-time writer would have set the start to that session start had
 * the device been bound then). The stored {@code effective_since} is never
 * rewritten; candidates() stays exempt from the trust cut entirely.</p>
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
    /** T1-A1: session-start exception for the trust-start cut. */
    private final DeviceCalibrationSessionRepository calibrationSessionRepository;
    /** T1-A1: same freshness authority as StaticErrorResolver (ISS-05). */
    private final CalibrationProperties calibrationProperties;
    /** Plan Task 9: e-window-semantics switch + sliding N/maxAge knobs
     *  (instance reads replace the former static-only shape). */
    private final GpsQualityProperties properties;
    /** Plan Task 11: GNSS-link device tiering behind the GNSS-only window
     *  filter (spec §2.4, review ISS-06) — runtime verdict per estimate. */
    private final GnssLinkTierService gnssLinkTierService;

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
        // This query-level cut IS the half-open bucket (spec §2.2, OQ6): a
        // start falling inside a 2 h bucket leaves that bucket's pre-start
        // frames out while its remaining frames still take part in the
        // ≥5-frame qualification below. candidates() below is exempt
        // (review P2-2).
        Instant trustStart = trustStart(deviceId);
        Instant from = TrustStartPolicy.sampleWindowFrom(
                now.minus(LOOKBACK), trustStart);
        // T1-A1: a fresh COMPLETED session that started before the trust
        // start is the calibrated window that trust start should have
        // anchored to; use its start as the sampling lower bound (still
        // floored by the 30-day lookback). Never writes effective_since.
        Instant sessionStart = completedSessionStartBeforeTrust(
                deviceId, trustStart, now);
        if (sessionStart != null) {
            from = TrustStartPolicy.sampleWindowFrom(now.minus(LOOKBACK), sessionStart);
        }
        // Lifecycle spec §2.4 (plan Task 11): GNSS-tier devices query through
        // the hdop presence gate so old-link frames (P50 33–73 m) cannot feed
        // the window qualification of a new-link device (P50 3 m). LEGACY
        // devices and the switch-off state keep the unfiltered query — the
        // observation window is this fetch span [from, now), which in sliding
        // mode fully contains the §2.2 window set.
        List<DeviceSignalPort.RestFrame> frames = gnssLinkTierService
                .filterAppliesOverTelemetry(deviceId, from, now)
                ? deviceSignalPort.findRestFramesGnssOnly(
                        deviceId, from, now, BigDecimal.valueOf(MAX_MOTION_G))
                : deviceSignalPort.findRestFrames(
                        deviceId, from, now, BigDecimal.valueOf(MAX_MOTION_G));
        if (frames.isEmpty()) {
            return null;
        }

        List<QualifiedWindow> qualified = qualifyWindows(bucketByWindow(frames));
        if (qualified.isEmpty()) {
            return null;
        }

        // Lifecycle spec §2.2 (plan Task 9): rolling keeps the plain 30-day
        // calendar window set (byte-for-byte current behaviour); sliding
        // keeps only the most recent N qualified windows within maxAge.
        List<QualifiedWindow> windowSet = qualified;
        List<DeviceSignalPort.RestFrame> estimateFrames = frames;
        Instant estimationWindowFrom = null;
        if (properties.isSlidingWindow()) {
            windowSet = selectSlidingSet(qualified, now,
                    properties.getStaticWindow().getMaxWindows(),
                    Duration.ofDays(properties.getStaticWindow().getMaxAgeDays()));
            // Degenerate (no qualified window inside the sliding set): this
            // source returns empty so the resolver chain falls through —
            // the qualification bar is NEVER loosened to make up numbers.
            if (windowSet.isEmpty()) {
                return null;
            }
            // Lifecycle spec §2.3 (plan Task 10): the regime change runs on
            // the ALREADY-cut sliding set — trust-start hard cut first (the
            // query bound above), changepoint second; the two never
            // substitute for each other. rolling never reaches this branch,
            // so the changepoint is sliding-only by construction.
            windowSet = applyChangepoint(windowSet,
                    properties.getStaticWindow().getChangepointK(),
                    properties.getStaticWindow().getChangepointRatio());
            estimateFrames = framesOf(windowSet);
            estimationWindowFrom = windowSet.get(windowSet.size() - 1).start();
        }

        List<Double> windowSpreads = new ArrayList<>();
        List<Double> windowP50s = new ArrayList<>();
        int qualifyingFrames = 0;
        for (QualifiedWindow window : windowSet) {
            windowSpreads.add(window.spread().p90());
            windowP50s.add(window.spread().p50());
            qualifyingFrames += window.frames().size();
        }

        // D1 (#141): median across windows instead of P95-of-P95s — the old
        // aggregation let the worst movement-contaminated window define E.
        double eP95 = percentile(windowSpreads, 0.5);
        double eP50 = percentile(windowP50s, 0.5);
        String confidence = confidence(estimateFrames.size(), qualifyingFrames);
        // #141 Task 5: the static layer comes from the single-authority
        // resolver chain (SESSION > POINT > P6 > MODEL), so a COMPLETED
        // calibration session beats this provider's own near-point estimate.
        // Sliding hands over the window-set frames only (plan Task 9, R4):
        // near-point counting then stays inside the sliding set instead of
        // a rolling 30-day accumulation.
        StaticErrorResolver.StaticEstimation staticEstimation =
                staticErrorResolver.resolve(deviceId, estimateFrames);
        return new QualityEstimate(
                BigDecimal.valueOf(eP95).setScale(2, RoundingMode.HALF_UP),
                confidence,
                SOURCE,
                estimateFrames.size(),
                now,
                BigDecimal.valueOf(eP50).setScale(2, RoundingMode.HALF_UP),
                qualifyingFrames,
                staticEstimation.eStaticM(),
                staticEstimation.source(),
                estimationWindowFrom);
    }

    /** The stored trust start for the device; null when unset or no row yet. */
    private Instant trustStart(Long deviceId) {
        return qualityRepository.findById(deviceId)
                .map(DeviceGpsQuality::getEffectiveSince)
                .orElse(null);
    }

    /**
     * T1-A1: start of the newest non-invalidated COMPLETED session only when
     * that session started strictly before the stored trust start. The same
     * freshness rule (session-validity-days) and e_p90 presence as
     * StaticErrorResolver keep the exception on the authoritative session.
     */
    private Instant completedSessionStartBeforeTrust(Long deviceId, Instant trustStart, Instant now) {
        if (trustStart == null) {
            return null;
        }
        Optional<DeviceCalibrationSession> session = calibrationSessionRepository
                .findTopByDeviceIdAndStatusAndInvalidatedAtIsNullOrderByEndedAtDesc(
                        deviceId, StaticErrorResolver.STATUS_COMPLETED);
        if (session.isEmpty()) {
            return null;
        }
        DeviceCalibrationSession candidate = session.get();
        Instant endedAt = candidate.getEndedAt();
        Duration validity = Duration.ofDays(calibrationProperties.getSessionValidityDays());
        if (endedAt == null || !endedAt.isAfter(now.minus(validity))
                || candidate.getEP90M() == null) {
            return null;
        }
        Instant startedAt = candidate.getStartedAt();
        if (startedAt == null || !startedAt.isBefore(trustStart)) {
            return null;
        }
        return startedAt;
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

    // ── sliding window set (lifecycle spec §2.2, plan Task 9) ────────────

    /** One window that passed every qualification bar, with its spread. */
    record QualifiedWindow(long bucket, List<DeviceSignalPort.RestFrame> frames,
                           WindowSpread spread) {
        /** UTC-epoch-aligned start of the 2 h bucket. */
        Instant start() {
            return Instant.ofEpochSecond(bucket * WINDOW.getSeconds());
        }
    }

    /** Groups frames into the UTC-epoch-aligned 2 h buckets (unchanged math). */
    static Map<Long, List<DeviceSignalPort.RestFrame>> bucketByWindow(
            List<DeviceSignalPort.RestFrame> frames) {
        Map<Long, List<DeviceSignalPort.RestFrame>> windows = new HashMap<>();
        for (DeviceSignalPort.RestFrame frame : frames) {
            long bucket = frame.reportTime().getEpochSecond() / WINDOW.getSeconds();
            windows.computeIfAbsent(bucket, key -> new ArrayList<>()).add(frame);
        }
        return windows;
    }

    /**
     * The qualification bars, unchanged from the pre-Task-9 inline loop:
     * ≥5 frames + step counter unchanged + window spread P90 ≤ 100 m
     * (motion ≤ 0.15 g is the query filter). NEVER loosened to make up
     * numbers (spec §2.2 degradation rule).
     */
    static List<QualifiedWindow> qualifyWindows(
            Map<Long, List<DeviceSignalPort.RestFrame>> windows) {
        List<QualifiedWindow> qualified = new ArrayList<>();
        for (Map.Entry<Long, List<DeviceSignalPort.RestFrame>> entry : windows.entrySet()) {
            List<DeviceSignalPort.RestFrame> window = entry.getValue();
            if (window.size() < MIN_FRAMES_PER_WINDOW || !stepUnchanged(window)) {
                continue;
            }
            WindowSpread spread = estimateWindowSpread(window);
            if (spread == null || spread.p90() > MAX_WINDOW_SPREAD_M) {
                continue;
            }
            qualified.add(new QualifiedWindow(entry.getKey(), window, spread));
        }
        return qualified;
    }

    /**
     * Sliding set selection (spec §2.2): scan newest → oldest, keep at most
     * {@code maxWindows} qualified windows, and STOP at the first window
     * starting before {@code now − maxAge} — everything older is out. The
     * maxAge cut is window-level (a bucket straddling the cutoff drops
     * whole); the half-open bucket is a trust-start precision rule only,
     * applied at the query bound. {@code maxWindows <= 0} keeps nothing —
     * the source then returns empty rather than loosening a bar.
     */
    static List<QualifiedWindow> selectSlidingSet(List<QualifiedWindow> qualified,
                                                  Instant now, int maxWindows, Duration maxAge) {
        if (maxWindows <= 0) {
            return List.of();
        }
        List<QualifiedWindow> sorted = new ArrayList<>(qualified);
        sorted.sort(java.util.Comparator.comparingLong(QualifiedWindow::bucket).reversed());
        List<QualifiedWindow> kept = new ArrayList<>();
        Instant oldestAllowed = now.minus(maxAge);
        for (QualifiedWindow window : sorted) {
            if (window.start().isBefore(oldestAllowed)) {
                break;
            }
            kept.add(window);
            if (kept.size() >= maxWindows) {
                break;
            }
        }
        return kept;
    }

    /** Flattened frames of a window set, newest window first. */
    static List<DeviceSignalPort.RestFrame> framesOf(List<QualifiedWindow> windowSet) {
        List<DeviceSignalPort.RestFrame> frames = new ArrayList<>();
        for (QualifiedWindow window : windowSet) {
            frames.addAll(window.frames());
        }
        return frames;
    }

    // ── changepoint rule (lifecycle spec §2.3, plan Task 10) ─────────────

    /**
     * Regime-change rule (spec §2.3, plan Task 10 — sliding mode only, the
     * caller decides): recent = nearest-rank median of the window-spread
     * P90s of the MOST RECENT K qualified windows, trailing = median of the
     * whole sliding set. When {@code recent < ratio × trailing} the estimate
     * ADOPTS the recent regime — the returned set shrinks to those K
     * windows, so every downstream statistic (cross-window median, p50,
     * frame counts, the frames handed to the resolver, estimationWindowFrom)
     * is computed from the recent set only ("只用最近 K 窗计算").
     *
     * <p>One-sided, improvement direction only (OQ5): a worsening shift
     * never switches — recent ≥ ratio × trailing keeps the full set, and no
     * automatic E lowering exists anywhere (recalibration + alerting own the
     * worsening case).</p>
     *
     * <p>S3 guard (review S3): at most K qualified windows the recent and
     * trailing sets coincide, so the ratio comparison is meaningless — no
     * decision, the full-set median stands. {@code changepointK <= 0} is
     * treated the same way (no meaningful comparison window). Both knobs
     * come from {@code smartlivestock.gps-quality.static-window.changepoint-*}
     * (Task 1); a non-positive K or a ratio ≤ 0 simply never fires.</p>
     *
     * <p>The input set may be in any order — the rule sorts by bucket
     * descending itself and returns the adopted windows newest-first (the
     * caller relies on the last element being the oldest for
     * {@code estimationWindowFrom}).</p>
     */
    static List<QualifiedWindow> applyChangepoint(List<QualifiedWindow> windowSet,
                                                  int changepointK, double changepointRatio) {
        // S3: with ≤ K windows recent and trailing are the same set — keep
        // the full set. Also the conservative path for a non-positive K.
        if (changepointK <= 0 || windowSet.size() <= changepointK) {
            return windowSet;
        }
        List<QualifiedWindow> sorted = new ArrayList<>(windowSet);
        sorted.sort(java.util.Comparator.comparingLong(QualifiedWindow::bucket).reversed());
        List<QualifiedWindow> recent = new ArrayList<>(sorted.subList(0, changepointK));
        // Same aggregation the estimate itself uses for E (nearest-rank
        // median of per-window P90 spreads, #141 D1/D2).
        double trailing = percentile(windowSpreadP90s(windowSet), 0.5);
        double recentMedian = percentile(windowSpreadP90s(recent), 0.5);
        // Strictly improvement-side: equal or worse never switches (OQ5).
        if (recentMedian < changepointRatio * trailing) {
            return recent;
        }
        return windowSet;
    }

    /** Window-spread P90s of a window set, in the set's own order. */
    private static List<Double> windowSpreadP90s(List<QualifiedWindow> windows) {
        List<Double> spreads = new ArrayList<>(windows.size());
        for (QualifiedWindow window : windows) {
            spreads.add(window.spread().p90());
        }
        return spreads;
    }

    /**
     * Sliding-set frames of a raw rest-frame list (plan Task 9, R4): the
     * shared entry point for the CALIBRATION_POINT standalone path, which
     * must count its near-point frames inside the SAME window set the
     * estimate uses — never across the whole rolling 30 days.
     */
    static List<DeviceSignalPort.RestFrame> slidingSetFrames(
            List<DeviceSignalPort.RestFrame> frames, Instant now,
            GpsQualityProperties properties) {
        List<QualifiedWindow> windowSet = selectSlidingSet(
                qualifyWindows(bucketByWindow(frames)), now,
                properties.getStaticWindow().getMaxWindows(),
                Duration.ofDays(properties.getStaticWindow().getMaxAgeDays()));
        return framesOf(windowSet);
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
