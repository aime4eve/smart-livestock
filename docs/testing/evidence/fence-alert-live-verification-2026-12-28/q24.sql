-- Final snapshot for afternoon report (timestamped)
SELECT now() AS db_now_utc;
-- Current ACTIVE alerts
SELECT a.id, a.type, a.status, a.livestock_id, l.livestock_code, a.created_at, a.handled_by
FROM alerts a LEFT JOIN livestock l ON l.id=a.livestock_id
WHERE a.farm_id=1 AND a.status='ACTIVE' ORDER BY a.id;
-- Latest valid fix per device (last 3h)
SELECT DISTINCT ON (device_id) device_id, recorded_at, latitude, longitude
FROM gps_logs WHERE device_id IN (306,328,379,511,512,514)
  AND recorded_at > now() - interval '3 hours'
  AND (latitude, longitude) <> (0,0)
ORDER BY device_id, recorded_at DESC;
