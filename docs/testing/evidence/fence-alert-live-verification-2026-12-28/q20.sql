\echo === NOW(UTC/北京)
SELECT now()::time AS utc_now, (now() AT TIME ZONE 'Asia/Shanghai')::time AS bj_now;
\echo === ①a 四台 03:30UTC 后 GPS 帧
SELECT d.id, d.dev_eui, count(*) AS fixes, min(g.recorded_at)::time AS first_f, max(g.recorded_at)::time AS last_f
FROM gps_logs g JOIN devices d ON d.id=g.device_id
WHERE d.id IN (306,328,379,511) AND g.recorded_at > '2026-12-28 03:30'
GROUP BY 1,2 ORDER BY 1;
\echo === ①b 心跳统计(含nofix)
SELECT d.id, d.dev_eui, count(*) AS frames,
       count(*) FILTER (WHERE t.latitude=0 AND t.longitude=0) AS nofix,
       max(t.report_time)::time AS last_hb
FROM device_telemetry_logs t JOIN devices d ON d.id=t.device_id
WHERE d.id IN (306,328,379,511) AND t.report_time > '2026-12-28 03:30'
GROUP BY 1,2 ORDER BY 1;
\echo === ①c 379 跨源重复对(03:30后)
SELECT count(*) AS dup_pairs
FROM gps_logs a JOIN gps_logs b ON a.device_id=b.device_id AND a.id<b.id
  AND abs(extract(epoch FROM (a.recorded_at-b.recorded_at))) < 2
  AND a.latitude=b.latitude AND a.longitude=b.longitude AND a.source<>b.source
WHERE a.device_id=379 AND a.recorded_at > '2026-12-28 03:30';
\echo === ①d 采集积压
SELECT count(*) FROM gps_ingestion_tasks;
\echo === ②a 六台质量分层
SELECT d.id, d.dev_eui, q.confidence, q.source, q.e_p50_m, q.e_p95_m
FROM device_gps_quality q JOIN devices d ON d.id=q.device_id
WHERE d.id IN (306,328,379,511,512,514) ORDER BY d.id;
\echo === ②b 标定会话新增(12-28起)
SELECT device_id, status, round(e_p90::numeric,2) AS e_p90, frame_count, to_char(created_at,'MM-DD HH24:MI') AS c FROM device_calibration_sessions WHERE created_at > '2026-12-28' ORDER BY created_at;
\echo === ③a 新告警(03:10UTC后全库)
SELECT id, farm_id, type, status, phase, device_id, livestock_id,
       to_char(created_at,'MM-DD HH24:MI:SS') AS created_utc,
       to_char(resolved_at,'MM-DD HH24:MI:SS') AS resolved_utc, handled_by, acknowledged_by
FROM alerts WHERE created_at > '2026-12-28 03:10' ORDER BY created_at;
\echo === ③b 当前ACTIVE全库
SELECT id, farm_id, type, device_id, livestock_id, to_char(created_at,'MM-DD HH24:MI') AS c_utc FROM alerts WHERE status='ACTIVE' ORDER BY created_at;
\echo === ③c 六头牲畜状态
SELECT l.id, l.livestock_code, l.movement_state, to_char(l.last_fix_at,'HH24:MI:SS') AS fix_utc,
       round(l.last_fix_latitude::numeric,5) lat, round(l.last_fix_longitude::numeric,5) lng
FROM livestock l WHERE l.id IN (111,112,115,116,117,118) ORDER BY l.id;
\echo === ③d 生效中抑制
SELECT * FROM alert_suppressions WHERE cleared_at IS NULL ORDER BY id;
\echo === ③e farm1围栏配置
SELECT id, name, fence_type, alert_on_exit, buffer_distance FROM fences WHERE farm_id=1 ORDER BY id;
\echo === ③f 今日抑制动作全记录
SELECT id, to_char(suppressed_at,'HH24:MI:SS') AS sup_utc, to_char(cleared_at,'HH24:MI:SS') AS clr_utc, cleared_reason FROM alert_suppressions WHERE suppressed_at > '2026-12-28' ORDER BY id;
