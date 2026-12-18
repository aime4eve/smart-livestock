package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;
import com.smartlivestock.ranch.domain.model.DeviceGpsQuality;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Three-layer quality view of one device (issue #141, spec §4, Task 10):
 * the persisted {@code device_gps_quality} layers (static baseline +
 * envelope diagnostics) plus the last completed calibration session, the
 * threshold-override state and the display baseline the engine actually
 * injects today.
 *
 * <p>{@code currentBaselineM} is the display value of the static threshold:
 * the override while it is valid, otherwise E_static. It deliberately does
 * not fold in the per-frame HDOP coefficient or the accuracy cap — those
 * are evaluated per frame inside the engine; this is the calibration
 * baseline the rancher adjusts, so the field is named
 * {@code currentBaselineM} rather than {@code currentThresholdM}.</p>
 */
public record QualityLayersDto(
        BigDecimal eStaticM,
        String eStaticSource,
        BigDecimal eP95M,
        BigDecimal eP50M,
        String confidence,
        Integer sampleCount,
        Integer restSampleCount,
        OffsetDateTime updatedAt,
        LastSession lastSession,
        Threshold threshold,
        BigDecimal currentBaselineM
) {

    /**
     * Summary of the most recent COMPLETED calibration session
     * (startedAt/endedAt/frameCount/eP90); {@code null} when the device
     * has never completed a session.
     */
    public record LastSession(
            OffsetDateTime startedAt,
            OffsetDateTime endedAt,
            Integer frameCount,
            BigDecimal eP90M
    ) {
    }

    /**
     * Threshold-override state for the UI (reused from
     * {@code ThresholdOverrideService.status}, Task 8): the persisted
     * adjustment plus whether the engine currently applies it.
     */
    public record Threshold(
            BigDecimal overrideM,
            boolean overrideValid,
            BigDecimal guardrailMinM,
            BigDecimal guardrailMaxM
    ) {
    }

    public static QualityLayersDto of(DeviceGpsQuality row,
                                      ThresholdOverrideStatus override,
                                      DeviceCalibrationSession lastSession) {
        BigDecimal baseline = override != null && override.overrideValid()
                && override.thresholdOverrideM() != null
                ? override.thresholdOverrideM()
                : row.getEStaticM();
        return new QualityLayersDto(
                row.getEStaticM(),
                row.getEStaticSource(),
                row.getEP95M(),
                row.getEP50M(),
                row.getConfidence(),
                row.getSampleCount(),
                row.getRestSampleCount(),
                toOffset(row.getUpdatedAt()),
                lastSession == null ? null : new LastSession(
                        toOffset(lastSession.getStartedAt()),
                        toOffset(lastSession.getEndedAt()),
                        lastSession.getFrameCount(),
                        lastSession.getEP90M()),
                override == null ? null : new Threshold(
                        override.thresholdOverrideM(),
                        override.overrideValid(),
                        override.guardrailMinM(),
                        override.guardrailMaxM()),
                baseline);
    }

    private static OffsetDateTime toOffset(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
