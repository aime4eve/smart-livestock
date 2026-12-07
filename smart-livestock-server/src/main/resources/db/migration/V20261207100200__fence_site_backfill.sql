-- ============================================================
-- Site backfill, SQL part (issue #78, 2026-12-07)
--
-- Creates, per farm:
--   * one fallback site (farm name, truncated to 97 chars; `#n` on collision)
--   * one site per ACTIVE boundary fence (boundary name, same suffix rule)
--
-- Then assigns:
--   * ACTIVE boundary fences -> their own site
--   * every other fence (sub, DISABLED boundary) -> the farm's fallback site
--
-- The JTS containment pass that moves sub fences into the smallest containing
-- boundary site, and the livestock.home_site assignment, are in the Java
-- migration V20261207100201__FenceSiteBackfill.
--
-- The fallback site is always the first site inserted for a farm, so
-- `MIN(sites.id)` per farm identifies it in later steps and in the Java pass.
--
-- Additive only. Rollback: DELETE FROM sites; UPDATE fences SET site_id=NULL.
-- ============================================================

DO $$
DECLARE
    f RECORD;
    b RECORD;
    v_site_id BIGINT;
    v_base TEXT;
    v_name TEXT;
    v_suffix INT;
BEGIN
    -- 1. One fallback site per farm (idempotent: skip when the farm already has sites).
    FOR f IN SELECT id, name FROM farms ORDER BY id LOOP
        IF NOT EXISTS (SELECT 1 FROM sites WHERE farm_id = f.id) THEN
            v_base := LEFT(COALESCE(NULLIF(f.name, ''), 'Farm ' || f.id), 97);
            v_name := v_base;
            v_suffix := 1;
            WHILE EXISTS (SELECT 1 FROM sites
                          WHERE farm_id = f.id AND name = v_name AND status = 'ACTIVE') LOOP
                v_suffix := v_suffix + 1;
                v_name := LEFT(v_base, 97 - length(' #' || v_suffix)) || ' #' || v_suffix;
            END LOOP;
            INSERT INTO sites (farm_id, name) VALUES (f.id, v_name);
        END IF;
    END LOOP;

    -- 2. One site per ACTIVE boundary fence.
    FOR b IN SELECT id, farm_id, name, site_id
             FROM fences
             WHERE fence_type = 'boundary' AND status = 'ACTIVE'
             ORDER BY farm_id, id LOOP
        IF b.site_id IS NULL THEN
            v_base := LEFT(COALESCE(NULLIF(b.name, ''), 'Boundary ' || b.id), 97);
            v_name := v_base;
            v_suffix := 1;
            WHILE EXISTS (SELECT 1 FROM sites
                          WHERE farm_id = b.farm_id AND name = v_name AND status = 'ACTIVE') LOOP
                v_suffix := v_suffix + 1;
                v_name := LEFT(v_base, 97 - length(' #' || v_suffix)) || ' #' || v_suffix;
            END LOOP;
            INSERT INTO sites (farm_id, name) VALUES (b.farm_id, v_name)
            RETURNING id INTO v_site_id;
            UPDATE fences SET site_id = v_site_id WHERE id = b.id;
        END IF;
    END LOOP;

    -- 3. Every fence without a site -> the farm's fallback site (MIN(id) per farm).
    UPDATE fences fe
    SET site_id = fb.site_id
    FROM (
        SELECT farm_id, MIN(id) AS site_id
        FROM sites
        GROUP BY farm_id
    ) fb
    WHERE fe.site_id IS NULL
      AND fe.farm_id = fb.farm_id;
END $$;
