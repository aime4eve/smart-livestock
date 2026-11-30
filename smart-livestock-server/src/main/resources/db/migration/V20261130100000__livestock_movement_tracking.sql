-- ============================================================
-- Livestock movement tracking (issue #23, 2026-11-30)
--
-- Fence alerts used to be evaluated per fix against every active fence,
-- so one GPS jump fanned out into one alert per fence and every in/out
-- flip re-fired them (test: 24 alerts in 5 minutes for a standing animal).
-- Alert evaluation now follows the confirmed movement rules:
--   * only a real exit (previous credible fix inside a fence, current fix
--     outside it) raises an alert;
--   * a fix the animal cannot physically have reached (implied speed above
--     the species ceiling) is untrusted: it neither moves the credible
--     position nor raises or resolves alerts;
--   * a second untrusted fix that keeps moving away from the held credible
--     position is a transport, tracked but not alerted until two trusted
--     fixes in a row (the same jump point reported again is not);
--
-- This migration adds the two columns that carry the rule state on the
-- animal (species profile + movement state machine) and the per-fix
-- movement record behind the UI movement summary.
--
-- Additive only: NOT NULL columns with defaults plus three nullable columns
-- on `livestock`, and one NEW monthly-partitioned table. Rollback: DROP TABLE
-- livestock_movement_logs and ALTER TABLE livestock DROP COLUMN movement_state,
-- DROP COLUMN species, DROP COLUMN last_fix_latitude, DROP COLUMN last_fix_longitude,
-- DROP COLUMN last_fix_at.
-- ============================================================

-- ------------------------------------------------------------
-- 1. livestock — species profile selector, movement state and raw fix
--
-- species selects the speed ceiling (cattle / sheep / horse / camel; the
-- GAT-100 target animals). Every existing row is a cattle breed, hence the
-- CATTLE default. movement_state is the fence-alert state machine
-- (NORMAL -> SUSPECT -> TRANSPORT -> RECOVERING -> NORMAL); it is internal
-- to GpsLogEventConsumer and not exposed as editable data.
--
-- last_fix_* is the RAW latest processed fix (always advances), kept apart
-- from last_latitude/last_longitude/last_position_at, which hold the
-- CREDIBLE position and stop advancing on a suspect fix. The two together
-- tell a vehicle transport (each fix further from the held credible point)
-- from a device that keeps reporting the same jump point (test device 359:
-- A A B A B B A — the repeated B must not start a transport).
-- ------------------------------------------------------------
ALTER TABLE livestock ADD COLUMN species VARCHAR(20) NOT NULL DEFAULT 'CATTLE';
ALTER TABLE livestock ADD COLUMN movement_state VARCHAR(20) NOT NULL DEFAULT 'NORMAL';
ALTER TABLE livestock ADD COLUMN last_fix_latitude DECIMAL(10,7);
ALTER TABLE livestock ADD COLUMN last_fix_longitude DECIMAL(10,7);
ALTER TABLE livestock ADD COLUMN last_fix_at TIMESTAMP;

ALTER TABLE livestock ADD CONSTRAINT ck_livestock_species
    CHECK (species IN ('CATTLE','SHEEP','HORSE','CAMEL'));
ALTER TABLE livestock ADD CONSTRAINT ck_livestock_movement_state
    CHECK (movement_state IN ('NORMAL','SUSPECT','TRANSPORT','RECOVERING'));

-- ------------------------------------------------------------
-- 2. livestock_movement_logs — one row per evaluated GPS fix
--
-- distance_m is measured from the previous CREDIBLE fix (untrusted fixes
-- do not advance it), so a jump never inflates the daily distance the way
-- activity_logs.distance_meters (raw previous fix) can. Monthly partitioned
-- on recorded_at through the same partition_ops scheme as the other
-- time-series tables (PartitionMaintenanceService owns the partitions).
-- ------------------------------------------------------------
CREATE TABLE livestock_movement_logs (
    id               BIGSERIAL,
    livestock_id     BIGINT        NOT NULL,
    device_id        BIGINT        NOT NULL,
    farm_id          BIGINT        NOT NULL,
    prev_recorded_at TIMESTAMPTZ,
    recorded_at      TIMESTAMPTZ   NOT NULL,
    distance_m       NUMERIC(8,2)  NOT NULL DEFAULT 0,
    speed_mps        NUMERIC(6,2),
    movement_state   VARCHAR(20)   NOT NULL,
    source           VARCHAR(20)   NOT NULL,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_lml_movement_state
        CHECK (movement_state IN ('NORMAL','SUSPECT','TRANSPORT','RECOVERING'))
) PARTITION BY RANGE (recorded_at);

-- PartitionMaintenanceService moves rows out of here into monthly partitions.
CREATE TABLE livestock_movement_logs_default
    PARTITION OF livestock_movement_logs DEFAULT;

CREATE INDEX idx_lml_livestock_recorded
    ON livestock_movement_logs (livestock_id, recorded_at DESC);
CREATE INDEX idx_lml_farm_recorded
    ON livestock_movement_logs (farm_id, recorded_at);
