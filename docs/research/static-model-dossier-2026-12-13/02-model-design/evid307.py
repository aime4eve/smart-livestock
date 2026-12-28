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
fr=[]; rows=[]
for r in csv.DictReader(open('/tmp/fba16_fmt.tsv'), delimiter='\t'):
    t=parse_t(r['recorded_at']); a=float(r['latitude']); b=float(r['longitude'])
    if abs(a)>90 or abs(b)>180: continue
    if fr and hav(fr[-1][1],fr[-1][2],a,b)>100000: continue
    fr.append((t,a,b))
    m=float(r['accel_magnitude_g']) if r['accel_magnitude_g'] else None
    st=int(r['step_number']) if r['step_number'] else 0
    rows.append((t,m,st,r['activity_class']))
byday=defaultdict(list); aday=defaultdict(list)
for t,a,b in fr: byday[t.date()].append((t,a,b))
for t,m,st,ac in rows: aday[t.date()].append((m,st,ac))
for d in sorted(byday):
    pts=byday[d]
    c=(statistics.median([p[1] for p in pts]), statistics.median([p[2] for p in pts]))
    rad=sorted(hav(c[0],c[1],p[1],p[2]) for p in pts)
    span=max(hav(c[0],c[1],p[1],p[2]) for p in pts)
    am=[m for m,s,_ in aday[d] if m is not None]
    stv=[s for m,s,_ in aday[d]]
    acv=[a for _,_,a in aday[d]]
    rest=100.0*sum(1 for a in acv if a=='rest')/len(acv) if acv else float('nan')
    print('%s n=%4d span=%6.1fm radP50=%5.1f radP95=%5.1f accMed=%s accMax=%s stepSum=%s rest%%=%5.1f'%(
        d,len(pts),span,rad[len(rad)//2],rad[int(len(rad)*0.95)],
        ('%.3f'%statistics.median(am)) if am else 'NA', ('%.2f'%max(am)) if am else 'NA',
        sum(stv) if stv else 'NA', rest))
# accel distribution + step nonzero + bad coords check
am=[m for t,m,s,a in rows if m is not None]
bad=sum(1 for t,a,b in fr if abs(a-28.2465)>0.05 or abs(b-112.8512)>0.05)
print('acc n=%d med=%.3f P95=%.2f max=%.2f; frames step>0: %d; frames >~5km off site: %d'%(
  len(am), statistics.median(am), sorted(am)[int(len(am)*0.95)], max(am), sum(1 for _,m,s,_ in rows if s>0), bad))
