package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.domain.model.Alert;
import com.smartlivestock.ranch.domain.model.AlertStatus;
import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.GpsFixSample;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Issue #140 location evidence: before a zone fence may open a new exit
 * episode (or hold one), the engine must see that the animal actually
 * entered this fence's outline at some point. Without that gate a GPS
 * drift frame outside the outline would open an exit alert for an animal
 * that never was inside.
 *
 * <p>Three independent pieces of evidence, checked in order — the first
 * satisfied wins and no further lookup runs:</p>
 * <ul>
 *   <li>{@code POSITION} — the previous or the current credible fix is
 *       inside / APPROACHING the fence (the association predicate).</li>
 *   <li>{@code ACTIVE_EPISODE} — the animal already has an ACTIVE alert
 *       row on this fence (any phase): an episode exists, no new evidence
 *       is needed.</li>
 *   <li>{@code HISTORY} — at least one quality-passing GPS fix of the last
 *       {@link #LOOKBACK} days inside the fence's padded bounding box is
 *       inside / APPROACHING the fence.</li>
 * </ul>
 * {@code NONE} means no evidence: the caller must not open a new zone-exit
 * episode.
 *
 * <p>Fixes are queried per livestock, not per device: the port resolves the
 * installation segments overlapping the window, so a re-bound collar keeps
 * the animal's history under its previous collar while a new animal never
 * inherits the old one's rows.</p>
 *
 * <p>Accuracy deliberately does not exclude a history sample: some firmware
 * units report inflated accuracy values, and the engine treats accuracy as
 * a capped participant rather than an excluder — the history filter keeps
 * the same attitude. HDOP and satellite count follow the engine's
 * frame-quality caliber ({@code ThreeLevelFenceAlertEngine.FRAME_*}):
 * null means unknown and never excludes.</p>
 *
 * <p>Read-only by design: no writes, no state. Boundary fences are the
 * caller's concern (the engine scopes this check to zone fences). Port
 * failures propagate — a failed lookup must not read as "no evidence".</p>
 */
@Component
@RequiredArgsConstructor
public class FenceEntryEvidenceService {

    /** How far back a historical fix still counts as entry evidence. */
    static final Duration LOOKBACK = Duration.ofDays(7);

    /** Bounding-box margin on top of the buffer band, in metres. */
    static final double BOX_MARGIN_METERS = 20.0;

    /** Rough metres per degree of latitude for the box padding. */
    static final double METERS_PER_DEGREE = 110_000.0;

    private final FenceAssociationService associationService;
    private final AlertRepository alertRepository;
    private final IoTQueryPort ioTQueryPort;

    /** Verdict of {@link #evaluate}: the first satisfied evidence kind. */
    public enum Evidence {
        /** Previous or current credible fix inside / APPROACHING. */
        POSITION,
        /** The animal has an ACTIVE alert row on this fence (any phase). */
        ACTIVE_EPISODE,
        /** A quality-passing recent fix inside the padded box is inside / APPROACHING. */
        HISTORY,
        /** No evidence at all. */
        NONE
    }

    /**
     * Location evidence for one (livestock, fence) pair at the frame's time.
     * Read-only; the first satisfied evidence short-circuits the rest.
     */
    public Evidence evaluate(FenceAlertContext context, Fence fence) {
        // Evidence 1 — position: previous or current fix inside / APPROACHING.
        if (associationService.isInsideOrApproaching(fence, context.previous())
                || associationService.isInsideOrApproaching(fence, context.position())) {
            return Evidence.POSITION;
        }
        // Evidence 2 — an episode is already open (any phase): nothing new to prove.
        boolean hasActiveEpisode = alertRepository
                .findByLivestockIdAndFenceId(context.livestock().getId(), fence.getId()).stream()
                .anyMatch(alert -> alert.getStatus() == AlertStatus.ACTIVE);
        if (hasActiveEpisode) {
            return Evidence.ACTIVE_EPISODE;
        }
        return historyEvidence(context, fence);
    }

    /**
     * Evidence 3 — history: one quality-passing fix of the last
     * {@link #LOOKBACK} days, read through the padded bounding box of the
     * fence's vertices, inside / APPROACHING the fence.
     */
    private Evidence historyEvidence(FenceAlertContext context, Fence fence) {
        List<GpsCoordinate> vertices = fence.getVertices();
        if (vertices == null || vertices.size() < 3) {
            return Evidence.NONE;
        }
        Instant to = context.recordedAt() == null ? Instant.now() : context.recordedAt();
        Instant from = to.minus(LOOKBACK);
        double latMin = Double.POSITIVE_INFINITY;
        double latMax = Double.NEGATIVE_INFINITY;
        double lngMin = Double.POSITIVE_INFINITY;
        double lngMax = Double.NEGATIVE_INFINITY;
        for (GpsCoordinate vertex : vertices) {
            double lat = vertex.latitude().doubleValue();
            double lng = vertex.longitude().doubleValue();
            latMin = Math.min(latMin, lat);
            latMax = Math.max(latMax, lat);
            lngMin = Math.min(lngMin, lng);
            lngMax = Math.max(lngMax, lng);
        }
        // Non-positive buffer counts as 0: the margin alone still pads the box.
        double padMeters = Math.max(fence.getBufferDistance(), 0) + BOX_MARGIN_METERS;
        double latPad = padMeters / METERS_PER_DEGREE;
        double centerLat = (latMin + latMax) / 2;
        double lngPad = padMeters / (METERS_PER_DEGREE * Math.cos(Math.toRadians(centerLat)));
        List<GpsFixSample> samples = ioTQueryPort.findGpsFixesInBoxForLivestock(
                context.livestock().getId(), from, to,
                BigDecimal.valueOf(latMin - latPad), BigDecimal.valueOf(latMax + latPad),
                BigDecimal.valueOf(lngMin - lngPad), BigDecimal.valueOf(lngMax + lngPad));
        for (GpsFixSample sample : samples) {
            if (!qualityPasses(sample) || sample.lat() == null || sample.lng() == null) {
                continue;
            }
            if (associationService.isInsideOrApproaching(fence,
                    new GpsCoordinate(sample.lat(), sample.lng()))) {
                return Evidence.HISTORY;
            }
        }
        return Evidence.NONE;
    }

    /**
     * Frame-quality caliber of the engine's gate ({@code FRAME_MAX_HDOP} /
     * {@code FRAME_MIN_SATELLITES}): null indicators mean unknown and never
     * exclude. Accuracy is not an excluder — firmware-inflated values stay
     * as harmless as in the engine's capped participation.
     */
    private static boolean qualityPasses(GpsFixSample sample) {
        if (sample.hdop() != null
                && sample.hdop().doubleValue() > ThreeLevelFenceAlertEngine.FRAME_MAX_HDOP) {
            return false;
        }
        return sample.satelliteCount() == null
                || sample.satelliteCount() >= ThreeLevelFenceAlertEngine.FRAME_MIN_SATELLITES;
    }
}
