SELECT q.device_id, q.source, q.confidence, q.e_static_source,
       (SELECT count(*) FROM device_calibration_sessions s WHERE s.device_id=q.device_id AND s.status='COMPLETED') AS completed_sessions
FROM device_gps_quality q
WHERE q.source='DEFAULT'
ORDER BY q.device_id;
