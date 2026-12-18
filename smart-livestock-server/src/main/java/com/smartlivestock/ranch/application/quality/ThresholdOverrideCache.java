package com.smartlivestock.ranch.application.quality;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Short-TTL in-memory cache for the per-device threshold override
 * (issue #141 B4, Task 8).
 *
 * <p>Why a cache at all: the alert engine resolves E through
 * {@link AutoDeviceQualityProvider} on every fence frame, and the B4
 * injection point adds one {@code device_gps_quality} lookup per resolution
 * — a per-frame DB round trip on the hottest path in the ranch module.
 * The value changes only when a rancher hits PUT/DELETE, i.e. essentially
 * never compared to frame traffic.</p>
 *
 * <p>Why ConcurrentHashMap + 60 s expiry instead of Caffeine: Caffeine is
 * not on the classpath and adding a dependency for one map is not justified
 * (简单为先, plan note). Correctness does not lean on the TTL —
 * {@link ThresholdOverrideService} evicts the device entry on every write —
 * so the worst case is a stale override honored for at most 60 s after a
 * direct out-of-band DB edit, which no production path performs.</p>
 *
 * <p>Single-flight coalescing is deliberately omitted: the loader is a
 * primary-key lookup, so a thundering herd on expiry costs a few cheap
 * reads, not a hotspot.</p>
 */
@Component
public class ThresholdOverrideCache {

    /** Entries live this long; writes evict earlier, so this is only a bound. */
    static final long TTL_MS = 60_000;

    private record Entry(Optional<BigDecimal> override, long expiresAtMs) {
    }

    private final ConcurrentHashMap<Long, Entry> byDevice = new ConcurrentHashMap<>();

    /**
     * Returns the cached override for {@code deviceId}, loading through
     * {@code loader} on first access or expiry. Negative results (no
     * override) are cached too — most devices never get an override and
     * would otherwise hit the DB on every frame.
     */
    public Optional<BigDecimal> get(Long deviceId,
                                    Function<Long, Optional<BigDecimal>> loader) {
        long now = System.currentTimeMillis();
        Entry entry = byDevice.get(deviceId);
        if (entry == null || entry.expiresAtMs() <= now) {
            entry = new Entry(loader.apply(deviceId), now + TTL_MS);
            byDevice.put(deviceId, entry);
        }
        return entry.override();
    }

    /** Drops the entry; called by the override service after every write. */
    public void evict(Long deviceId) {
        byDevice.remove(deviceId);
    }
}
