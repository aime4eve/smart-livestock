package com.smartlivestock.ranch.domain.model;

/**
 * Fence-alert movement state machine carried on the livestock
 * (issue #23; rules ruled 2026-11-30, note_2154 / note_2156).
 *
 * <p>"Trusted" means the implied speed from the previous credible fix is
 * within the animal's alert threshold (its own movement profile, or the
 * species ceiling while none is learned). "Continuous" means that speed
 * could be inferred at all: there is a previous credible fix and the gap
 * is at most {@code MovementPhysics.MAX_SPEED_INFERENCE_INTERVAL}.
 * Transitions:
 * <pre>
 *   any       + trusted, not continuous   → NORMAL   (re-baseline, no alert)
 *   DRIFT     + trusted                   → NORMAL   (re-baseline, no alert)
 *   RECOVERING+ trusted                   → NORMAL   (re-baseline, no alert)
 *   TRANSPORT + trusted                   → RECOVERING
 *   NORMAL    + trusted                   → NORMAL   (evaluated against fences)
 *   NORMAL    + untrusted                 → DRIFT
 *   DRIFT     + untrusted, same heading   → TRANSPORT (3 drift fixes in a row)
 *   DRIFT     + untrusted                 → DRIFT
 *   TRANSPORT + untrusted                 → TRANSPORT
 *   RECOVERING+ untrusted                 → TRANSPORT
 * </pre>
 * DRIFT keeps the credible position where it was (a jump must not drag
 * it); TRANSPORT and RECOVERING advance it so a transported animal is not
 * frozen at its departure point. A fence alert is only evaluated on a
 * NORMAL → NORMAL trusted, continuous fix: drift, transport and long gaps
 * break continuity, so the fix that ends them re-baselines without alert.
 */
public enum MovementState {
    NORMAL,
    DRIFT,
    TRANSPORT,
    RECOVERING;

    /**
     * State after a fix.
     *
     * @param trusted    implied speed within the animal's threshold
     * @param continuous previous credible fix exists and the gap is inferable
     * @param sameHeading three drift fixes in a row and the last two steps
     *                    head the same way (ignored unless untrusted)
     */
    public static MovementState next(MovementState current, boolean trusted, boolean continuous,
                                     boolean sameHeading) {
        if (trusted) {
            return switch (current) {
                case TRANSPORT -> continuous ? RECOVERING : NORMAL;
                default -> NORMAL;
            };
        }
        return switch (current) {
            case NORMAL -> DRIFT;
            case DRIFT -> sameHeading ? TRANSPORT : DRIFT;
            default -> TRANSPORT;
        };
    }

    /** Whether a fix landing in this state advances the credible position. */
    public boolean advancesPosition() {
        return this != DRIFT;
    }

    /** Whether this fix-to-fix transition may raise a fence alert. */
    public static boolean evaluatesAlerts(MovementState from, MovementState to, boolean continuous) {
        return from == NORMAL && to == NORMAL && continuous;
    }
}
