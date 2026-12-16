-- Issue #126: platform device-alert archive/aging states.
-- Two new alerts.status values: NEEDS_ON_SITE (device silent >=
-- needs-attention threshold, platform ops to-do) and ARCHIVED (pure
-- history). resolved_type VARCHAR(20) is reused for the aging reason
-- ('OFFLINE_AGING' = 13 chars), resolved_at doubles as the archive time —
-- no new columns. Farm-side caliber is unchanged: summaries and the farm
-- alert list keep treating only ACTIVE/DISMISSED/AUTO_RESOLVED.

ALTER TABLE alerts DROP CONSTRAINT IF EXISTS chk_alerts_status;
ALTER TABLE alerts ADD CONSTRAINT chk_alerts_status
    CHECK (status IN ('ACTIVE', 'DISMISSED', 'AUTO_RESOLVED',
                      'NEEDS_ON_SITE', 'ARCHIVED'));
