package com.smartlivestock.datagen.application;

import com.smartlivestock.datagen.domain.model.ScenarioType;
import com.smartlivestock.datagen.domain.port.dto.ActiveInstallationInfo;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
class SynthesisState {
    enum DemoHealthEvent { NONE, FEVER, MOTILITY_DROP }
    enum MovementMode { IN_FENCE, EXCURSION, RETURN }

    long livestockId;
    double tempBaselineOffset;
    long motilityBaseline;
    int batteryLevel;
    int batteryVoltage;
    double currentLat;
    double currentLng;
    ScenarioType activeType;
    Instant eventStart;
    Instant eventEnd;
    Instant fenceExcursionStart;
    Instant fenceExcursionEnd;
    MovementMode movementMode = MovementMode.IN_FENCE;
    Long activeFenceId;
    DemoHealthEvent demoHealthEvent = DemoHealthEvent.NONE;
    Instant demoHealthEventStart;
    Instant demoHealthEventEnd;
    boolean trackerPositionInitialized;
    /** Position before this tick's baseline wander: the fence overlay steps from here (issue #23). */
    double preWanderLat;
    double preWanderLng;
    /** Fence scenario walked target (issue #23: exits are walked, not teleported). */
    Instant fenceTargetEventStart;
    Long fenceTargetFenceId;
    double fenceTargetLat;
    double fenceTargetLng;

    private SynthesisState() {}

    static SynthesisState create(Long livestockId, ActiveInstallationInfo inst) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        SynthesisState s = new SynthesisState();
        s.livestockId = livestockId;
        s.tempBaselineOffset = rng.nextDouble(-0.3, 0.3);
        s.motilityBaseline = (long) (rng.nextDouble(2.5, 3.5) * 100000);
        s.batteryLevel = rng.nextInt(70, 101);
        s.batteryVoltage = rng.nextInt(3200, 3601);

        // Initialize GPS position from livestock's last known location
        if (inst.latitude() != null && inst.longitude() != null) {
            s.currentLat = inst.latitude();
            s.currentLng = inst.longitude();
        } else {
            // Fallback: default farm center (长沙附近)
            log.warn("Livestock [{}] has no last position, defaulting to 28.229, 112.938", livestockId);
            s.currentLat = 28.229;
            s.currentLng = 112.938;
        }
        return s;
    }

    boolean isInEvent(Instant now) {
        return activeType != null && now.isAfter(eventStart) && now.isBefore(eventEnd);
    }

    /**
     * True on the very tick an event of the given type starts on this animal.
     * The fence overlay moves on that tick too (issue #23): a 30-minute
     * event on a device reporting every 30 minutes would otherwise never
     * move at all. Other overlays keep the original semantics, where the
     * starting tick is still baseline.
     */
    boolean startsEventNow(ScenarioType type, Instant now) {
        return activeType == type && eventStart != null && eventStart.equals(now);
    }

    double eventProgress(Instant now) {
        if (activeType == null) return 0;
        long total = Duration.between(eventStart, eventEnd).getSeconds();
        long elapsed = Duration.between(eventStart, now).getSeconds();
        return total > 0 ? Math.min(1.0, (double) elapsed / total) : 0;
    }

    boolean isOnFenceExcursion(Instant now) {
        return fenceExcursionStart != null && now.isAfter(fenceExcursionStart)
                && now.isBefore(fenceExcursionEnd);
    }

    double demoHealthEventProgress(Instant now) {
        if (demoHealthEvent == DemoHealthEvent.NONE || demoHealthEventStart == null) return 0;
        long total = Duration.between(demoHealthEventStart, demoHealthEventEnd).getSeconds();
        long elapsed = Duration.between(demoHealthEventStart, now).getSeconds();
        if (total <= 0 || elapsed < 0) return 0;
        return Math.min(1.0, (double) elapsed / total);
    }
}
