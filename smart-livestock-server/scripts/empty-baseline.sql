-- =============================================================================
-- empty-baseline.sql — wipe demo seed data for the empty-baseline delivery
-- (market-beta commercial baseline, user ruling 2026-12-23)
--
-- Purpose : A fresh release install ships Flyway demo seeds (V4/V9/V10/V16/
--           V17/V21/V23/V31/V35 ...: demo tenant account, ranches, livestock,
--           devices, telemetry, portal API keys). For the commercial
--           "empty-database delivery" the installer runs this script ONCE,
--           after migrations completed and BEFORE the first license import,
--           when SMARTLIVESTOCK_EMPTY_BASELINE=true.
--
-- Keeps   : tenant id=1 (renamed 'Default' — the deployment tenant the license
--           binds to), the tile-worker API key (V36, required by tile-worker
--           container), the tenant-1 subscription skeleton row (re-seeded
--           below — the first ACTIVE license import maps onto it; found on
--           223 during TC-O-01b: a wiped subscriptions table makes import
--           fail with SUBSCRIPTION_NOT_FOUND), device_profile_rules,
--           feature_gates, tile_regions, subscription_services,
--           subscription_health_settings, platform_display_settings,
--           behavior_feature_contracts, flyway_schema_history, deployment_*
--           tables.
-- Wipes   : every demo/business row (all seeded users included — the
--           deployment administrator is born from the first accepted
--           certificate instead; NIX-191 window re-opens because no active
--           admin remains, which is exactly the fresh-install state).
--
-- Design  : FK topology between demo tables is cross-linked (alerts→livestock,
--           behavior_episodes→livestock, livestock→sites,
--           revenue_periods→contracts, dynamic_test_route_points→rtk...) and
--           grows with every migration, so a hand-ordered static delete list
--           is unmaintainable (it broke four times on the dev schema). The
--           wipe is therefore CONVERGENCE-BASED:
--             pass 1  best-effort leaf deletes (fast bulk path)
--             pass 2  loop: clear every table holding an FK into any anchor
--                     table, individual deletes fault-tolerant, until the
--                     anchor row count stops shrinking (or 10 rounds)
--             pass 3  delete the anchor rows themselves
--           Tables added by future migrations are covered automatically as
--           long as they reference one of the anchors. Sequences are NOT
--           reset — new rows continue after the seeded id range (harmless).
-- Gate    : install-release.sh only invokes this when deployment_licenses is
--           empty; never run it against a deployment that already accepted a
--           license.
-- =============================================================================

-- Anchor tables: the demo/business core. Everything referencing them is
-- drained in pass 2; the anchors themselves go in pass 3. tenants is
-- deliberately absent (it survives as the license-bound deployment tenant).
CREATE TEMP TABLE _empty_baseline_anchors (tbl REGCLASS);
INSERT INTO _empty_baseline_anchors (tbl) VALUES
    ('livestock'::regclass),
    ('devices'::regclass),
    ('farms'::regclass),
    ('users'::regclass),
    ('sites'::regclass),
    ('rtk_reference_points'::regclass),
    ('contracts'::regclass),
    ('subscriptions'::regclass);

-- Pass 1: best-effort leaf deletes (telemetry, logs, statuses, demo commerce).
-- Any FK blockage here is fine — pass 2 drains the referencers anyway.
DO $$
DECLARE
    tables_to_wipe TEXT[] := ARRAY[
        'alert_read_status',
        'contact_traces',
        'epidemic_dispositions',
        'physiology_events',
        'livestock_location_snapshots',
        'farm_signal_revisions',
        'estrus_scores',
        'health_snapshots',
        'anomaly_scores',
        'temperature_logs',
        'rumen_motility_logs',
        'activity_logs',
        'device_telemetry_logs',
        'gps_ingestion_tasks',
        'gps_logs',
        'capsule_map',
        'gps_quality_tests',
        'gps_quality_sessions',
        'installations',
        'device_licenses',
        'tb_device_bindings',
        'datagen_device_assignments',
        'farm_tile_tasks',
        'revenue_periods',
        'datagen_farm_controls',
        'synthesis_scenarios',
        'user_farm_assignments'
    ];
    t TEXT;
BEGIN
    FOREACH t IN ARRAY tables_to_wipe LOOP
        IF to_regclass('public.' || t) IS NOT NULL THEN
            BEGIN
                EXECUTE format('DELETE FROM %I', t);
            EXCEPTION WHEN others THEN
                NULL; -- blocked by an FK pass 2 does not know about yet
            END;
        END IF;
    END LOOP;
