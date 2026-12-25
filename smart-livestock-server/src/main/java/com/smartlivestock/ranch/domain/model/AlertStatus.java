package com.smartlivestock.ranch.domain.model;

/**
 * Alert lifecycle statuses (V26 notification-center model, extended by
 * issue #126): ACTIVE → DISMISSED (manual) / AUTO_RESOLVED (automatic), plus
 * the two aging states — NEEDS_ON_SITE (device silent beyond the
 * needs-attention threshold, an on-site to-do) and ARCHIVED (pure history).
 *
 * <p>Farm caliber (alert-count-unification spec §2.1): the farm's "current
 * alerts" are ACTIVE + NEEDS_ON_SITE minus ranch-suppressed rows — a
 * NEEDS_ON_SITE row is ranch-visible, ranch-dismissable (dismiss = silence,
 * the row keeps its status for the platform view) and counts toward farm
 * totals. ARCHIVED never counts toward a farm's active or resolved totals
 * and is surfaced only through the platform device-alert views.</p>
 */
public enum AlertStatus {
    ACTIVE,
    DISMISSED,
    AUTO_RESOLVED,
    NEEDS_ON_SITE,
    ARCHIVED
}
