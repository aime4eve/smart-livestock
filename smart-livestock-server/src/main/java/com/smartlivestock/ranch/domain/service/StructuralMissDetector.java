package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.port.IoTQueryPort;
import com.smartlivestock.ranch.domain.port.dto.TrackDraftPoint;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Structural-miss attribution for expired controlled events (spec §6.5).
 *
 * <p>A MISS is structural — not an algorithm false negative — when the
 * animal was already inside <em>another</em> active fence of the same farm
 * during the pairing window. The site fence itself is excluded: a point
 * inside it proves the breach should have fired, which is exactly the
 * algorithm miss we want to keep in the denominator.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StructuralMissDetector {

    private final FenceRepository fenceRepository;
    private final IoTQueryPort iotQueryPort;

    /**
     * @return {@code true} when at least one GPS point of the event's
     *         livestock falls inside another ACTIVE fence within
     *         {@code [occurredAt, windowEndAt]}
     */
    public boolean isStructuralMiss(FenceValidationSession session, FenceValidationEvent event) {
        return findContainingOtherFence(session, event).isPresent();
    }

    /**
     * Same decision as {@link #isStructuralMiss} but exposes which fence
     * absorbed the animal, so future report code can name it.
     */
    public Optional<Fence> findContainingOtherFence(
            FenceValidationSession session, FenceValidationEvent event) {
        if (session == null || event == null) {
            return Optional.empty();
        }
        Long livestockId = event.getLivestockId();
        Instant from = event.getOccurredAt();
        Instant to = event.getWindowEndAt();
        if (livestockId == null || from == null || to == null || to.isBefore(from)) {
            return Optional.empty();
        }
        List<Fence> candidates = fenceRepository.findByFarmId(session.getFarmId()).stream()
                .filter(fence -> fence.isActive()
                        && !Objects.equals(fence.getId(), session.getSiteFenceId()))
                .toList();
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        List<TrackDraftPoint> points = iotQueryPort.findGpsPointsByLivestockId(livestockId, from, to);
        if (points == null || points.isEmpty()) {
            return Optional.empty();
        }
        for (TrackDraftPoint point : points) {
            if (point == null || point.lat() == null || point.lng() == null) {
                continue;
            }
            GpsCoordinate coordinate = new GpsCoordinate(point.lat(), point.lng());
            for (Fence fence : candidates) {
                if (fence.contains(coordinate)) {
                    log.debug("Structural miss: livestock {} observed inside fence {} during event {}",
                            livestockId, fence.getId(), event.getId());
                    return Optional.of(fence);
                }
            }
        }
        return Optional.empty();
    }
}
