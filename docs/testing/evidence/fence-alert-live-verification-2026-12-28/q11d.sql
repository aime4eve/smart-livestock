\echo === 全部农场今日告警
SELECT a.id, a.farm_id, a.type, a.status, a.device_id, a.livestock_id,
       to_char(a.created_at,'HH24:MI:SS') AS trig, to_char(a.resolved_at,'HH24:MI:SS') AS res
FROM alerts a
WHERE a.created_at >= '2026-12-28' ORDER BY a.created_at;
\echo === farm1 今日 resolved（含历史创建今日关单）
SELECT count(*) FROM alerts WHERE farm_id=1 AND (resolved_at >= '2026-12-28' OR updated_at >= '2026-12-28');
