-- T1: quality layer vs COMPLETED calibration session for 328/355
SELECT q.device_id, d.dev_eui, q.source, q.confidence, q.e_p50_m, q.e_p95_m,
       q.e_static_m, q.e_static_source, q.sample_count, q.rest_sample_count,
       q.effective_since AT TIME ZONE 'UTC' AS effective_since_utc,
       q.window_start AT TIME ZONE 'UTC' AS window_start_utc,
       q.updated_at AT TIME ZONE 'UTC' AS updated_at_utc
FROM device_gps_quality q JOIN devices d ON d.id=q.device_id
WHERE q.device_id IN (328,355);

-- COMPLETED sessions with frame counts / e_p90
SELECT s.device_id, d.dev_eui, count(*) AS sessions,
       max(s.ended_at AT TIME ZONE 'UTC') AS last_end_utc,
       max(s.e_p90) AS e_p90, max(s.frame_count) AS frame_count
FROM device_calibration_sessions s JOIN devices d ON d.id=s.device_id
WHERE s.status='COMPLETED'
GROUP BY s.device_id, d.dev_eui ORDER BY s.device_id;
