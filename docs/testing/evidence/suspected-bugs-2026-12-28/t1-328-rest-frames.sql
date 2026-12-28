-- T1: rest frames (motion_intensity <= 0.15 g) before/after trust start for 328
WITH q AS (
  SELECT effective_since FROM device_gps_quality WHERE device_id=328
)
SELECT 'before_trust_start' AS segment,
       count(*) AS frames,
       count(*) FILTER (WHERE t.motion_intensity <= 0.15) AS rest_frames,
       min(t.report_time AT TIME ZONE 'UTC') AS first_utc,
       max(t.report_time AT TIME ZONE 'UTC') AS last_utc
FROM device_telemetry_logs t, q
WHERE t.device_id=328 AND t.report_time >= (now() AT TIME ZONE 'UTC') - interval '30 days'
  AND t.report_time < q.effective_since AT TIME ZONE 'UTC'
UNION ALL
SELECT 'after_trust_start',
       count(*),
       count(*) FILTER (WHERE t.motion_intensity <= 0.15),
       min(t.report_time AT TIME ZONE 'UTC'),
       max(t.report_time AT TIME ZONE 'UTC')
FROM device_telemetry_logs t, q
WHERE t.device_id=328 AND t.report_time >= q.effective_since AT TIME ZONE 'UTC';
