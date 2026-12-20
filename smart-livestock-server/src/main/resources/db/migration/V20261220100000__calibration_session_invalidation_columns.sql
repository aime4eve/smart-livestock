-- ============================================================
-- Calibration session invalidation columns (M2, spec §1.5/§3.1,
-- calibration lifecycle Task 2, 2026-12-20)
--
-- device_calibration_sessions.invalidated_at / invalidation_reason:
--   event-level invalidation of a COMPLETED calibration session
--   (user ruling 2026-12-19 ②: hardware swap / firmware upgrade /
--   location parameter change requires re-calibration). NULL on every
--   existing row = still valid (grandfather, spec §4.1) — the valid-
--   session query (findTopByDeviceIdAndStatusAndInvalidatedAtIsNull...)
--   excludes rows where invalidated_at IS NOT NULL, so an invalidated
--   session immediately drops out of the resolver's priority 1.
--
-- invalidation_reason is one of HARDWARE_SWAP / FIRMWARE_UPGRADE /
--   LOCATION_PARAM_CHANGE / MANUAL (the initial writers are the admin
--   endpoints of spec §3.2 A5; no automatic event listener this
--   release, OQ4). NULL when the row is not invalidated.
--
-- The invalidation registration NEVER deletes session rows (invalidated
-- ≠ deleted — audit trail stays on the table).
--
-- Additive only. Rollback: ALTER TABLE device_calibration_sessions
--   DROP COLUMN invalidated_at, DROP COLUMN invalidation_reason.
-- ============================================================

ALTER TABLE device_calibration_sessions
    ADD COLUMN IF NOT EXISTS invalidated_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS invalidation_reason VARCHAR(30);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'chk_dcs_invalidation_reason'
          AND conrelid = 'device_calibration_sessions'::regclass
    ) THEN
        ALTER TABLE device_calibration_sessions
            ADD CONSTRAINT chk_dcs_invalidation_reason
            CHECK (invalidation_reason IS NULL OR invalidation_reason IN (
                'HARDWARE_SWAP', 'FIRMWARE_UPGRADE',
                'LOCATION_PARAM_CHANGE', 'MANUAL'));
    END IF;
END $$;
