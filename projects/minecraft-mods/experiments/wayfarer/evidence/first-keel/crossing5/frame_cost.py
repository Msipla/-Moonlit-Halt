"""Render-to-render thread CPU and overlapping singleplayer server tick work, same process only."""
import csv, math, sys, gzip
from pathlib import Path
def samples(name):
    data=list(csv.DictReader(gzip.open(name,"rt") if name.endswith(".gz") else Path(name).open()))
    frames=[]; ticks=[]; start=None
    for r in data:
        p=(int(r['wall_ns']),int(r['cpu_ns']))
        assert p[1]>=0, 'thread CPU clock unavailable'
        if r['event']=='render': frames.append(p)
        if r['event']=='start':
            assert start is None
            start=p
        if r['event']=='end' and start is not None:
            ticks.append((start,p))
            start=None
    spans=list(zip(frames,frames[1:]))
    for key,pairs in [('frames',spans),('ticks',ticks)]:
        ns=sorted((b-a)/1e6 for (a,c),(b,d) in pairs)
        assert ns and ns[0]>0 and all(d>=c for (a,c),(b,d) in pairs)
        print(key,len(pairs),'p50 p95 p99 max',*[round(ns[math.ceil(q*len(ns))-1],3) for q in (.5,.95,.99,1)],'>250',sum(n>250 for n in ns))
    for idx,((a,c),(b,d)) in enumerate(spans):
        if b-a<=250000000:continue
        active=[(min(b,y)-max(a,x))/1e6 for (x,_),(y,_) in ticks if x<b and a<y]
        print('frame',idx,'wall_ms',round((b-a)/1e6,2),'cpu_ms',round((d-c)/1e6,2),
              'tick overlaps',len(active),'total_ms',round(sum(active),2),'peak_ms',round(max(active,default=0),2))
for path in sys.argv[1:]: samples(path)
