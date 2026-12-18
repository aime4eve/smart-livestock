-- #141 device static calibration (productization P0): carry GNSS quality
-- indicators (hdop, satellite_count) through the ingestion chain into
-- gps_logs and device_telemetry_logs. Pure additive change: old firmware
-- simply leaves the new columns NULL; no backfill, no constraint.
-- Rollback = DROP COLUMN on the three tables below + re-create
-- v_telemetry_canonical (statement at the bottom keeps it consistent).
--
-- Partitioning notes (verified against existing DDL):
-- * device_telemetry_logs is PARTITION BY RANGE (report_time): ADD COLUMN on
--   the parent propagates to every partition (PG 11+ fast default), same
--   precedent as V20260729120000__nix79_manual_import_source.sql. No
--   per-partition DDL and no default-partition re-attach needed.
-- * gps_logs (V3) and gps_ingestion_tasks (V20260822200000) are plain tables.
-- * gps_ingestion_tasks carries the columns because the GPS outbox is the
--   transactional hop between telemetry ingest and the async gps_logs write;
--   without them the values would be lost between the two writes (accuracy
--   is carried the same way).

ALTER TABLE gps_logs
    ADD COLUMN IF NOT EXISTS hdop NUMERIC(4,1),
    ADD COLUMN IF NOT EXISTS satellite_count INT;

ALTER TABLE gps_ingestion_tasks
    ADD COLUMN IF NOT EXISTS hdop NUMERIC(4,1),
    ADD COLUMN IF NOT EXISTS satellite_count INT;

ALTER TABLE device_telemetry_logs
    ADD COLUMN IF NOT EXISTS hdop NUMERIC(4,1),
    ADD COLUMN IF NOT EXISTS satellite_count INT;

-- v_telemetry_canonical snapshots its column list at CREATE time (see
-- V20261106120000__telemetry_canonical_view.sql): re-create it so the new
-- columns stay visible to canonical-view consumers. Definition unchanged.
CREATE OR REPLACE VIEW v_telemetry_canonical AS
SELECT DISTINCT ON (device_id, sec)
       s.*
FROM (
    SELECT t.*,
           date_trunc('second', t.report_time) AS sec,
           CASE t.source
               WHEN 'AGENTIC_PLATFORM' THEN 0
               WHEN 'THINGSBOARD' THEN 1
               WHEN 'HTTP' THEN 2
               ELSE 3
           END AS prio
    FROM device_telemetry_logs t
    WHERE t.source <> 'DATAGEN'
) s
ORDER BY device_id, sec, prio, id;
