package com.smartlivestock.ranch.domain.service;

import java.time.Instant;
import java.util.List;

/**
 * Outcome of the five readiness checks.
 *
 * @param passed  true only when every item passed
 * @param blocked true when at least one blocking (hard) item failed
 * @param forced  true when at least one soft item failed but no hard one did
 * @param checkedAt time the checks ran
 * @param items   per-check results in spec order
 * @param gpsAccuracyMedianMeters median accuracy over the sample window, null without samples
 */
public record ReadinessCheckResult(
        boolean passed,
        boolean blocked,
        boolean forced,
        Instant checkedAt,
        List<Item> items,
        Double gpsAccuracyMedianMeters
) {

    /**
     * @param key      stable check key, e.g. GEOMETRY
     * @param name     display name
     * @param passed   whether the check itself passed
     * @param blocking true for the three hard gates, false for the soft ones
     * @param value    measured value summary
     * @param detail   human readable explanation
     */
    public record Item(
            String key,
            String name,
            boolean passed,
            boolean blocking,
            String value,
            String detail
    ) {
    }

    public List<String> blockingItemKeys() {
        return items.stream()
                .filter(item -> item.blocking() && !item.passed())
                .map(Item::key)
                .toList();
    }

    public List<String> failedItemKeys() {
        return items.stream()
                .filter(item -> !item.passed())
                .map(Item::key)
                .toList();
    }
}
