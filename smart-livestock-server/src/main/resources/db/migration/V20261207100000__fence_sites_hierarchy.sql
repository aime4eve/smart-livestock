-- ============================================================
-- Fence sites hierarchy (issue #78, 2026-12-07)
--
-- Introduces the farm -> site -> zone hierarchy:
--   * sites: one row per independent paddock / boundary area
--   * fences.site_id: every fence belongs to exactly one site (added in
--     V20261207100100; NOT NULL in V20261207100300 after backfill)
--   * livestock.site_id: the animal's home site (added in V20261207100100)
--   * farms.alert_mode: per-farm LEGACY / THREE_LEVEL rollout switch
--
-- The backfill and NOT NULL/foreign-key constraints land in follow-up
-- migrations so the Flyway chain never fails on a pre-existing NULL.
--
-- Additive only. Rollback: DROP INDEX uq_sites_id_farm, uq_sites_farm_name,
-- idx_sites_farm; DROP TABLE sites; ALTER TABLE farms DROP COLUMN alert_mode.
-- ============================================================

CREATE TABLE sites (
    id          BIGSERIAL PRIMARY KEY,
    farm_id     BIGINT       NOT NULL REFERENCES farms(id),
    name        VARCHAR(100) NOT NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at  TIMESTAMP    NOT NULL DEFAULT now(),
    CONSTRAINT chk_sites_status CHECK (status IN ('ACTIVE','DISABLED'))
);

CREATE INDEX idx_sites_farm ON sites(farm_id, status);
CREATE UNIQUE INDEX uq_sites_farm_name ON sites(farm_id, name) WHERE status = 'ACTIVE';
-- Composite anchor for the (site_id, farm_id) foreign keys added later.
CREATE UNIQUE INDEX uq_sites_id_farm ON sites(id, farm_id);

ALTER TABLE farms ADD COLUMN alert_mode VARCHAR(20) NOT NULL DEFAULT 'LEGACY';
ALTER TABLE farms ADD CONSTRAINT chk_farms_alert_mode
    CHECK (alert_mode IN ('LEGACY','THREE_LEVEL'));
