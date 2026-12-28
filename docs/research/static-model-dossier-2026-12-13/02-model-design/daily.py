import csv, math, statistics
from datetime import datetime, timedelta
from collections import defaultdict
def parse_t(s):
    s=s.replace('+00:00','').replace('+00','')
    if '.' in s:
        b,f=s.split('.'); s=b+'.'+f.ljust(6,'0')[:6]
    return datetime.fromisoformat(s)
def hav(a,b,c,d):
    R=6371000.0; p1,p2=math.radians(a),math.radians(c); dp=p2-p1; dl=math.radians(d-b)
    h=math.sin(dp/2)**2+math.cos(p1)*math.cos(p2)*math.sin(dl/2)**2
    return 2*R*math.asin(math.sqrt(h))
rows=defaultdict(list)
for r in csv.DictReader(open('/tmp/frames2.tsv'), delimiter='\t'):
    rows[int(r['device_id'])].append(r)
for dev in (90,454):
    fr=[]; acc=[]
    for r in rows[dev]:
        t=parse_t(r['recorded_at']); a=float(r['latitude']); b=float(r['longitude'])
        if abs(a)>90 or abs(b)>180: continue
        if fr and hav(fr[-1][1],fr[-1][2],a,b)>100000: continue
        fr.append((t,a,b))
        acc.append((t, (float(r['accel_magnitude_g']) if r['accel_magnitude_g'] else None), (int(r['step_number']) if r['step_number'] else None)))
    byday=defaultdict(list); aday=defaultdict(list)
    for t,a,b in fr: byday[t.date()].append((t,a,b))
    for t,m,s in acc: aday[t.date()].append((m,s))
    print('=== DEV',dev)
    for d in sorted(byday):
        pts=byday[d]
        c=(statistics.median([p[1] for p in pts]), statistics.median([p[2] for p in pts]))
        rad=sorted(hav(c[0],c[1],p[1],p[2]) for p in pts)
        am=[m for m,s in aday[d] if m is not None]
        st=[s for m,s in aday[d] if s is not None]
        rest=100.0*sum(1 for m in am if m<=1.86)/len(am) if am else float('nan')
        print('%s n=%4d span=%5.0fm radP95=%5.1f rest%%=%5.1f accMax=%s stepSum=%s stepMax=%s'%(
            d, len(pts), max(hav(c[0],c[1],p[1],p[2]) for p in pts), rad[int(len(rad)*0.95)] if rad else 0,
            rest, ('%.2f'%max(am)) if am else 'NA', (sum(st) if st else 'NA'), (max(st) if st else 'NA')))
