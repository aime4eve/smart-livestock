\echo === fence63 六台设备质量分层
SELECT d.id, d.dev_eui, q.confidence, q.source, q.e_p50, q.e_p95
FROM device_gps_quality q JOIN devices d ON d.id=q.device_id
WHERE d.id IN (306,328,379,511,512,514) ORDER BY d.id;
\echo === 328 断流窗口心跳特征 02:30-03:13 UTC
SELECT count(*) AS frames, count(*) FILTER (WHERE latitude=0 AND longitude=0) AS nofix,
       max(battery) AS batt
FROM device_telemetry_logs WHERE device_id=328 AND report_time BETWEEN '2026-12-28 02:30' AND '2026-12-28 03:13';
\echo === 328 恢复帧与出栏帧细节
SELECT to_char(recorded_at,'HH24:MI:SS') AS t, round(latitude::numeric,5) lat, round(longitude::numeric,5) lng, accuracy
FROM gps_logs WHERE device_id=328 AND recorded_at > '2026-12-28 02:25' ORDER BY recorded_at;
