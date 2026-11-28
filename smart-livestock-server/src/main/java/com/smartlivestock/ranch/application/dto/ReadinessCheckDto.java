package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.domain.service.ReadinessCheckResult;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Readiness-check payload (spec §5.3): per-check items plus the aggregate
 * hard-gate flags. Times are ISO-8601 with an offset.
 */
public record ReadinessCheckDto(
        boolean passed,
        boolean blocked,
        boolean forced,
        Double gpsAccuracyMedianMeters,
        OffsetDateTime checkedAt,
        List<Item> items,
        List<String> blocking
) {

    public record Item(
            String key,
            String name,
            boolean passed,
            boolean blocking,
            String value,
            String detail
    ) {
    }

    public static ReadinessCheckDto from(ReadinessCheckResult result) {
        List<Item> items = result.items().stream()
                .map(i -> new Item(
                        i.key(), i.name(), i.passed(), i.blocking(), i.value(), i.detail()))
                .toList();
        return new ReadinessCheckDto(
                result.passed(),
                result.blocked(),
                result.forced(),
                result.gpsAccuracyMedianMeters(),
                OffsetDateTime.ofInstant(result.checkedAt(), ZoneOffset.UTC),
                items,
                result.blockingItemKeys());
    }
}
