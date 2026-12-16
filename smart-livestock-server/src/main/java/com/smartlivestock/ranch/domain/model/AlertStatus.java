package com.smartlivestock.ranch.domain.model;

/**
 * Alert lifecycle statuses (V26 notification-center model, extended by
 * issue #126): ACTIVE → DISMISSED (manual) / AUTO_RESOLVED (automatic), plus
 * the two platform-ops aging states — NEEDS_ON_SITE (device silent beyond the
 * needs-attention threshold, platform ops to-do) and ARCHIVED (pure history).
 * NEEDS_ON_SITE / ARCHIVED never count toward a farm's ACTIVE or resolved
 * totals; they are surfaced only through the platform device-alert views.
 */
public enum AlertStatus {
    ACTIVE,
    DISMISSED,
    AUTO_RESOLVED,
    NEEDS_ON_SITE,
    ARCHIVED
}
