package com.smartlivestock.ranch.domain.model;

/**
 * Fence-alert movement state machine carried on the livestock
 * (issue #23, confirmed movement rules 2026-11-30).
 *
 * <p>"Trusted" means the implied speed from the previous credible fix is
 * within the species ceiling. Transitions:
 * <pre>
 *   current      + trusted fix   → NORMAL
 *   NORMAL       + untrusted fix → SUSPECT
 *   SUSPECT      + untrusted fix → TRANSPORT
 *   TRANSPORT    + untrusted fix → TRANSPORT
 *   RECOVERING   + untrusted fix → TRANSPORT
 *   TRANSPORT    + trusted fix   → RECOVERING
 *   RECOVERING   + trusted fix   → NORMAL
 * </pre>
 * SUSPECT keeps the credible position where it was (a single jump must not
 * drag it); TRANSPORT and RECOVERING advance it so a transported animal is
 * not frozen at its departure point. Fence alerts are only evaluated in
 * NORMAL, so two trusted fixes in a row end a transport before any alert.
 */
public enum MovementState {
    NORMAL,
    SUSPECT,
    TRANSPORT,
    RECOVERING;

    /** State after a fix with the given trust level. */
    public MovementState next(boolean trusted) {
        if (!trusted) {
            return this == NORMAL ? SUSPECT : TRANSPORT;
        }
        return switch (this) {
            case TRANSPORT -> RECOVERING;
            default -> NORMAL;
        };
    }

    /** Whether a fix landing in this state advances the credible position. */
    public boolean advancesPosition() {
        return this != SUSPECT;
    }

    /** Whether a fix landing in this state is evaluated against the fences. */
    public boolean evaluatesAlerts() {
        return this == NORMAL;
    }
}
