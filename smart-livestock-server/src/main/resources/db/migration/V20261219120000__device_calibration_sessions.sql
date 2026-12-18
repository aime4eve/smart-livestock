-- ============================================================
-- Anchor-guided device calibration sessions (issue #141, Task 4)
--
-- device_calibration_sessions: one row per anchor-guided static
-- calibration attempt (#141 anchor-ruler split, spec v1.2 §3):
--   * anchor_lat/lng   — the rancher's phone GPS anchor; legality
--                        gauge only (50 m keep-in radius), never the
--                        basis of E;
--   * basis_lat/lng    — the session frame-median position, written
--                        at finish; NULL while IN_PROGRESS (the ruler
--                        E is computed against);
--   * e_p90            — frame-spread P90 clamp [5,50] m, written at
--                        finish when COMPLETED.
--
-- ORTHOGONALITY NOTE (review item, do not conflate): this table's
-- "source" is the SESSION ORIGIN dimension (RANCHER_SESSION vs
-- ADMIN_SESSION, i.e. who started the calibration). It is a different
-- concept from device_gps_quality.e_static_source (#141 B1/R3), which
-- is the EFFECTIVE-VALUE dimension of e_static_m
-- (CALIBRATION_SESSION / CALIBRATION_POINT / REPORTED_ACCURACY /
-- MODEL_DEFAULT). A COMPLETED RANCHER_SESSION makes
-- e_static_source=CALIBRATION_SESSION via the resolver; the two
-- columns never share a value space.
--
-- Status lifecycle: IN_PROGRESS -> COMPLETED (>= 20 frames, finish
-- endpoint) / INSUFFICIENT (finish with < 20 frames) / ABANDONED
-- (left anchor radius / manual / 24 h TTL lazy timeout).
--
-- farm_id carries a FK following the fences-table precedent
-- (V2__create_ranch_tables.sql: farm_id BIGINT NOT NULL REFERENCES
-- farms(id)).
--
-- Additive only. Rollback: DROP TABLE device_calibration_sessions.
-- ============================================================

CREATE TABLE IF NOT EXISTS device_calibration_sessions (
    id            BIGSERIAL PRIMARY KEY,
    device_id     BIGINT NOT NULL REFERENCES devices(id),
    farm_id       BIGINT NOT NULL REFERENCES farms(id),
    anchor_lat    NUMERIC(10,7) NOT NULL,          -- rancher phone GPS anchor (#141 anchor-ruler split)
    anchor_lng    NUMERIC(10,7) NOT NULL,
    basis_lat     NUMERIC(10,7),                   -- session frame median (written at finish; null while in progress)
    basis_lng     NUMERIC(10,7),
    started_at    TIMESTAMPTZ NOT NULL,
    ended_at      TIMESTAMPTZ,
    status        VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS',
    frame_count   INT NOT NULL DEFAULT 0,
    e_p90         NUMERIC(8,2),
    abort_reason  VARCHAR(30),
    source        VARCHAR(20) NOT NULL DEFAULT 'RANCHER_SESSION',
    created_by    BIGINT,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_dcs_status CHECK (status IN ('IN_PROGRESS','COMPLETED','ABANDONED','INSUFFICIENT')),
    CONSTRAINT chk_dcs_abort CHECK (abort_reason IS NULL OR abort_reason IN ('LEFT_ANCHOR_RADIUS','FRAMES_INSUFFICIENT','MANUAL','SESSION_TIMEOUT')),
    CONSTRAINT chk_dcs_source CHECK (source IN ('RANCHER_SESSION','ADMIN_SESSION'))
);
CREATE INDEX IF NOT EXISTS idx_dcs_device_status ON device_calibration_sessions(device_id, status);
