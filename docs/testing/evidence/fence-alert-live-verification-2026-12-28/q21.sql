\echo === 今日告警带 fence_id/severity
SELECT id, type, status, fence_id, severity, message_key, device_id, livestock_id,
       to_char(created_at,'HH24:MI:SS') AS c, to_char(resolved_at,'HH24:MI:SS') AS r
FROM alerts WHERE farm_id=1 AND created_at > '2026-12-28' ORDER BY created_at;
\echo === 抑制行8/9详情
SELECT id, alert_type, livestock_id, fence_id, suppressed_alert_id, suppressed_by,
       to_char(suppressed_at,'HH24:MI:SS') AS sup, to_char(cleared_at,'HH24:MI:SS') AS clr, cleared_reason
FROM alert_suppressions WHERE id IN (8,9);
\echo === fences 表列名（找版本/更新时间列）
SELECT string_agg(column_name,', ') FROM information_schema.columns WHERE table_name='fences';
\echo === 五台ACTIVE设备最近3帧
SELECT device_id, to_char(recorded_at,'HH24:MI:SS') AS t, round(latitude::numeric,5) lat, round(longitude::numeric,5) lng, accuracy, source
FROM gps_logs WHERE device_id IN (306,328,379,511,514) AND recorded_at > '2026-12-28 03:30'
ORDER BY device_id, recorded_at;
