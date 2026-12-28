import subprocess, math, sys, statistics
from datetime import datetime, timezone
from collections import defaultdict

def sql(q):
    cmd = 'docker exec -i smart-livestock-server-postgres-1 sh -c "psql -U \$POSTGRES_USER -d \$POSTGRES_DB -At"'
    out = subprocess.run(["ssh", "agentic@172.22.1.123", cmd], input=q, capture_output=True, text=True)
    if out.returncode != 0:
        print(out.stderr); sys.exit(1)
    return [l.split('~') for l in out.stdout.strip().splitlines()]

q = """
SELECT device_id || '~' || to_char(report_time AT TIME ZONE 'UTC','YYYY-MM-DD"T"HH24:MI:SS.MS') || '~' ||
       latitude || '~' || longitude || '~' || COALESCE(step_number::text,'') || '~' ||
       to_char(report_time AT TIME ZONE 'UTC','YYYY-MM-DD"T"HH24:MI:SS') || '~' || motion_intensity
FROM device_telemetry_logs
WHERE device_id IN (328,355) AND report_time >= (now() AT TIME ZONE 'UTC') - interval '30 days'
  AND motion_intensity <= 0.15 AND latitude IS NOT NULL AND longitude IS NOT NULL
ORDER BY device_id, report_time;
"""
rows = sql(q)

def hav(a1, o1, a2, o2):
    r = 6371000.0
    p1, p2 = math.radians(a1), math.radians(a2)
    dp, dl = p2 - p1, math.radians(o2 - o1)
    x = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * r * math.asin(math.sqrt(x))

eff = {328: datetime.fromisoformat('2026-12-23T01:26:23.511+00:00'),
       355: datetime.fromisoformat('2026-12-20T13:16:39.862+00:00')}
buckets = defaultdict(list)
for r in rows:
    dev = int(r[0]); ts = datetime.fromisoformat(r[1] + '+00:00')
    lat = float(r[2]); lng = float(r[3]); step = r[4] or None
    buckets[(dev, int(ts.timestamp()) // 7200)].append((ts, lat, lng, step))

for (dev, b), fr in sorted(buckets.items()):
    if len(fr) < 5:
        continue
    steps = {x[3] for x in fr if x[3] is not None}
    lats = [x[1] for x in fr]; lngs = [x[2] for x in fr]
    clat = statistics.median(lats); clng = statistics.median(lngs)
    ds = sorted(hav(x[1], x[2], clat, clng) for x in fr)
    p90 = ds[min(len(ds) - 1, int(0.9 * len(ds)))]
    start = datetime.fromtimestamp(b * 7200, tz=timezone.utc)
    seg = 'before' if start < eff[dev] else 'after'
    print(dev, seg, start.isoformat(), 'frames', len(fr), 'distinct_steps', len(steps),
          'stepUnchanged', len(steps) <= 1, 'p90', round(p90, 1))
