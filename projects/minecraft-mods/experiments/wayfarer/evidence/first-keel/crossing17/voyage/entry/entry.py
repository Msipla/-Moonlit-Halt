"""Partition the integrated server into measured work and intervals between callbacks."""
from collections import Counter
from pathlib import Path
from math import ceil
import gzip,sys


def records(name):
    with (gzip.open(name,'rt') if name.endswith('.gz') else open(name)) as f:
        return [r.split() for r in f if r.strip()]


def stats(name,rows):
    t=sorted(r[2] for r in rows)
    print(name,len(t),'median/p95/p99/max ms',
          *[round(t[ceil(len(t)*p)-1],3) for p in (.5,.95,.99,1)],'over250',sum(v>250 for v in t))


def report(times,stacks):
    cuts=records(times)
    sam=records(stacks)
    assert len(cuts)==360 and sam
    sample_cost=sorted((int(s[1])-int(s[0]))/1e6 for s in sam)
    print('samples',len(sam),'time for thread query p50/p95/max ms',
          *[round(sample_cost[ceil(len(sam)*p)-1],3) for p in (.5,.95,1)])
    totals=[]
    for i in range(0,len(cuts)-2,2):
        a,b,c=cuts[i:i+3]
        assert (a[0],b[0],c[0])==('start','end','start')
        assert int(a[1])+1==int(b[1])==int(c[1])
        t,u,v=[int(s[2]) for s in [a,b,c]]
        x,y,z=[int(s[3]) for s in [a,b,c]]
        assert t<u<v and 0<=x<=y<=z
        totals.append((int(a[1]),t,(v-t)/1e6,(u-t)/1e6,(v-u)/1e6,(y-x)/1e6,(z-y)/1e6))
        if v-t<150000000:continue
        print('interval',*[(round(n,3) if isinstance(n,float) else n) for n in totals[-1]])
        for name,start,end in [('inside',t,u),('outside',u,v)]:
            bucket=[s for s in sam if start<=int(s[0])<end]
            counts=Counter(s[2] for s in bucket)
            print(name,len(bucket),dict(counts))
            signatures=Counter(tuple(s[3:11]) for s in bucket)
            for sig,count in signatures.most_common(3):
                print(count,' > '.join(sig))
    for label,col in [('START gap',2),('inside callbacks',3),('between ticks',4)]:
        stats(label,[(v[0],v[1],v[col]) for v in totals])


if __name__=='__main__':
    report(*sys.argv[1:])
