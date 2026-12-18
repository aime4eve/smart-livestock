-- ============================================================
-- Static positioning error column (issue #141, 2026-12-18)
--
-- device_gps_quality.e_static_m: the device's STATIC positioning error —
--   per-device when RTK-surveyed calibration points have enough near-point
--   frames (details JSONB staticSource=CALIBRATION_POINT), else the
--   model-level RTK constant (MODEL_DEFAULT). User ruling 2026-12-18: the
--   alert engine consumes this layer by default
--   (smartlivestock.gps-quality.engine-uses=static).
--
-- Column naming note (review B3): e_p95_m keeps its name for compatibility
--   but since #141 it carries the median of rest-window P90 spreads (the
--   envelope estimate), NOT a P95-of-P95s — see the #141 design doc.
--
-- Additive only. Rollback: ALTER TABLE device_gps_quality
--   DROP COLUMN e_static_m.
-- ============================================================

ALTER TABLE device_gps_quality
    ADD COLUMN e_static_m NUMERIC(8,2);
