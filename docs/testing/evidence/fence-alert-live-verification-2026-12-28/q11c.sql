\echo === farm1 今日告警全量（created_at 为准）
SELECT id, type, status, phase, livestock_id, device_id,
       to_char(created_at,'HH24:MI:SS') AS trig, to_char(resolved_at,'HH24:MI:SS') AS res
FROM alerts
WHERE farm_id=1 AND created_at >= '2026-12-28'
ORDER BY created_at;
\echo === farm1 全部告警近3天计数
SELECT date(created_at) d, status, count(*) FROM alerts WHERE farm_id=1 AND created_at >= '2026-12-25' GROUP BY 1,2 ORDER BY 1,2;
