package com.smartlivestock.ranch.application.dto;

/**
 * Aggregated alert counters for the alert-center summary strip and the ranch
 * page badges. All counts are farm-global (not windowed); unread is per user.
 *
 * <p>Two calibers live side by side (alert-count-unification spec §2.1):
 * {@code active} is still ACTIVE-only (old clients read it unchanged), while
 * the new fields carry the "current alerts" caliber = ACTIVE + NEEDS_ON_SITE
 * minus ranch-suppressed rows. Current total = active.total + needsOnSite;
 * current group count = active.byGroup.X + needsOnSiteByGroup.X; alert-center
 * unread = active.unread + needsOnSiteUnread.</p>
 */
public final class AlertSummaryDto {

    private AlertSummaryDto() {}

    /** Alert counts grouped by business type family (fence/health/device/presence). */
    public record TypeGroupCounts(int fence, int health, int device, int presence) {
        public static TypeGroupCounts zero() {
            return new TypeGroupCounts(0, 0, 0, 0);
        }
    }

    /**
     * Active = status ACTIVE. critical+warning+info ≡ total by construction.
     * unread = active (ACTIVE-status) alerts the given user has no read-status
     * row for. Active stays ACTIVE-only after the current-alert unification:
     * current alerts = active.total + needsOnSite; the NEEDS_ON_SITE part is
     * carried by the sibling fields on {@link AlertSummaryResponse}.
     */
    public record ActiveSummary(
            int total,
            int unread,
            int critical,
            int warning,
            int info,
            TypeGroupCounts byGroup,
            TypeGroupCounts byGroupUnread
    ) {}

    /**
     * Fence-side breakdown of the current alerts by three-level-engine phase;
     * legacy-engine rows (phase null) fall back by type (FENCE_BREACH → far,
     * other fence types → approaching).
     */
    public record FenceBreakdown(int approaching, int justLeft, int far) {
        public static FenceBreakdown zero() {
            return new FenceBreakdown(0, 0, 0);
        }
    }

    /** Health-side breakdown of the current alerts by alert type. */
    public record HealthBreakdown(int fever, int digestive, int estrus, int epidemic, int ai, int calving) {
        public static HealthBreakdown zero() {
            return new HealthBreakdown(0, 0, 0, 0, 0, 0);
        }
    }

    /**
     * Device-side breakdown of the current alerts by alert type. The five
     * type cells sum to the current device group count; {@code needsOnSite}
     * is the NEEDS_ON_SITE subset of {@code offline} (a separate ops status
     * counter, not part of the type sum).
     */
    public record DeviceBreakdown(int offline, int lowBattery, int tamper, int clockAbnormal,
                                  int linkQuality, int needsOnSite) {
        public static DeviceBreakdown zero() {
            return new DeviceBreakdown(0, 0, 0, 0, 0, 0);
        }
    }

    /**
     * resolved = DISMISSED + AUTO_RESOLVED (unchanged). The current-alert
     * fields are additive-only: a pre-expansion cached JSON (Redis 10s window
     * right after a deploy) deserializes with the primitives at 0 and the
     * embedded objects replaced by their all-zero instances.
     */
    public record AlertSummaryResponse(
            ActiveSummary active,
            int resolved,
            int needsOnSite,
            TypeGroupCounts needsOnSiteByGroup,
            int needsOnSiteUnread,
            FenceBreakdown fenceBreakdown,
            HealthBreakdown healthBreakdown,
            DeviceBreakdown deviceBreakdown
    ) {
        public AlertSummaryResponse {
            // Jackson canonical constructor: legacy cache payloads lack the
            // new fields — primitives default to 0 and the embedded objects
            // must never surface as null.
            needsOnSiteByGroup = needsOnSiteByGroup == null ? TypeGroupCounts.zero() : needsOnSiteByGroup;
            fenceBreakdown = fenceBreakdown == null ? FenceBreakdown.zero() : fenceBreakdown;
            healthBreakdown = healthBreakdown == null ? HealthBreakdown.zero() : healthBreakdown;
            deviceBreakdown = deviceBreakdown == null ? DeviceBreakdown.zero() : deviceBreakdown;
        }
    }
}
