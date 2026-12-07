-- ============================================================
-- Device GPS quality and feedback (issue #78, 2026-12-07)
--
-- device_gps_quality: one current estimate per device, written by the
--   scheduled HistoricalRestQualityProvider (and later the reported
--   accuracy provider). e_p95_m is the value used by the alert engine;
--   e_p50_m is display-only.
-- alert_feedback: customer verdict on one alert (TRUE / FALSE / UNSURE).
-- stationary_feedback: customer verdict on one backend-generated stationary
--   candidate window. Idempotent per (device, window, user).
--
-- Additive only. Rollback: DROP TABLE stationary_feedback, alert_feedback,
-- device_gps_quality.
-- ============================================================

CREATE TABLE device_gps_quality (
    device_id         BIGINT PRIMARY KEY REFERENCES devices(id),
    e_p50_m           NUMERIC(8,2),
    e_p95_m           NUMERIC(8,2),
    confidence        VARCHAR(20) NOT NULL,
    source            VARCHAR(20) NOT NULL,
    sample_count      INTEGER     NOT NULL DEFAULT 0,
    rest_sample_count INTEGER     NOT NULL DEFAULT 0,
    snr_median        NUMERIC(4,1),
    window_start      TIMESTAMPTZ,
    window_end        TIMESTAMPTZ,
    details           JSONB,
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_dgq_confidence
        CHECK (confidence IN ('HIGH','MEDIUM','LOW','UNCALIBRATED')),
    CONSTRAINT chk_dgq_source
        CHECK (source IN ('HISTORICAL_REST','REPORTED_ACCURACY','DEFAULT'))
);

CREATE TABLE alert_feedback (
    id         BIGSERIAL PRIMARY KEY,
    alert_id   BIGINT      NOT NULL REFERENCES alerts(id) ON DELETE CASCADE,
    user_id    BIGINT      NOT NULL REFERENCES users(id),
    verdict    VARCHAR(10) NOT NULL,
    note       TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_alert_feedback_user UNIQUE (alert_id, user_id),
    CONSTRAINT chk_alert_feedback_verdict
        CHECK (verdict IN ('TRUE','FALSE','UNSURE'))
);

CREATE TABLE stationary_feedback (
    id           BIGSERIAL PRIMARY KEY,
    device_id    BIGINT      NOT NULL REFERENCES devices(id),
    livestock_id BIGINT      REFERENCES livestock(id),
    window_start TIMESTAMPTZ NOT NULL,
    window_end   TIMESTAMPTZ NOT NULL,
    user_id      BIGINT      NOT NULL REFERENCES users(id),
    verdict      VARCHAR(10) NOT NULL,
    note         TEXT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_stationary_feedback_window
        UNIQUE (device_id, window_start, window_end, user_id),
    CONSTRAINT chk_stationary_feedback_verdict
        CHECK (verdict IN ('YES','NO','UNSURE'))
);
