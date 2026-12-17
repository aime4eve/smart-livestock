-- ============================================================
-- Widen chk_fla_source for EXIT_HELD rows (exit-alert grading
-- design §3.2, 2026-12-17).
--
-- The zone-exit gap fix writes an EXIT_HELD association row when a
-- zone exit attempt is held by confirmation, so the following fixes
-- stay associated and the second frame can open the episode (gap B2).
-- Without this widening every held frame violates the CHECK, rolls
-- the consumer transaction back and redelivers as a poison message.
--
-- Widening only; existing rows are unaffected. Ships BEFORE the code
-- that writes EXIT_HELD (same release — Flyway runs at startup,
-- before the consumer starts).
-- Rollback: delete EXIT_HELD rows, then re-create the single-value
-- CHECK.
-- ============================================================

ALTER TABLE fence_livestock_associations DROP CONSTRAINT chk_fla_source;
ALTER TABLE fence_livestock_associations
    ADD CONSTRAINT chk_fla_source CHECK (source IN ('FENCE_CREATE_INIT', 'EXIT_HELD'));
