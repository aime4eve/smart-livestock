\echo === 农场清单+牲畜数
SELECT f.id, f.name, f.alert_mode, (SELECT count(*) FROM livestock l WHERE l.farm_id=f.id AND l.deleted_at IS NULL) AS heads
FROM farms f WHERE f.deleted_at IS NULL ORDER BY f.id;
\echo === farm1 牲畜总数核对
SELECT count(*) FROM livestock WHERE farm_id=1 AND deleted_at IS NULL;
\echo === 02:55 时点离线设备（last_online 超30分钟）
SELECT id, dev_eui, status, last_online_at FROM devices
WHERE deleted_at IS NULL AND dev_eui IS NOT NULL
  AND last_online_at < now() - interval '30 minutes' AND last_online_at > now() - interval '2 days'
ORDER BY last_online_at DESC;
