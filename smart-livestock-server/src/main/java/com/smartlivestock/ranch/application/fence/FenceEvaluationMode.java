package com.smartlivestock.ranch.application.fence;

/**
 * How a fix is allowed to touch per-fence alert state (issue #78 §4.8).
 */
public enum FenceEvaluationMode {
    /** Trusted, continuous NORMAL -> NORMAL: advance and alert. */
    NORMAL,
    /** First credible fix: establish association only. */
    FIRST_FIX,
    /** Gap longer than 12 h: re-baseline; outside emits one .rebased alert. */
    LONG_GAP,
    /** A trusted fix after DRIFT/TRANSPORT: re-baseline without .rebased. */
    RECOVERY,
    /** Untrusted or otherwise non-evaluable: do not advance. */
    SKIP
}
