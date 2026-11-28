-- ============================================================
-- Fence validation pilot (issue #28, plan 2026-11-27, Task 1)
--
-- Controlled fence-breach validation trial: one fence is designated as a
-- test site, operators register ground-truth EXIT/RETURN events by hand,
-- and the system pairs them with real RULE alerts to measure detection rate
-- and latency. A later natural-observation window collects per-alert
-- TRUE/FALSE reviews for the false-alarm rate.
--
-- Additive-only migration: three NEW tables plus one nullable column on
-- `alerts`. No existing column, constraint or row is modified. Rollback is
-- `DROP TABLE fence_validation_alert_reviews, fence_validation_events,
-- fence_validation_sessions` and `ALTER TABLE alerts DROP COLUMN
-- validation_session_id` (the FK is dropped with either side).
--
-- Truth source is restricted to source='RULE' alerts (AGENTS.md §2): the
-- validation_session_id column exists only to attribute real alerts; DATAGEN
-- and AI alerts are excluded by the application layer, not by the schema.
-- ============================================================

-- ------------------------------------------------------------
-- 1. fence_validation_sessions — one validation run per row
--
-- Parameter columns are a snapshot taken at creation; the state machine
-- (DRAFT -> READY -> RUNNING -> NATURAL -> COMPLETED, or -> ABORTED) may
-- rewrite them while still DRAFT, never once RUNNING.
-- participant_livestock_ids is the operator-confirmed roster (at least one
-- head, validated in the application layer) that scopes readiness checks,
-- event registration and alert pairing.
-- ------------------------------------------------------------
CREATE TABLE fence_validation_sessions (
    id                        BIGSERIAL PRIMARY KEY,
    farm_id                   BIGINT       NOT NULL REFERENCES farms(id),
    site_fence_id             BIGINT       NOT NULL REFERENCES fences(id),
    site_source               VARCHAR(20)  NOT NULL CHECK (site_source IN ('EXISTING','NEW')),
    status                    VARCHAR(20)  NOT NULL CHECK (status IN
                              ('DRAFT','READY','RUNNING','NATURAL','COMPLETED','ABORTED')),
    -- Parameters (snapshot at creation, immutable once RUNNING)
    alert_timeout_seconds     INT          NOT NULL DEFAULT 90,
    min_detect_rate           NUMERIC(5,2) NOT NULL DEFAULT 95.00,
    max_false_alarm_rate      NUMERIC(5,2) NOT NULL DEFAULT 5.00,
    max_false_alarms_per_day  NUMERIC(5,2) NOT NULL DEFAULT 2.00,
    min_controlled_events     INT          NOT NULL DEFAULT 10,
    observation_hours         INT          NOT NULL DEFAULT 72,
    max_latency_seconds       INT          NOT NULL DEFAULT 90,
    -- Confirmed participant roster (at least one head). Scopes readiness
    -- checks, event registration and alert pairing.
    participant_livestock_ids JSONB        NOT NULL DEFAULT '[]'::jsonb,
    -- Readiness check snapshot
    readiness_snapshot        JSONB,
    -- Lifecycle
    started_at                TIMESTAMPTZ,
    controlled_ended_at       TIMESTAMPTZ,
    natural_started_at        TIMESTAMPTZ,
    completed_at              TIMESTAMPTZ,
    abort_reason              TEXT,
    conclusion                VARCHAR(24) CHECK (conclusion IN ('PASS','FAIL','INSUFFICIENT_SAMPLE')),
    conclusion_snapshot       JSONB,
    created_by                BIGINT,
    created_at                TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at                TIMESTAMPTZ NOT NULL DEFAULT now(),
    version                   BIGINT      NOT NULL DEFAULT 0
);

-- A farm may run at most one validation session at a time.
CREATE UNIQUE INDEX uq_fvs_active_per_farm
    ON fence_validation_sessions (farm_id)
    WHERE status IN ('RUNNING','NATURAL');

CREATE INDEX idx_fvs_farm_created ON fence_validation_sessions (farm_id, created_at DESC);
CREATE INDEX idx_fvs_site_fence   ON fence_validation_sessions (site_fence_id);

-- ------------------------------------------------------------
-- 2. fence_validation_events — L1 controlled ground-truth events
--
-- occurred_at is T0 (operator-registered truth time); window_end_at is
-- occurred_at + alert_timeout_seconds and bounds the pairing window.
-- expected_fence_id is a snapshot so the row stays meaningful after the
-- fence is edited or deleted. outcome=VOID marks a mis-registered event and
-- is excluded from every metric denominator.
-- matched_alert_id deliberately has no FK: alerts may be pruned by retention
-- maintenance, while the event ledger must keep its pairing history.
-- ------------------------------------------------------------
CREATE TABLE fence_validation_events (
    id                    BIGSERIAL PRIMARY KEY,
    session_id            BIGINT      NOT NULL REFERENCES fence_validation_sessions(id) ON DELETE CASCADE,
    livestock_id          BIGINT      NOT NULL REFERENCES livestock(id),
    kind                  VARCHAR(10) NOT NULL CHECK (kind IN ('EXIT','RETURN')),
    occurred_at           TIMESTAMPTZ NOT NULL,          -- T0, ground-truth instant
    window_end_at         TIMESTAMPTZ NOT NULL,          -- occurred_at + alert_timeout_seconds
    expected_alert_type   VARCHAR(40),                   -- EXIT -> FENCE_BREACH; RETURN -> NULL
    expected_fence_id     BIGINT,                        -- snapshot, survives fence deletion
    outcome               VARCHAR(10) NOT NULL DEFAULT 'PENDING'
                          CHECK (outcome IN ('PENDING','HIT','MISS','VOID')),  -- VOID = mis-registration, excluded from metrics
    void_reason           TEXT,
    matched_alert_id      BIGINT,
    matched_at            TIMESTAMPTZ,
    latency_seconds       INT,
    l3_verdict            VARCHAR(20) CHECK (l3_verdict IN
                          ('NONE','DATA_GAP','ALGORITHM','STRUCTURAL_MISS')),
    l3_note               TEXT,
    created_by            BIGINT,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_fve_session  ON fence_validation_events (session_id, occurred_at);
CREATE INDEX idx_fve_livestock ON fence_validation_events (session_id, livestock_id, occurred_at);
CREATE INDEX idx_fve_pending  ON fence_validation_events (window_end_at) WHERE outcome = 'PENDING';
-- One alert can be matched by at most one ground-truth event.
CREATE UNIQUE INDEX uq_fve_matched_alert ON fence_validation_events (matched_alert_id)
    WHERE matched_alert_id IS NOT NULL;

-- ------------------------------------------------------------
-- 3. fence_validation_alert_reviews — L2 natural-observation reviews
--
-- One verdict per (session, alert). alert_id intentionally has no FK for the
-- same retention reason as matched_alert_id above.
-- ------------------------------------------------------------
CREATE TABLE fence_validation_alert_reviews (
    id           BIGSERIAL PRIMARY KEY,
    session_id   BIGINT      NOT NULL REFERENCES fence_validation_sessions(id) ON DELETE CASCADE,
    alert_id     BIGINT      NOT NULL,
    verdict      VARCHAR(10) NOT NULL CHECK (verdict IN ('TRUE','FALSE','UNSURE')),
    note         TEXT,
    reviewed_by  BIGINT,
    reviewed_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (session_id, alert_id)
);

-- ------------------------------------------------------------
-- 4. alerts — attribute real alerts to a validation session
--
-- Nullable: only RULE alerts raised inside a RUNNING/NATURAL session get a
-- value. ON DELETE SET NULL keeps alerts when a session row is removed.
-- ------------------------------------------------------------
ALTER TABLE alerts
    ADD COLUMN validation_session_id BIGINT REFERENCES fence_validation_sessions(id) ON DELETE SET NULL;
CREATE INDEX idx_alerts_validation_session
    ON alerts (validation_session_id) WHERE validation_session_id IS NOT NULL;
