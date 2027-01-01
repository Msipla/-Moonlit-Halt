"""Pair completed client ticks with following world render starts, independent of server sample indices."""
import gzip,sys
from itertools import groupby

def run(path):
    with (gzip.open if path.endswith('.gz') else open)(path,'rt') as f:
        seq=[s.split() for s in f if s.strip()]
    print(path)
    prefixed=seq[0][1]=='Server'
    if prefixed:seq=[r[2:] for r in seq if len(r)>2 and r[1] in ('Server','Render')]
    origin,=[r for r in seq if r[0]=='start' and int(r[1])==(6470 if prefixed else 10600)]
    start=int(origin[2])
    ms=lambda t:round((t-start)/1e6,3)
    ticks={int(r[1]):(float(r[3].strip(',')),r[5]=='true',float(r[6])) for r in seq if r[0]=='arrival'}
    assert list(ticks)==list(range(1,106))
    expect=69.9292080908187 if prefixed else 69.92000053686606
    assert all(abs(v[0])<1024 for v in ticks.values())
    frames=[(int(r[1]),int(r[2])) for r in seq if r[0]=='frame']
    assert frames and frames[0][0]<=105<frames[-1][0]
    assert all(t<=u and a<b for (t,a),(u,b) in zip(frames,frames[1:]))
    visible=[(t,a,frames[i+1][1]-a) for i,(t,a) in enumerate(frames) if t<=105]
    def miss(t):
        return abs(ticks[t][0]-expect)>.1
    def streak(k):
        return next((i for i in range(1,107-k) if all(ticks[t][1] and not miss(t) for t in range(i,i+k))),None)
    print('first five grounded near berth start',streak(5),'initial ground, dy',*ticks[1][1:])
    print('render starts after samples 1..105',len(visible),'distinct ticks',len({t for t,a,dt in visible}))
    print('samples >0.1',sum(map(miss,ticks)),'associated render starts',sum(miss(t) for t,a,dt in visible))
    print('associated frame intervals ms',round(sum(dt for t,a,dt in visible if miss(t))/1e6,3))
    for bad,items in groupby(visible,key=lambda r:miss(r[0])):
        if not bad:continue
        part=list(items)
        lo,hi=part[0],part[-1]
        print('render run after ticks',lo[0],hi[0],'starts',len(part),'ms from first START',ms(lo[1]),ms(hi[1]+hi[2]),
              'lowest tick Y',round(min(ticks[t][0] for t,a,dt in part),6))
    for r in seq:
        if r[0]=='notice' and int(r[1])<=105:print(' '.join(r))

for path in sys.argv[1:]:run(path)
