-- Guarantee that a fence can always be deleted without losing audit history.
--
-- 1. Validation sessions keep a name/id snapshot, so history remains readable
--    after the referenced fence is gone.
-- 2. Every foreign key pointing at fences becomes deletable:
--    - alerts.fence_id          -> ON DELETE SET NULL (alert rows are history)
--    - fence_validation_sessions.site_fence_id -> ON DELETE SET NULL
--    - fence_zones.fence_id     -> ON DELETE CASCADE (zones are fence config)
--
-- Snapshot columns are additive and nullable; legacy rows are backfilled from
-- the fence still referenced at migration time.

ALTER TABLE fence_validation_sessions
    ADD COLUMN IF NOT EXISTS site_fence_name VARCHAR(100),
    ADD COLUMN IF NOT EXISTS site_fence_original_id BIGINT;

UPDATE fence_validation_sessions s
SET site_fence_name = f.name,
    site_fence_original_id = s.site_fence_id
FROM fences f
WHERE f.id = s.site_fence_id
  AND (s.site_fence_name IS NULL OR s.site_fence_original_id IS NULL);

ALTER TABLE fence_validation_sessions
    ALTER COLUMN site_fence_id DROP NOT NULL;

ALTER TABLE fence_validation_sessions
    DROP CONSTRAINT IF EXISTS fence_validation_sessions_site_fence_id_fkey;
ALTER TABLE fence_validation_sessions
    ADD CONSTRAINT fence_validation_sessions_site_fence_id_fkey
        FOREIGN KEY (site_fence_id) REFERENCES fences (id) ON DELETE SET NULL;

ALTER TABLE alerts
    DROP CONSTRAINT IF EXISTS alerts_fence_id_fkey;
ALTER TABLE alerts
    ADD CONSTRAINT alerts_fence_id_fkey
        FOREIGN KEY (fence_id) REFERENCES fences (id) ON DELETE SET NULL;

ALTER TABLE fence_zones
    DROP CONSTRAINT IF EXISTS fence_zones_fence_id_fkey;
ALTER TABLE fence_zones
    ADD CONSTRAINT fence_zones_fence_id_fkey
        FOREIGN KEY (fence_id) REFERENCES fences (id) ON DELETE CASCADE;
