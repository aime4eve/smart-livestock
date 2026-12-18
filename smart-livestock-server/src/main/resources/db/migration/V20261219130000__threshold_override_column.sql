-- ============================================================
-- Rancher threshold override column (issue #141 B4, Task 8, 2026-12-19)
--
-- device_gps_quality.threshold_override_m: the rancher's in-guardrail
--   adjustment of the alert distance threshold, in meters. Write-side
--   guardrail: PUT validates meters ∈ [0.5 × e_static_m, 2 × e_static_m]
--   (400 error.thresholdOutOfGuardrail outside, ±0.01 rounding tolerance).
--   Read-side re-check (B4): the engine applies the override only while it
--   stays inside the CURRENT guardrail interval — a later recalibration
--   that moves e_static_m invalidates it silently (the engine falls back
--   to E_static and the quality GET reports overrideValid=false). The
--   column is never auto-deleted so the audit trail survives.
--
-- Nullable: NULL = no override, the engine uses E_static unchanged.
-- NUMERIC(8,2): same precision as e_static_m / e_p95_m. Static values are
--   clamped to [5, 50], so a legal override lands in [2.5, 100] at most.
--
-- Additive only. Rollback: ALTER TABLE device_gps_quality
--   DROP COLUMN threshold_override_m.
-- ============================================================

ALTER TABLE device_gps_quality
    ADD COLUMN IF NOT EXISTS threshold_override_m NUMERIC(8,2);
