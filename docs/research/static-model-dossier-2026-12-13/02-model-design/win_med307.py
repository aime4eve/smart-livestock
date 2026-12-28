import csv, math, statistics
from datetime import datetime, timedelta
def parse_t(s):
    s=s.replace('+00:00','').replace('+00','')
    if '.' in s:
        base,frac=s.split('.'); s=base+'.'+frac.ljust(6,'0')[:6]
    return datetime.fromisoformat(s)
def hav(a,b,c,d):
    R=6371000.0; p1,p2=math.radians(a),math.radians(c); dp=p2-p1; dl=math.radians(d-b)
    h=math.sin(dp/2)**2+math.cos(p1)*math.cos(p2)*math.sin(dl/2)**2
    return 2*R*math.asin(math.sqrt(h))
rows={}
for r in csv.DictReader(open('/tmp/fba16_fmt.tsv'), delimiter='\t'):
    dev=int(r['device_id']); rows.setdefault(dev,[]).append(r)
for dev,rs in rows.items():
    fr=[]
    for r in rs:
        fr.append((parse_t(r['recorded_at']), float(r['latitude']), float(r['longitude'])))
    fr.sort()
    # drop teleports >100km from previous valid
    v=[]
    for t,a,b in fr:
        if abs(a)>90 or abs(b)>180 or (a==0 and b==0): continue
        if v and hav(v[-1][1],v[-1][2],a,b)>100000: continue
        v.append((t,a,b))
    print(f'=== {dev} frames {len(v)}')
    flags=[]
    for i,(t,a,b) in enumerate(v):
        short=[x for x in v if timedelta(hours=-2) <= (x[0]-t) <= timedelta(0)]
        longw=[x for x in v if timedelta(hours=-26) <= (x[0]-t) <= timedelta(hours=-2)]
        if len(short)<3 or len(longw)<3: continue
        ms=(statistics.median([x[1] for x in short]), statistics.median([x[2] for x in short]))
        ml=(statistics.median([x[1] for x in longw]), statistics.median([x[2] for x in longw]))
        d=hav(ms[0],ms[1],ml[0],ml[1])
        flags.append((t,d))
    if not flags: continue
    ds=sorted(d for _,d in flags)
    print('  2h-median vs 24h-median: P50 %.1f P90 %.1f P95 %.1f max %.1f'%(statistics.median(ds),ds[int(len(ds)*0.9)],ds[int(len(ds)*0.95)],ds[-1]))
    # intervals with d>40m
    ints=[]; start=None; prev=None
    for t,d in flags:
        if d>40:
            if start is None: start=t
            prev=t
        else:
            if start is not None: ints.append((start,prev)); start=None
    if start is not None: ints.append((start,prev))
    big=[(a,b) for a,b in ints if (b-a)>=timedelta(minutes=20)]
    print('  intervals with window-median shift >40m (>=20min):',len(big))
    for a,b in big[:12]: print('   ',a.strftime('%m-%d %H:%M'),'..',b.strftime('%m-%d %H:%M'))