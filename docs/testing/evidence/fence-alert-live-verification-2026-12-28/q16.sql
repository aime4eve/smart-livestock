\echo === fence63 六台设备质量分层（修正列名）
SELECT d.id, d.dev_eui, q.confidence, q.source, q.e_p50_m, q.e_p95_m
FROM device_gps_quality q JOIN devices d ON d.id=q.device_id
WHERE d.id IN (306,328,379,511,512,514) ORDER BY d.id;
\echo === 328 gps_logs 全列（源与精度）02:25 后
SELECT to_char(recorded_at,'HH24:MI:SS') t, source, round(latitude::numeric,5) lat, round(longitude::numeric,5) lng, accuracy, satellites
FROM gps_logs WHERE device_id=328 AND recorded_at > '2026-12-28 02:25' ORDER BY recorded_at;
\echo === 328 遥测心跳 02:29-03:13（列名探测后取关键列）
SELECT column_name FROM information_schema.columns WHERE table_name='device_telemetry_logs' AND ordinal_position<=14 ORDER BY ordinal_position;
