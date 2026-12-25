-- ============================================================
-- Alert suppression registry (alert-count-unification plan Task 1)
--
-- alert_suppressions: ranch-side suppression registered when an
-- alert is dismissed ("dismiss = silence until the condition
-- clears"). One ACTIVE row per (farm_id, scope_key), enforced by
-- the partial unique index uq_alert_suppressions_active
-- (WHERE cleared_at IS NULL); cleared rows are kept as history and
-- a cleared scope can be re-registered as a fresh active row.
--
-- The active row is cleared when the condition recovers (fence
-- back to SAFE, device back online, battery/tamper/clock recovery)
-- through explicit repository calls in later tasks. Suppression
-- silences repeats, never upgrades: an escalation re-alerts and
-- updates the active row in place (phase rank, severity,
-- suppressed_alert_id, suppressed_by, suppressed_at).
--
-- NO FOREIGN KEYS by design: deleting a fence removes or unlinks
-- alert rows non-cascadingly (FenceApplicationService delete
-- branch), so suppression rows follow the same rule; cleanup of
-- rows whose fence/alert disappeared is owned by explicit calls.
--
-- Additive only. Rollback: DROP TABLE alert_suppressions.
-- ============================================================

CREATE TABLE IF NOT EXISTS alert_suppressions (
    id                     BIGSERIAL PRIMARY KEY,
    farm_id                BIGINT NOT NULL,
    alert_type             VARCHAR(30) NOT NULL,          -- same width as alerts.type
    livestock_id           BIGINT,                        -- fence-scope locator (null for device scopes)
    fence_id               BIGINT,                        -- fence-scope locator (null for device scopes)
    device_id              BIGINT,                        -- device-scope locator (null for fence scopes)
    scene                  VARCHAR(100) NOT NULL,         -- scene key ('D' for device scopes)
    scope_key              VARCHAR(200) NOT NULL,         -- normalized scope key
    suppressed_phase_rank  INT NOT NULL,                  -- FenceState declaration order 0-3
    suppressed_severity    VARCHAR(10) NOT NULL,
    suppressed_alert_id    BIGINT,                        -- dismissed NEEDS_ON_SITE alert row id; null otherwise
    suppressed_by          BIGINT,
    suppressed_at          TIMESTAMPTZ NOT NULL,
    cleared_at             TIMESTAMPTZ,
    cleared_reason         VARCHAR(30),
    CONSTRAINT chk_alert_suppressions_phase_rank CHECK (suppressed_phase_rank BETWEEN 0 AND 3),
    CONSTRAINT chk_alert_suppressions_severity CHECK (suppressed_severity IN ('INFO', 'WARNING', 'CRITICAL'))
);

-- One active suppression per (farm, scope); cleared rows are history.
CREATE UNIQUE INDEX IF NOT EXISTS uq_alert_suppressions_active
    ON alert_suppressions(farm_id, scope_key) WHERE cleared_at IS NULL;

-- Active suppressions pointing at a dismissed NEEDS_ON_SITE alert row
-- (farm-side summary/workbench exclusion in later tasks).
CREATE INDEX IF NOT EXISTS idx_alert_suppressions_alert_id
    ON alert_suppressions(suppressed_alert_id) WHERE cleared_at IS NULL;

-- Scope-clearing paths (later tasks): by fence and by livestock + fence.
CREATE INDEX IF NOT EXISTS idx_alert_suppressions_fence_id
    ON alert_suppressions(fence_id) WHERE cleared_at IS NULL;

-- Scope-clearing path: by device.
CREATE INDEX IF NOT EXISTS idx_alert_suppressions_device_id
    ON alert_suppressions(device_id) WHERE cleared_at IS NULL;

-- Scope-clearing path: by livestock alone (site change clears all fence rows).
CREATE INDEX IF NOT EXISTS idx_alert_suppressions_livestock_id
    ON alert_suppressions(livestock_id) WHERE cleared_at IS NULL;
