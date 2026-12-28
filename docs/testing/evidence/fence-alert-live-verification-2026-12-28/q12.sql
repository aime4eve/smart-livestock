\echo === farm1 resolved_at>=今日 的告警（关单口径）
SELECT id, type, status, livestock_id, device_id,
       to_char(created_at,'MM-DD HH24:MI:SS') AS created,
       to_char(resolved_at,'HH24:MI:SS') AS resolved
FROM alerts
WHERE farm_id=1 AND resolved_at >= '2026-12-28'
ORDER BY resolved_at;
