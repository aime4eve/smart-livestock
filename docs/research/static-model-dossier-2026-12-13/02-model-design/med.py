import csv, math
from datetime import datetime
def hav(a,b,c,d):
    R=6371000.0; p1,p2=math.radians(a),math.radians(c); dp=p2-p1; dl=math.radians(d-b)
    h=math.sin(dp/2)**2+math.cos(p1)*math.cos(p2)*math.sin(dl/2)**2
    return 2*R*math.asin(math.sqrt(h))
rows={}
for line in open('/tmp/hm.tsv'):
    p=line.rstrip().split('|')
    if len(p)<5 or p[0]=='device_id': continue
    rows.setdefault(int(p[0]),[]).append((datetime.fromisoformat(p[1].replace('+00','+00:00')),int(p[2]),float(p[3]),float(p[4])))
for dev,rs in rows.items():
    rs.sort()
    ds=[hav(rs[i-1][2],rs[i-1][3],rs[i][2],rs[i][3]) for i in range(1,len(rs))]
    ds.sort()
    print(dev,'hours',len(rs),'hourly-median shift m: P50 %.1f P90 %.1f P95 %.1f max %.1f'%(ds[len(ds)//2],ds[int(len(ds)*0.9)],ds[int(len(ds)*0.95)],ds[-1]))
    # daily spread of hourly medians
    byday={}
    for t,n,a,b in rs: byday.setdefault(t.date(),[]).append((a,b))
    for d,pts in sorted(byday.items()):
        c=(sum(p[0] for p in pts)/len(pts), sum(p[1] for p in pts)/len(pts))
        mx=max(hav(c[0],c[1],p[0],p[1]) for p in pts)
        print('   ',d,'hours',len(pts),'max hourly-median offset from daily center %.0f m'%mx)