-- T3 supporting snapshot: telemetry stream count / latest gps frame for the 6 devices
SELECT device_id, count(*) AS frames_24h,
       max(recorded_at AT TIME ZONE 'UTC') AS last_gps_utc
FROM gps_logs
WHERE device_id IN (306,328,379,511,512,514)
  AND recorded_at >= now() - interval '24 hours'
GROUP BY device_id ORDER BY device_id;
