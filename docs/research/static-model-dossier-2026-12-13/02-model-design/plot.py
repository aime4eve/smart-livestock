import csv, math, statistics, colorsys
from datetime import datetime
from PIL import Image, ImageDraw
def parse_t(s):
    s=s.replace('+00:00','').replace('+00','')
    if '.' in s:
        b,f=s.split('.'); s=b+'.'+f.ljust(6,'0')[:6]
    return datetime.fromisoformat(s)
def hav(a,b,c,d):
    R=6371000.0; p1,p2=math.radians(a),math.radians(c); dp=p2-p1; dl=math.radians(d-b)
    h=math.sin(dp/2)**2+math.cos(p1)*math.cos(p2)*math.sin(dl/2)**2
    return 2*R*math.asin(math.sqrt(h))
rows={}
for r in csv.DictReader(open('/tmp/frames2.tsv'), delimiter='\t'): rows.setdefault(int(r['device_id']),[]).append(r)
for dev in (90,454):
    fr=[]
    for r in rows[dev]:
        t=parse_t(r['recorded_at']); a=float(r['latitude']); b=float(r['longitude'])
        if abs(a)>90 or abs(b)>180: continue
        if fr and hav(fr[-1][1],fr[-1][2],a,b)>100000: continue
        fr.append((t,a,b))
    lat0=statistics.median([x[1] for x in fr]); lon0=statistics.median([x[2] for x in fr])
    def xy(a,b): return ((b-lon0)*111320*math.cos(math.radians(lat0)), (a-lat0)*110540)
    pts=[(t,)+xy(a,b) for t,a,b in fr]
    xs=[p[1] for p in pts]; ys=[p[2] for p in pts]
    days=sorted(set(p[0].date() for p in pts))
    W,H=1400,1000; pad=70
    xmin,xmax=min(xs),max(xs); ymin,ymax=min(ys),max(ys)
    def px(x): return pad+(x-xmin)/(xmax-xmin+1e-9)*(W-2*pad)
    def py(y): return H-pad-(y-ymin)/(ymax-ymin+1e-9)*(H-2*pad)
    img=Image.new('RGB',(W,H),'white'); d=ImageDraw.Draw(img)
    d.rectangle([pad,pad,W-pad,H-pad],outline='black')
    cols={}
    for i,day in enumerate(days):
        h=(i/max(1,len(days)))*0.85; cols[day]=tuple(int(c*255) for c in colorsys.hsv_to_rgb(h,0.85,0.85))
    for t,x,y in pts:
        d.ellipse([px(x)-3,py(y)-3,px(x)+3,py(y)+3], fill=cols[t.date()])
    for i,day in enumerate(days):
        d.rectangle([pad+10,pad+10+i*18,pad+22,pad+20+i*18], fill=cols[day])
        d.text((pad+28,pad+9+i*18), str(day), fill='black')
    d.text((pad,pad-40), f'DEV {dev}  n={len(pts)}  x:{xmin:.0f}..{xmax:.0f}m  y:{ymin:.0f}..{ymax:.0f}m', fill='black')
    # axes ticks every 50m
    step=50
    x=int(math.floor(xmin/step)*step)
    while x<=xmax:
        d.line([px(x),H-pad,px(x),H-pad+5], fill='black'); d.text((px(x)-10,H-pad+8), str(x), fill='black'); x+=step*2
    y=int(math.floor(ymin/step)*step)
    while y<=ymax:
        d.line([pad-5,py(y),pad,py(y)], fill='black'); d.text((pad-40,py(y)-5), str(y), fill='black'); y+=step*2
    img.save(f'/tmp/scatter_{dev}.png')
    print(dev,'saved',len(pts),'x',round(xmin),round(xmax),'y',round(ymin),round(ymax))
