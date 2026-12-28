-- T1: alerts for 328 showing confidence/quality_source
SELECT a.id, a.type, a.status, a.confidence, a.quality_source,
       a.fence_id, a.livestock_id,
       a.created_at AT TIME ZONE 'UTC' AS created_utc,
       a.created_at AT TIME ZONE 'UTC' AT TIME ZONE 'Asia/Shanghai' AS created_bjt
FROM alerts a
WHERE a.livestock_id IN (SELECT id FROM livestock WHERE livestock_code='胡-fba38')
ORDER BY a.id DESC LIMIT 10;
