package com.smartlivestock.ranch.domain.model;

/**
 * Fence-alert movement state machine carried on the livestock
 * (issue #23, confirmed movement rules 2026-11-30).
 *
 * <p>"Trusted" means the implied speed from the previous credible fix is
 * within the species ceiling. Transitions:
 * <pre>
 *   any          + trusted fix                     → RECOVERING when TRANSPORT, else NORMAL
 *   NORMAL       + untrusted fix                   → SUSPECT
 *   SUSPECT      + untrusted fix, continuing away  → TRANSPORT
 *   SUSPECT      + untrusted fix, not further      → SUSPECT
 *   TRANSPORT    + untrusted fix                   → TRANSPORT
 *   RECOVERING   + untrusted fix                   → TRANSPORT
 * </pre>
 * SUSPECT keeps the credible position where it was (a single jump must not
 * drag it). A second untrusted fix only counts as a transport when it is
 * FURTHER from the held credible point than the previous fix was: a vehicle
 * keeps moving away, whereas a defective device reports the same jump point
 * again (test device 359: A A B A B B A). TRANSPORT and RECOVERING advance
 * the credible position so a transported animal is not frozen at its
 * departure point. Fence alerts are only evaluated in NORMAL, so two trusted
 * fixes in a row end a transport before any alert.
 */
public enum MovementState {
    NORMAL,
    SUSPECT,
    TRANSPORT,
    RECOVERING;

    /**
     * State after a fix with the given trust level.
     *
     * @param continuingAway whether an untrusted fix is further from the held
     *                       credible point than the previous fix (ignored when trusted)
     */
    public MovementState next(boolean trusted, boolean continuingAway) {
        if (trusted) {
            return this == TRANSPORT ? RECOVERING : NORMAL;
        }
        return switch (this) {
            case NORMAL -> SUSPECT;
            case SUSPECT -> continuingAway ? TRANSPORT : SUSPECT;
            default -> TRANSPORT;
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
