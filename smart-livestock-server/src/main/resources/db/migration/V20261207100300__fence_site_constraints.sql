-- ============================================================
-- Site / alert constraints (issue #78, 2026-12-07)
--
-- Runs after the SQL and Java backfills. Every fence now has a site_id
-- (the backfill never leaves a NULL), so the NOT NULL check and the
-- composite (site_id, farm_id) foreign keys are safe.
--
-- Composite foreign keys force the site and the row to belong to the same
-- farm: a bare site_id FK would let a fence be attached to another farm's
-- site. livestock.site_id stays nullable (unassigned animals are legal).
--
-- Additive only. Rollback: DROP INDEX uq_alerts_active_episode,
-- uq_fences_site_boundary; DROP TABLE site_adjacency; ALTER TABLE fences
-- DROP CONSTRAINT fk_fences_site_farm, chk_fences_site_not_null;
-- ALTER TABLE livestock DROP CONSTRAINT fk_livestock_site_farm;
-- ALTER TABLE alerts DROP CONSTRAINT chk_alerts_phase, chk_alerts_confidence,
-- chk_alerts_quality_source; DROP COLUMN phase, confidence, quality_source,
-- last_pushed_at.
-- ============================================================

-- ------------------------------------------------------------
-- 1. fences / livestock -> sites (same farm)
-- ------------------------------------------------------------
ALTER TABLE fences
    ADD CONSTRAINT fk_fences_site_farm
        FOREIGN KEY (site_id, farm_id) REFERENCES sites(id, farm_id);
ALTER TABLE fences
    ADD CONSTRAINT chk_fences_site_not_null CHECK (site_id IS NOT NULL);

CREATE UNIQUE INDEX uq_fences_site_boundary
    ON fences(site_id) WHERE fence_type = 'boundary' AND status = 'ACTIVE';

ALTER TABLE livestock
    ADD CONSTRAINT fk_livestock_site_farm
        FOREIGN KEY (site_id, farm_id) REFERENCES sites(id, farm_id);

-- ------------------------------------------------------------
-- 2. site adjacency (explicit, symmetric, same farm)
-- ------------------------------------------------------------
CREATE TABLE site_adjacency (
    id         BIGSERIAL PRIMARY KEY,
    farm_id    BIGINT    NOT NULL REFERENCES farms(id),
    site_a_id  BIGINT    NOT NULL,
    site_b_id  BIGINT    NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT chk_site_adj_order CHECK (site_a_id < site_b_id),
    CONSTRAINT uq_site_adj_pair UNIQUE (site_a_id, site_b_id),
    CONSTRAINT fk_site_adj_a FOREIGN KEY (site_a_id, farm_id) REFERENCES sites(id, farm_id),
    CONSTRAINT fk_site_adj_b FOREIGN KEY (site_b_id, farm_id) REFERENCES sites(id, farm_id)
);
CREATE INDEX idx_site_adj_farm ON site_adjacency(farm_id);

-- ------------------------------------------------------------
-- 3. alerts: phase / confidence / quality source / push dedup
-- ------------------------------------------------------------
ALTER TABLE alerts ADD COLUMN phase VARCHAR(20);
ALTER TABLE alerts ADD COLUMN confidence VARCHAR(10);
ALTER TABLE alerts ADD COLUMN quality_source VARCHAR(20);
ALTER TABLE alerts ADD COLUMN last_pushed_at TIMESTAMPTZ;

ALTER TABLE alerts ADD CONSTRAINT chk_alerts_phase
    CHECK (phase IS NULL OR phase IN ('APPROACHING','JUST_LEFT','FAR'));
ALTER TABLE alerts ADD CONSTRAINT chk_alerts_confidence
    CHECK (confidence IS NULL OR confidence IN ('OK','MARGINAL','LOW'));
ALTER TABLE alerts ADD CONSTRAINT chk_alerts_quality_source
    CHECK (quality_source IS NULL OR quality_source IN ('REPORTED','HISTORICAL','DEFAULT'));

-- One ACTIVE episode per (livestock, fence, phase, message_key). LEGACY rows
-- (phase NULL) are intentionally outside the constraint.
CREATE UNIQUE INDEX uq_alerts_active_episode
    ON alerts (livestock_id, fence_id, phase, message_key)
    WHERE status = 'ACTIVE' AND phase IS NOT NULL;
