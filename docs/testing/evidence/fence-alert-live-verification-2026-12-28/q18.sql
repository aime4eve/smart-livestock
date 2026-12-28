\echo === 四台标定会话状态
SELECT device_id, status, round(e_p90::numeric,2) AS e_p90, frame_count, to_char(created_at,'MM-DD HH24:MI') AS created
FROM device_calibration_sessions WHERE device_id IN (306,328,379,511) ORDER BY device_id, created_at DESC;
