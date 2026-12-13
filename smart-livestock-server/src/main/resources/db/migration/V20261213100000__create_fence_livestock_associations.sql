-- ============================================================
-- Fence-livestock initialization associations (issue #53, 2026-12-13)
--
-- fence_livestock_associations: rows written when a fence is created
-- around animals that are already inside it. Without them the anti
-- fan-out association rule (#78 §4.8) never associates such a fence,
-- so its exits never alert (batch3 forensics §2-#53 branch 2).
--
-- Additive only. Rows expire from the engine's view through the same
-- 7-day association window used for FENCE_* alerts. Rollback:
-- DROP TABLE fence_livestock_associations;
-- ============================================================

CREATE TABLE fence_livestock_associations (
    id           BIGSERIAL PRIMARY KEY,
    farm_id      BIGINT      NOT NULL REFERENCES farms(id),
    fence_id     BIGINT      NOT NULL REFERENCES fences(id) ON DELETE CASCADE,
    livestock_id BIGINT      NOT NULL REFERENCES livestock(id) ON DELETE CASCADE,
    source       VARCHAR(32) NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_fla_fence_livestock UNIQUE (fence_id, livestock_id),
    CONSTRAINT chk_fla_source CHECK (source IN ('FENCE_CREATE_INIT'))
);

CREATE INDEX idx_fla_livestock_created
    ON fence_livestock_associations (livestock_id, created_at);
