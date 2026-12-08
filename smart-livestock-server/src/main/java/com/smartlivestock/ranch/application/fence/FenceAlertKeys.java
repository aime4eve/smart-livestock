package com.smartlivestock.ranch.application.fence;

import java.util.Set;

/**
 * Issue #78 message keys. Kept in one place because the aggregate sweep and
 * the engine must agree on which rows are site-level aggregates: a zone FAR
 * row uses the same {@code alert.fence.escape} text but must never be swept
 * away by the aggregate reconciliation (P2 T9–T12 review H1).
 */
public final class FenceAlertKeys {

    public static final String BOUNDARY_APPROACH = "alert.fence.boundaryApproach";
    public static final String ZONE_EXIT = "alert.fence.zoneExit";
    public static final String ESCAPE = "alert.fence.escape";
    public static final String SITE_TRANSFER = "alert.fence.siteTransfer";
    public static final String CROSS_SITE = "alert.fence.crossSite";
    public static final String UNASSIGNED_OUTSIDE = "alert.fence.unassignedOutside";
    public static final String REBASED_SUFFIX = ".rebased";

    /** Site-level aggregate scenarios; only boundary fences carry them. */
    public static final Set<String> AGGREGATE = Set.of(
            SITE_TRANSFER, CROSS_SITE, ESCAPE, UNASSIGNED_OUTSIDE);

    private FenceAlertKeys() {
    }

    public static String withRebased(String baseKey, boolean rebased) {
        return rebased ? baseKey + REBASED_SUFFIX : baseKey;
    }

    public static String baseKey(String messageKey) {
        if (messageKey == null) {
            return null;
        }
        return messageKey.endsWith(REBASED_SUFFIX)
                ? messageKey.substring(0, messageKey.length() - REBASED_SUFFIX.length())
                : messageKey;
    }

    public static boolean isAggregate(String messageKey) {
        String base = baseKey(messageKey);
        return base != null && AGGREGATE.contains(base);
    }
}
