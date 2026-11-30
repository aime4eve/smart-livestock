-- ============================================================
-- Livestock movement tracking (issue #23, 2026-11-30)
--
-- Fence alerts used to be evaluated per fix against every active fence,
-- so one GPS jump fanned out into one alert per fence and every in/out
-- flip re-fired them (test: 64 alerts in one morning for a standing
-- animal). Alert evaluation now follows the rules ruled on the issue
-- (note_2154 / note_2156):
--   * only a real exit (previous credible fix inside a fence, current
--     fix outside it) raises an alert;
--   * plausibility is judged per animal against its own movement
--     profile (livestock_movement_profiles), falling back to the species
--     ceiling until the profile is learned;
--   * an implausible fix is GPS DRIFT: it does not move the credible
--     position; three consecutive drift fixes heading the same way make a
--     TRANSPORT, which is tracked but not alerted;
--   * continuity broken by drift, transport or a gap longer than 12 h
--     re-baselines the position without any alert.
--
-- This migration adds the columns that carry the rule state on the
-- animal, the per-fix movement record and the movement profile.
--
-- Additive only. Rollback: DROP TABLE livestock_movement_profiles,
-- livestock_movement_logs and ALTER TABLE livestock DROP COLUMN
-- movement_state, species, last_fix_latitude, last_fix_longitude,
-- last_fix_at, drift_streak, drift_prev_bearing.
-- ============================================================

-- ------------------------------------------------------------
-- 1. livestock — species profile selector, movement state and raw fix
--
-- species selects the speed ceiling (cattle / sheep / horse / camel; the
-- GAT-100 target animals). Every existing row is a cattle breed, hence the
-- CATTLE default. movement_state is the fence-alert state machine
-- (NORMAL -> DRIFT -> TRANSPORT -> RECOVERING -> NORMAL); it is internal
-- to GpsLogEventConsumer and not exposed as editable data.
--
-- last_fix_* is the RAW latest processed fix (always advances), kept apart
-- from last_latitude/last_longitude/last_position_at, which hold the
-- CREDIBLE position and stop advancing on a drift fix. The raw fix gives
-- the heading of each drift step (drift_prev_bearing, compass degrees);
-- drift_streak counts the consecutive drift fixes.
-- ------------------------------------------------------------
ALTER TABLE livestock ADD COLUMN species VARCHAR(20) NOT NULL DEFAULT 'CATTLE';
ALTER TABLE livestock ADD COLUMN movement_state VARCHAR(20) NOT NULL DEFAULT 'NORMAL';
ALTER TABLE livestock ADD COLUMN last_fix_latitude DECIMAL(10,7);
ALTER TABLE livestock ADD COLUMN last_fix_longitude DECIMAL(10,7);
ALTER TABLE livestock ADD COLUMN last_fix_at TIMESTAMP;
ALTER TABLE livestock ADD COLUMN drift_streak INTEGER NOT NULL DEFAULT 0;
ALTER TABLE livestock ADD COLUMN drift_prev_bearing DOUBLE PRECISION;

ALTER TABLE livestock ADD CONSTRAINT ck_livestock_species
    CHECK (species IN ('CATTLE','SHEEP','HORSE','CAMEL'));
ALTER TABLE livestock ADD CONSTRAINT ck_livestock_movement_state
    CHECK (movement_state IN ('NORMAL','DRIFT','TRANSPORT','RECOVERING'));

-- ------------------------------------------------------------
-- 2. livestock_movement_logs — one row per evaluated GPS fix
--
-- distance_m is measured from the previous CREDIBLE fix (drift and
-- transport fixes do not advance it, so a jump never inflates the daily
-- distance). Monthly partitioned on recorded_at through the same
-- partition_ops scheme as the other time-series tables
-- (PartitionMaintenanceService owns the partitions).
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
        CHECK (movement_state IN ('NORMAL','DRIFT','TRANSPORT','RECOVERING'))
) PARTITION BY RANGE (recorded_at);

-- PartitionMaintenanceService moves rows out of here into monthly partitions.
CREATE TABLE livestock_movement_logs_default
    PARTITION OF livestock_movement_logs DEFAULT;

CREATE INDEX idx_lml_livestock_recorded
    ON livestock_movement_logs (livestock_id, recorded_at DESC);
CREATE INDEX idx_lml_farm_recorded
    ON livestock_movement_logs (farm_id, recorded_at);

-- ------------------------------------------------------------
-- 3. livestock_movement_profiles — each animal's own movement picture
--
-- Learned from the animal's NORMAL (trusted) fix pairs over a rolling
-- window of farm-local days. A day counts as qualified with at least
-- MIN_SAMPLES_PER_DAY trusted pairs; with at least MIN_QUALIFIED_DAYS
-- qualified days in the window the profile is LEARNED and its alert
-- threshold min(max(K * speed_p95_mps, FLOOR), species ceiling) applies;
-- otherwise the animal keeps the species ceiling (source DEFAULT). The
-- thresholds live in MovementProfileProperties. Synthetic (DATAGEN) and
-- imported (MANUAL_IMPORT) fixes never enter a profile.
-- ------------------------------------------------------------
CREATE TABLE livestock_movement_profiles (
    livestock_id       BIGINT PRIMARY KEY,
    farm_id            BIGINT        NOT NULL,
    source             VARCHAR(12)   NOT NULL,
    speed_p50_mps      NUMERIC(7,4),
    speed_p95_mps      NUMERIC(7,4),
    speed_max_mps      NUMERIC(7,4),
    threshold_mps      NUMERIC(7,4),
    sample_count       INTEGER       NOT NULL DEFAULT 0,
    qualified_days     INTEGER       NOT NULL DEFAULT 0,
    window_start       TIMESTAMP,
    computed_at        TIMESTAMP     NOT NULL,
    algorithm_version  VARCHAR(16)   NOT NULL,
    CONSTRAINT ck_lmp_source CHECK (source IN ('DEFAULT','LEARNED')),
    CONSTRAINT ck_lmp_learned_has_p95
        CHECK ((source = 'LEARNED') = (speed_p95_mps IS NOT NULL))
);
