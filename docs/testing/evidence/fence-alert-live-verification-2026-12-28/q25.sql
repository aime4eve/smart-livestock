-- Alert fence attribution + suppression state + G2 duplicates (final)
SELECT a.id, a.fence_id, f.name FROM alerts a JOIN fences f ON f.id=a.fence_id
 WHERE a.id IN (12715,12716,12717,12718,12719,12720,12721) ORDER BY a.id;
SELECT id, suppressed_alert_id, scope_key, suppressed_at, cleared_at, cleared_reason
FROM alert_suppressions ORDER BY id DESC LIMIT 6;
-- G2: dup pairs last 90 min
SELECT a.device_id, a.source, a.recorded_at, b.source, b.recorded_at,
       abs(extract(epoch from a.recorded_at-b.recorded_at)) AS gap_s
FROM gps_logs a JOIN gps_logs b ON a.device_id=b.device_id
  AND a.id < b.id AND b.source <> a.source
  AND abs(extract(epoch from a.recorded_at-b.recorded_at)) < 5
WHERE a.device_id=379 AND a.recorded_at > now() - interval '90 minutes'
ORDER BY a.recorded_at DESC LIMIT 5;
