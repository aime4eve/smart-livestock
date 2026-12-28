\echo === ① 二轮：四台设备 03:10 后新 GPS（UTC）
SELECT d.id, d.dev_eui, count(*) AS fixes,
       to_char(max(g.recorded_at),'HH24:MI:SS') AS last_fix
FROM gps_logs g JOIN devices d ON d.id=g.device_id
WHERE d.id IN (306,328,379,511) AND g.recorded_at > '2026-12-28 03:10'
GROUP BY 1,2 ORDER BY 1;
\echo === ①b 四台设备 03:10 后心跳帧（含无定位）
SELECT d.id, d.dev_eui, count(*) AS frames,
       count(*) FILTER (WHERE t.latitude=0 AND t.longitude=0) AS nofix,
       to_char(max(t.report_time),'HH24:MI:SS') AS last_hb
FROM device_telemetry_logs t JOIN devices d ON d.id=t.device_id
WHERE d.id IN (306,328,379,511) AND t.report_time > '2026-12-28 03:10'
GROUP BY 1,2 ORDER BY 1;
\echo === ③ 二轮：03:10 后新告警（全库）
SELECT id, farm_id, type, status, device_id, to_char(created_at,'HH24:MI:SS') FROM alerts WHERE created_at > '2026-12-28 03:10' ORDER BY 1;
\echo === GPS 积压任务
SELECT status, count(*) FROM gps_ingestion_tasks GROUP BY 1;
\echo === 四台设备当前牲畜状态（movement_state / last_fix）
SELECT l.id, l.livestock_code, l.movement_state,
       to_char(l.last_fix_at,'HH24:MI:SS') AS last_fix,
       round(l.last_fix_latitude::numeric,5) AS lat, round(l.last_fix_longitude::numeric,5) AS lng
FROM livestock l WHERE l.id IN (111,112,115,116,117,118) ORDER BY l.id;
