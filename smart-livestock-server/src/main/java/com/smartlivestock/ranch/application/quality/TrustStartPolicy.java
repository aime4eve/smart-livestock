package com.smartlivestock.ranch.application.quality;

import java.time.Instant;

/**
 * Single authority for the trust-start clamp (lifecycle spec §2.1, reviews
 * S4 + P2-1; plan Task 6 needed it from BOTH the ranch admin service and
 * the infrastructure adapter, and application code must not import
 * infrastructure — so the policy lives here on the application side and
 * both writers call it).
 *
 * <p>Rule: never in the future (a future start would cut off every frame
 * and silently drop E to MODEL_DEFAULT — review S4) and never before the
 * hdop-column moment (earlier history cannot be classified — four NULL
 * causes indistinguishable). Clamp order is irrelevant: the bounds cannot
 * both bite unless the host clock sits before the migration moment.</p>
 */
public final class TrustStartPolicy {

    /**
     * Hard floor for every trust start (spec §2.1 lower clamp): the moment
     * {@code V20261219100000__gps_hdop_satellites.sql} took effect — before
     * it hdop presence is indistinguishable, so no trust start may reach
     * earlier history. {@code public} so the A5/A6 admin writers (Task 6)
     * and the bind-time adapter (Task 3) share one constant.
     */
    public static final Instant TRUST_START_LOWER_BOUND =
            Instant.parse("2026-12-18T12:00:00Z");

    private TrustStartPolicy() {
    }

    /** Bidirectional clamp every effective_since writer must pass through. */
    public static Instant clamp(Instant requested) {
        Instant upper = requested.isAfter(Instant.now()) ? Instant.now() : requested;
        return upper.isBefore(TRUST_START_LOWER_BOUND) ? TRUST_START_LOWER_BOUND : upper;
    }

    /**
     * Sample-query lower bound for every E source (lifecycle spec §2.1, plan
     * Task 8): {@code max(calendarLowerBound, effectiveSince)} — frames from
     * before the trust start never enter an estimate, so a historical
     * high-error period is cut as a whole. {@code null} (no trust start /
     * no quality row yet) keeps the plain calendar bound — byte-for-byte
     * current behaviour. The cut is INDEPENDENT of the
     * {@code e-window-semantics} switch (review ISS-04): rolling and sliding
     * alike query from this bound.
     */
    public static Instant sampleWindowFrom(Instant calendarLowerBound,
                                           Instant effectiveSince) {
        if (effectiveSince == null || effectiveSince.isBefore(calendarLowerBound)) {
            return calendarLowerBound;
        }
        return effectiveSince;
    }
}
