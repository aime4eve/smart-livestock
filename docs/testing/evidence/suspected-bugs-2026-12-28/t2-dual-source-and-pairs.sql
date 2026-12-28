-- T2: devices with both ADGENTIC_PLATFORM and THINGSBOARD sources in gps_logs (7d)
SELECT g.device_id, d.dev_eui,
       count(*) FILTER (WHERE g.source='THINGSBOARD') AS tb,
       count(*) FILTER (WHERE g.source='AGENTIC_PLATFORM') AS ap
FROM gps_logs g JOIN devices d ON d.id=g.device_id
WHERE g.recorded_at >= now() - interval '7 days'
GROUP BY g.device_id, d.dev_eui
HAVING count(*) FILTER (WHERE g.source='THINGSBOARD')>0
   AND count(*) FILTER (WHERE g.source='AGENTIC_PLATFORM')>0
ORDER BY g.device_id;

-- Near-identical cross-source pairs in gps_logs (7d): same device, |dt|<=5s, same coords
WITH pairs AS (
  SELECT a.device_id, a.id AS id_a, b.id AS id_b, a.source AS src_a, b.source AS src_b,
         abs(extract(epoch FROM (a.recorded_at - b.recorded_at))) AS dt_s
  FROM gps_logs a JOIN gps_logs b
    ON a.device_id=b.device_id AND a.id < b.id
   AND a.source <> b.source
   AND abs(extract(epoch FROM (a.recorded_at - b.recorded_at))) <= 5
   AND a.latitude=b.latitude AND a.longitude=b.longitude
  WHERE a.recorded_at >= now() - interval '7 days'
    AND a.device_id IN (204,379,512)
)
SELECT device_id, count(*) AS pairs,
       round(percentile_cont(0.5) WITHIN GROUP (ORDER BY dt_s)::numeric,3) AS p50_s,
       round(min(dt_s)::numeric,3) AS min_s,
       round(max(dt_s)::numeric,3) AS max_s
FROM pairs GROUP BY device_id ORDER BY device_id;

-- 379 cross-source ms sample (last 48h)
SELECT source, to_char(recorded_at AT TIME ZONE 'Asia/Shanghai',
       'MM-DD HH24:MI:SS.MS') AS recorded_bjt,
       to_char(recorded_at AT TIME ZONE 'UTC','MM-DD HH24:MI:SS.MS') AS recorded_utc
FROM gps_logs WHERE device_id=379 AND recorded_at >= now() - interval '48 hours'
ORDER BY recorded_at DESC LIMIT 12;

-- ingestion task table (processed-and-deleted queue)
SELECT count(*) AS gps_ingestion_tasks_rows_7d
FROM gps_ingestion_tasks WHERE created_at >= now() - interval '7 days';
