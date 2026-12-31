"""Classify render gaps by same-session clock. Never infer the source of a stall from overlap alone."""
import csv,gzip,math,sys
from pathlib import Path

def rows(path):
    with gzip.open(path,'rt') as f: return list(csv.DictReader(f))

def time_ns(r):
    return int(r['elapsed_ns'])

def inspect(folder):
    f=Path(folder)
    client=rows(f/'client.csv.gz')
    frames=[r for r in client if r['event']=='render']
    server=rows(f/'server.csv.gz')
    ticks=[]
    for r in server:
        if r['event']=='server_start': start=time_ns(r)
        elif r['event']=='server_end': ticks.append((start,time_ns(r)))
    assert all(a<=b<=c for (a,b),(c,d) in zip(ticks,ticks[1:]))
    gaps=[(time_ns(y)-time_ns(x))/1e6 for x,y in zip(frames,frames[1:])]
    assert min(gaps)>0
    def report(desc,ns):
        a=sorted(ns)
        print(desc,len(a),'p50/95/99/max',*[round(a[math.ceil(q*len(a))-1],3) for q in (.5,.95,.99,1)],'>250',sum(x>250 for x in a))
    print(f.name)
    report('render',gaps)
    report('tick',[(b-a)/1e6 for a,b in ticks])
    for x,y,gap in zip(frames,frames[1:],gaps):
        if gap<=250:continue
        a,b=time_ns(x),time_ns(y)
        work=[max(0,min(d,b)-max(c,a))/1e6 for c,d in ticks if a<d and c<b]
        print('gap',round(gap,2),'ms, client steps',x['step'],y['step'],'world',x['world'],y['world'],
              'server overlap / max ms',len(work),round(sum(work),2),round(max(work,default=0),2))
for folder in sys.argv[1:]: inspect(folder)
