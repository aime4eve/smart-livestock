-- T4: 48h telemetry uplink interval distribution (4 devices from report)
WITH frames AS (
  SELECT device_id, report_time,
         LAG(report_time) OVER (PARTITION BY device_id ORDER BY report_time) AS prev
  FROM device_telemetry_logs
  WHERE device_id IN (306,328,379,511)
    AND report_time > (now() AT TIME ZONE 'UTC') - interval '48 hours'
), iv AS (
  SELECT device_id, report_time, prev,
         EXTRACT(EPOCH FROM (report_time - prev)) AS gap_s
  FROM frames WHERE prev IS NOT NULL
)
SELECT device_id,
       count(*) AS gaps,
       count(*) FILTER (WHERE gap_s>5) AS real_gaps,
       round(percentile_cont(0.5) WITHIN GROUP (ORDER BY gap_s)::numeric,1) AS p50_s,
       round(percentile_cont(0.95) WITHIN GROUP (ORDER BY gap_s)::numeric,1) AS p95_s,
       round(max(gap_s)::numeric,1) AS max_gap_s,
       count(*) FILTER (WHERE gap_s<=5) AS near_duplicate_pairs,
       to_char(max(report_time),'YYYY-MM-DD HH24:MI:SS') AS last_report_utc
FROM iv GROUP BY device_id ORDER BY device_id;
