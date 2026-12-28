\echo === gps_logs 列名
SELECT string_agg(column_name, ', ') FROM information_schema.columns WHERE table_name='gps_logs';
\echo === 328 心跳 02:29-03:13
SELECT to_char(report_time,'HH24:MI:SS') t, round(latitude::numeric,4) lat, round(longitude::numeric,4) lng, battery_level, rssi
FROM device_telemetry_logs WHERE device_id=328 AND report_time BETWEEN '2026-12-28 02:29' AND '2026-12-28 03:13' ORDER BY report_time;
