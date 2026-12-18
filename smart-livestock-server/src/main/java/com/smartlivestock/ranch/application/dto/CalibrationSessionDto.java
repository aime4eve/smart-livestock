package com.smartlivestock.ranch.application.dto;

import com.smartlivestock.ranch.domain.model.DeviceCalibrationSession;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Calibration session view (issue #141, spec §5: create / detail /
 * finish / abandon). {@code frameCount}, {@code basisLat}/{@code basisLng},
 * {@code scatterP90M} and {@code anchorDistanceM} are the live statistics:
 * while the session is IN_PROGRESS they are computed on the fly from
 * gps_logs over [started_at, now] — the session table never stores frames
 * incrementally; once terminal they come from the persisted row.
 */
public record CalibrationSessionDto(
        Long id,
        Long deviceId,
        Long farmId,
        BigDecimal anchorLat,
        BigDecimal anchorLng,
        BigDecimal basisLat,
        BigDecimal basisLng,
        OffsetDateTime startedAt,
        OffsetDateTime endedAt,
        String status,
        Integer frameCount,
        Double scatterP90M,
        Double anchorDistanceM,
        BigDecimal eP90M,
        String abortReason,
        String source,
        Long createdBy,
        OffsetDateTime createdAt
) {

    /**
     * Session frame statistics for one point in time: frame cluster median
     * (basis), nearest-rank P90 of frame-to-basis distances and the
     * median-to-anchor distance (the 50 m keep-in gauge).
     */
    public record Stats(
            int frameCount,
            BigDecimal basisLat,
            BigDecimal basisLng,
            Double scatterP90M,
            Double anchorDistanceM
    ) {
        public static final Stats EMPTY = new Stats(0, null, null, null, null);
    }

    public static CalibrationSessionDto of(DeviceCalibrationSession session, Stats stats) {
        return new CalibrationSessionDto(
                session.getId(),
                session.getDeviceId(),
                session.getFarmId(),
                session.getAnchorLat(),
                session.getAnchorLng(),
                stats.basisLat() != null ? stats.basisLat() : session.getBasisLat(),
                stats.basisLng() != null ? stats.basisLng() : session.getBasisLng(),
                toOffset(session.getStartedAt()),
                toOffset(session.getEndedAt()),
                session.getStatus(),
                stats.frameCount(),
                stats.scatterP90M(),
                stats.anchorDistanceM(),
                session.getEP90M(),
                session.getAbortReason(),
                session.getSource(),
                session.getCreatedBy(),
                toOffset(session.getCreatedAt()));
    }

    private static OffsetDateTime toOffset(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
