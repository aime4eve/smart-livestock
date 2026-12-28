package com.smartlivestock.ranch.application.fence;

import com.smartlivestock.ranch.domain.model.Fence;
import com.smartlivestock.ranch.domain.model.FenceState;
import com.smartlivestock.ranch.domain.model.GpsCoordinate;
import com.smartlivestock.ranch.domain.service.FenceStateClassifier;
import com.smartlivestock.ranch.domain.service.SignedDistanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Issue #78 §4.8: a fence is associated with an animal when the previous or
 * current credible fix is inside / APPROACHING it, or when the animal already
 * has a recent FENCE_* alert for it. Unassociated fences never raise an exit
 * alert, which prevents farm-wide fan-out.
 *
 * <p>{@code alertedFenceIds} is supplied by the caller: fence ids with any
 * FENCE_BREACH / FENCE_APPROACH alert (any status, including DISMISSED /
 * AUTO_RESOLVED) in the last 7 days (R2). The 7-day window and status filter
 * belong to the caller (T9).</p>
 *
 * <p>A malformed fence (bad ring, bufferDistance &lt;= 0) is skipped with a
 * warning and treated as unassociated; it must not abort the whole fix
 * (P2 review M1).</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FenceAssociationService {

    private final SignedDistanceService signedDistanceService;
    private final FenceStateClassifier classifier;

    public Set<Long> associate(GpsCoordinate previous, GpsCoordinate current,
                               List<Fence> fences, Set<Long> alertedFenceIds) {
        Set<Long> associated = new HashSet<>(alertedFenceIds);
        for (Fence fence : fences) {
            // Associate when the animal is (or was) inside/APPROACHING this
            // fence. A fix that is merely outside does not associate a fence:
            // that is what prevents farm-wide fan-out (issue #78 §4.8).
            if (isInsideOrApproaching(fence, previous) || isInsideOrApproaching(fence, current)) {
                associated.add(fence.getId());
            }
        }
        return associated;
    }

    /**
     * Issue #53: batch inside test for fence-creation initialization. The
     * anti fan-out rule (#78 §4.8) does not apply here — a fence created
     * around existing animals must be associated with them immediately, or
     * its exits never alert. Returns the ids of animals whose credible fix is
     * inside / APPROACHING the fence; malformed positions are skipped.
     */
    public List<Long> filterInsideLivestock(Fence fence, Map<Long, GpsCoordinate> positions) {
        List<Long> inside = new java.util.ArrayList<>();
        for (Map.Entry<Long, GpsCoordinate> entry : positions.entrySet()) {
            if (isInsideOrApproaching(fence, entry.getValue())) {
                inside.add(entry.getKey());
            }
        }
        return inside;
    }

    /**
     * Issue #140: shared inside predicate — true when the point is inside
     * the polygon or still inside its approach band (states SAFE or
     * APPROACHING). Null points, non-positive buffers and malformed rings
     * yield false, matching the association semantics above.
     */
    public boolean isInsideOrApproaching(Fence fence, GpsCoordinate point) {
        if (point == null) {
            return false;
        }
        if (fence.getBufferDistance() <= 0) {
            log.warn("Skipping fence {} with non-positive bufferDistance {}",
                    fence.getId(), fence.getBufferDistance());
            return false;
        }
        SignedDistanceService.FenceDistance distance =
                signedDistanceService.evaluate(fence, point);
        if (!distance.valid()) {
            return false;
        }
        FenceState state = classifier.classify(
                distance.signedDistance(), fence.getBufferDistance());
        return state == FenceState.SAFE || state == FenceState.APPROACHING;
    }
}
