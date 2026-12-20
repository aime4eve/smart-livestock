package com.smartlivestock.ranch.application.quality;

import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;
import com.smartlivestock.ranch.domain.repository.DeviceGpsQualityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * P6 static source (issue #141, spec §5.4): a device's own reported GPS
 * accuracy over the last 7 days — when at least {@link #MIN_FRAMES} fixes
 * carry a non-null accuracy, the P90 of those samples is a plausible static
 * error candidate (clamped into [5, 50] m).
 *
 * <p>Deliberately NOT a {@link DeviceQualityProvider} and NOT part of the
 * AUTO envelope chain (review B2): it is consumed only by the
 * {@link StaticErrorResolver} at static priority 3, behind the
 * {@code smartlivestock.gps-quality.p6-enabled} grey-scale switch (B6,
 * default off). Accuracy samples are pulled as a list and aggregated in
 * memory — bounded by the 7-day window (at most a few thousand fixes per
 * device), so no dedicated count/percentile query is needed; the existing
 * {@code GpsLogRepository.findAccuraciesByDeviceIds} read is reused.</p>
 *
 * <p>Lifecycle spec §2.1 (plan Task 8): the 7-day sample window intersects
 * the per-device trust start — {@code max(now − 7d, effective_since)} —
 * so pre-trust claimed accuracies cannot lower-bound the P90 estimate.</p>
 *
 * <p>Lifecycle spec §2.4 (plan Task 11): GNSS-tier devices additionally
 * sample hdop-bearing frames only ({@code GnssLinkTierService} verdict over
 * this same sample window); LEGACY devices keep the unfiltered read.</p>
 */
@Component
@RequiredArgsConstructor
public class ReportedAccuracyStaticSource {

    /** Minimum non-null accuracy frames before the P90 is trusted (spec §5.4). */
    static final int MIN_FRAMES = 50;
    /** Rolling window of the accuracy sample (spec §5.4). */
    static final Duration LOOKBACK = Duration.ofDays(7);
    /** Reported-accuracy P90, matching the other static sources' percentile semantics. */
    static final double P90 = 0.90;

    private final GpsLogRepository gpsLogRepository;
    private final DeviceGpsQualityRepository qualityRepository;
    /** Plan Task 11: GNSS-link device tiering behind the GNSS-only window
     *  filter (spec §2.4, review ISS-06) — runtime verdict per lookup. */
    private final GnssLinkTierService gnssLinkTierService;

    /** Empty when fewer than {@link #MIN_FRAMES} accuracy fixes exist in the window. */
    public Optional<BigDecimal> estimate(Long deviceId) {
        if (deviceId == null) {
            return Optional.empty();
        }
        Instant now = Instant.now();
        // Lifecycle spec §2.1 (plan Task 8): 7d ∩ effective_since.
        Instant from = TrustStartPolicy.sampleWindowFrom(
                now.minus(LOOKBACK), trustStart(deviceId));
        // Lifecycle spec §2.4 (plan Task 11): GNSS-tier devices sample only
        // hdop-bearing accuracies — old-link frames claim 15–37 m while
        // scattering 89–184 m (512@0fb98e) and would systematically low-ball
        // the P90. LEGACY devices and the switch-off state keep the
        // unfiltered query; the tier observation window is this same sample
        // window [from, now].
        List<BigDecimal> accuracies = gnssLinkTierService
                .filterAppliesOverGpsLogs(deviceId, from, now)
                ? gpsLogRepository.findAccuraciesByDeviceIdsGnssOnly(
                        List.of(deviceId), from, now)
                : gpsLogRepository.findAccuraciesByDeviceIds(
                        List.of(deviceId), from, now);
        if (accuracies == null || accuracies.size() < MIN_FRAMES) {
            return Optional.empty();
        }
        return Optional.of(GpsQualityProperties.clampStatic(percentile(accuracies, P90)));
    }

    /** The stored trust start for the device; null when unset or no row yet. */
    private Instant trustStart(Long deviceId) {
        return qualityRepository.findById(deviceId)
                .map(DeviceGpsQuality::getEffectiveSince)
                .orElse(null);
    }

    /** Nearest-rank percentile, same semantics as the provider's helper. */
    private static BigDecimal percentile(List<BigDecimal> values, double percentile) {
        List<BigDecimal> sorted = new ArrayList<>(values);
        sorted.sort(BigDecimal::compareTo);
        int rank = (int) Math.ceil(percentile * sorted.size());
        int index = Math.min(Math.max(rank - 1, 0), sorted.size() - 1);
        return sorted.get(index);
    }
}
