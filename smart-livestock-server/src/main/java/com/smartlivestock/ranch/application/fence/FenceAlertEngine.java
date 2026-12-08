package com.smartlivestock.ranch.application.fence;

/**
 * Per-farm fence alert strategy (issue #78 N8 / P2-T9). {@code farms.alert_mode}
 * selects the implementation: LEGACY keeps the pre-#78 behaviour unchanged,
 * THREE_LEVEL runs the phase engine. Adding a mode must not touch the consumer.
 */
public interface FenceAlertEngine {

    /** One of {@code LEGACY} / {@code THREE_LEVEL} (farms.alert_mode). */
    String mode();

    /** NORMAL → NORMAL trusted, continuous fix: advance the fence state. */
    void onFix(FenceAlertContext context);

    /**
     * First fix, a gap longer than the movement limit, or a DRIFT/TRANSPORT
     * recovery frame. The engine decides how much state to re-establish.
     */
    void onRebaseline(FenceAlertContext context);
}
