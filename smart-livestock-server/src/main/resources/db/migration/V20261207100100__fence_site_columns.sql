-- ============================================================
-- Fence / livestock site columns (issue #78, 2026-12-07)
--
-- Nullable on purpose: the backfill (V20261207100200 + Java migration
-- V20261207100201) runs before the NOT NULL / composite foreign keys in
-- V20261207100300. A pre-existing row without a site would otherwise
-- abort the whole Flyway chain.
--
-- Additive only. Rollback: ALTER TABLE fences DROP COLUMN site_id,
-- DROP COLUMN alert_on_exit; ALTER TABLE livestock DROP COLUMN site_id;
-- DROP INDEX idx_fences_site, idx_livestock_site.
-- ============================================================

ALTER TABLE fences ADD COLUMN site_id BIGINT;
ALTER TABLE fences ADD COLUMN alert_on_exit BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE livestock ADD COLUMN site_id BIGINT;

CREATE INDEX idx_fences_site ON fences(site_id);
CREATE INDEX idx_livestock_site ON livestock(site_id);
