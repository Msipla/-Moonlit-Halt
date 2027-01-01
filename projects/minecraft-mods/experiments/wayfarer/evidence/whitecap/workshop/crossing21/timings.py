import sys,gzip
from pathlib import Path
from math import ceil
for arg in sys.argv[1:]:
    with gzip.open(arg,'rt',encoding='utf-8') as f:
        events = [s.split()[2:] for s in f if s.strip()]
    start = next((int(t[1]) for t in events if t[0] in ('trim','sea','way')),None)
    print(Path(arg).name)
    for key, limit in [('frame',164), ('start',start)]:
        if limit is None:continue
        ticks=[(int(e[1]),int(e[2])) for e in events if e[0]==key]
        for name,x in [('load',[p for p in ticks if p[0]<limit]),('walk',[p for p in ticks if p[0]>=limit])]:
            a=sorted((round((v-u)/1e6,3),i,j) for (i,u),(j,v) in zip(x,x[1:]))
            if a: print(key,name,len(a),'p95',a[ceil(.95*len(a))-1][0],'max',a[-1],'gt250',sum(t>250 for t,i,j in a))
