-- Workbench reconciliation (afternoon)
-- 1) resolved-today rows (start of Beijing day = 2026-12-27 16:00 UTC)
SELECT a.id, a.type, a.status, a.livestock_id, l.livestock_code, a.resolved_at, a.handled_by
FROM alerts a LEFT JOIN livestock l ON l.id=a.livestock_id
WHERE a.resolved_at >= '2026-12-27 16:00:00'
  AND a.status IN ('DISMISSED','AUTO_RESOLVED','ARCHIVED')
ORDER BY a.resolved_at;