END $$;

-- Pass 2: convergence loop — clear every table holding an FK into any anchor
-- table. Individual deletes are fault-tolerant (a table whose own referencers
-- are not empty yet retries next round) until the total anchor row count
-- stops shrinking or 10 rounds elapse.
DO $$
DECLARE
    r RECORD;
    prev_total BIGINT;
    new_total BIGINT;
    row_count BIGINT;
    rounds INTEGER := 0;
BEGIN
    LOOP
        rounds := rounds + 1;
        prev_total := 0;
        FOR r IN SELECT tbl FROM _empty_baseline_anchors LOOP
            EXECUTE format('SELECT count(*) FROM %s', r.tbl) INTO row_count;
            prev_total := prev_total + row_count;
        END LOOP;
        FOR r IN
            SELECT DISTINCT con.conrelid::regclass AS tbl
            FROM pg_constraint con
            JOIN _empty_baseline_anchors a ON con.confrelid = a.tbl
            WHERE con.contype = 'f'
        LOOP
            BEGIN
                EXECUTE format('DELETE FROM %s', r.tbl);
            EXCEPTION WHEN others THEN
                NULL; -- referencers not drained yet; retry next round
            END;
        END LOOP;
        new_total := 0;
        FOR r IN SELECT tbl FROM _empty_baseline_anchors LOOP
            EXECUTE format('SELECT count(*) FROM %s', r.tbl) INTO row_count;
            new_total := new_total + row_count;
        END LOOP;
        EXIT WHEN new_total = prev_total OR rounds > 10;
    END LOOP;
END $$;

-- Pass 3: every referencing table drained — remove the anchor rows.
DO $$
DECLARE
    r RECORD;
BEGIN
    -- Referenced-first ordering inside the anchor set (sites/rtk/contracts/
    -- subscriptions before livestock/devices/users/farms).
    FOR r IN
        SELECT tbl FROM _empty_baseline_anchors
        WHERE tbl::text NOT IN ('livestock', 'devices', 'users', 'farms')
        ORDER BY tbl::text
    LOOP
        EXECUTE format('DELETE FROM %s', r.tbl);
    END LOOP;
    FOR r IN
        SELECT tbl FROM _empty_baseline_anchors
        WHERE tbl::text IN ('livestock', 'devices', 'users', 'farms')
        ORDER BY CASE tbl::text
            WHEN 'livestock' THEN 1 WHEN 'devices' THEN 2
            WHEN 'users' THEN 3 WHEN 'farms' THEN 4 END
    LOOP
        EXECUTE format('DELETE FROM %s', r.tbl);
    END LOOP;
END $$;

DROP TABLE _empty_baseline_anchors;

-- API keys: keep ONLY the tile-worker key (V36) — tile-worker polls with it
-- and every other value makes tile rendering fail with 401.
DELETE FROM api_keys
WHERE key_name <> '瓦片下载 Worker'
  AND key_hash <> '10373346c42b31e69a069264b2b2cbdf95002e551331baaa3ced4266adce5c62';

-- The deployment tenant survives as an empty shell the license binds to
-- (tenantId=1: deployment_installations / deployment_license_states are
-- tenant-keyed and the tile-worker key is tenant-scoped).
UPDATE tenants
SET name = 'Default',
    contact_name = '',
    contact_phone = ''
WHERE id = (SELECT MIN(id) FROM tenants);

-- Subscription skeleton: the subscriptions row itself is deployment
-- skeleton, not demo data — the first ACTIVE certificate import maps onto
-- it (CommerceLicenseAdapter.applyActiveLicense → loadSubscription throws
-- SUBSCRIPTION_NOT_FOUND when the row is missing; the TRIAL path creates
-- the row but the ACTIVE path does not). Re-seed the V6 shape (idempotent)
-- so an empty baseline + ACTIVE first license works end to end.
INSERT INTO subscriptions (tenant_id, tier, billing_model, status, billing_cycle, started_at, trial_ends_at)
SELECT (SELECT MIN(id) FROM tenants), 'basic', 'direct', 'trial', 'monthly', now(), now() + INTERVAL '30 days'
WHERE NOT EXISTS (
    SELECT 1 FROM subscriptions WHERE tenant_id = (SELECT MIN(id) FROM tenants)
);
