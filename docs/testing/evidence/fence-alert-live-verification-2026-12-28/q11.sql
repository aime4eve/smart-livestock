\echo === farm1 今日(2026-12-28)告警全量
SELECT id, type, status, phase, livestock_id, device_id,
       to_char(triggered_at,'HH24:MI:SS') AS trig, to_char(resolved_at,'HH24:MI:SS') AS res
FROM alerts
WHERE farm_id=1 AND triggered_at >= '2026-12-28'
ORDER BY triggered_at;
