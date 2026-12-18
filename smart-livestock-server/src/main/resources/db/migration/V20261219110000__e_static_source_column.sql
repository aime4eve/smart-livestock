-- ============================================================
-- Promote staticSource from details JSONB to a first-class column
-- (issue #141, review B1/R3, 2026-12-19)
--
-- device_gps_quality.e_static_source: provenance of e_static_m —
--   CALIBRATION_SESSION / CALIBRATION_POINT / REPORTED_ACCURACY /
--   MODEL_DEFAULT. The legacy value written into details JSONB by the
--   first drop (V20261218100000) was CALIBRATION_POINT / MODEL_DEFAULT;
--   CALIBRATION_POINT keeps its name unchanged (review ruling), so the
--   backfill needs no rename mapping.
--
-- Flyway runs each migration in a single transaction on PostgreSQL by
--   default: the ADD COLUMN, the CHECK constraint and the backfill below
--   commit or roll back together.
--
-- Idempotent / re-runnable:
--   * ADD COLUMN IF NOT EXISTS skips an existing column;
--   * the DO block adds chk_dgq_static_source only when absent;
--   * the backfill only touches rows whose details staticSource key is a
--     known value that differs from the column. Plain
--     COALESCE(NULLIF(details->>'staticSource',''),'MODEL_DEFAULT') was
--     rejected on purpose: once this service stops writing the details key,
--     a re-run would read NULL for rows already rewritten by the app and
--     downgrade a legitimate CALIBRATION_POINT back to MODEL_DEFAULT.
--     Restricting the UPDATE to the four known values keeps unknown or
--     absent names on the column default MODEL_DEFAULT instead.
--
-- Additive only. Rollback: ALTER TABLE device_gps_quality
--   DROP COLUMN e_static_source — the details JSONB legacy key is not
--   deleted here, so provenance stays recoverable from it.
-- ============================================================

ALTER TABLE device_gps_quality
    ADD COLUMN IF NOT EXISTS e_static_source VARCHAR(30) NOT NULL DEFAULT 'MODEL_DEFAULT';

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'chk_dgq_static_source'
          AND conrelid = 'device_gps_quality'::regclass
    ) THEN
        ALTER TABLE device_gps_quality
            ADD CONSTRAINT chk_dgq_static_source
            CHECK (e_static_source IN ('CALIBRATION_SESSION', 'CALIBRATION_POINT',
                                       'REPORTED_ACCURACY', 'MODEL_DEFAULT'));
    END IF;
END $$;

UPDATE device_gps_quality
SET e_static_source = details->>'staticSource'
WHERE details->>'staticSource' IN ('CALIBRATION_SESSION', 'CALIBRATION_POINT',
                                   'REPORTED_ACCURACY', 'MODEL_DEFAULT')
  AND details->>'staticSource' IS DISTINCT FROM e_static_source;
