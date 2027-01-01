from pathlib import Path
from itertools import groupby
from math import dist, ceil
import re, sys, gzip
base=Path(__file__).resolve().parent

def events(n):
    with gzip.open(base/f't{n}.txt.gz','rt',encoding='utf8') as f:
        return [s.split()[2:] for s in f if s.strip()]

def clock(name,series):
    delta=[(int(b[2])-int(a[2]))/1e6 for a,b in zip(series,series[1:])]
    if not delta: return
    assert min(delta)>0
    rank=sorted(delta)
    v=[rank[ceil(len(rank)*p)-1] for p in (.5,.95,.99,1)]
    print(name, len(delta), 'median/p95/p99/max ms', *(round(t,3) for t in v),
          'over250', sum(t>250 for t in delta), 'at',series[delta.index(v[-1])][1])

def series(data,i):
    return [(val, int(next(g)[1])) for val,g in groupby(data,key=lambda r:r[i])]

def report(n):
    items=events(n)
    for tag in ('frame','start'):
        clock(tag,[e for e in items if e[0]==tag])
    data=[e[1:] for e in items if e[0]=='sea']
    errors=[e for e in items if e[0]=='FAIL']
    print('T',n,len(data),'samples',len(errors),'checks failed',errors[:3])
    if not data:return
    print('begin',data[0],'end',data[-1])
    for i in [9,10,11,12,13,15,16,17]:
        print(i,series(data,i)[:14])
    for i in [2,3,4,5,6,7,8,19]:
        col=[float(r[i]) for r in data]
        print(i, round(min(col),5), round(max(col),5))
    for i in (2,6,18):
        xyz=[tuple(map(float,r[i:i+3])) for r in data]
        steps=[dist(a,b) for a,b in zip(xyz,xyz[1:])]
        print('path',i,round(sum(steps),3),'peak',round(max(steps),5),'at',data[steps.index(max(steps))][1])
    return data
if __name__=='__main__':
    for n in sys.argv[1:]:
        report(n)
