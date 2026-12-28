SELECT i.device_id, d.dev_eui, i.livestock_id, i.removed_at, d.device_type, i.installed_at
FROM installations i JOIN devices d ON d.id=i.device_id
WHERE i.device_id IN (328,355) ORDER BY i.device_id, i.installed_at;
