"""Partition slow world start intervals into world render, client ticks, and the remainder.
Count only samples collected wholly inside one measured section.
"""
from collections import Counter
from math import ceil
import gzip,sys


def read(path):
    with (gzip.open if path.endswith('.gz') else open)(path,'rt') as f:
        return [l.split() for l in f if l.strip()]


def stats(label,data):
    data=sorted(data)
    assert data
    print(label,len(data),'p50/p95/p99/max ms',*[round(data[ceil(p*len(data))-1]/1e6,3) for p in (.5,.95,.99,1)],
          'over250',sum(t>250000000 for t in data))


def sections(rows):
    starts=[i for i,r in enumerate(rows) if r[0]=='world']
    assert len(starts)==210
    for idx,(i,j) in enumerate(zip(starts,starts[1:]),1):
        group=rows[i:j+1]
        assert group[0][1]==idx and group[1][0]=='end' and group[1][1]==idx
        assert [r[0] for r in group[2:-1]]==['tick','tock']*((len(group)-3)//2)
        parts=[]
        for a,b in zip(group,group[1:]):
            assert a[2]<b[2] and 0<=a[3]<=b[3]
            phase=a[0] if a[0] in ('world','tick') else 'other'
            parts.append((phase,a[2],b[2],b[3]-a[3]))
        yield idx,group[-1][2]-group[0][2],parts


def main(trace,stacks):
    rows=[(r[0],*map(int,r[1:])) for r in read(trace)]
    samples=[(int(r[0]),int(r[1]),r[2],r[3:]) for r in read(stacks)]
    stats('sampling cost',[b-a for a,b,_,_ in samples])
    spans=list(sections(rows))
    stats('world start intervals',[dt for n,dt,parts in spans])
    phases=['world','tick','other']
    for phase in phases:
        stats(phase,[sum(b-a for k,a,b,cpu in parts if k==phase) for n,dt,parts in spans])
    for n,dt,parts in sorted(spans,key=lambda r:-r[1]):
        if dt<100000000:continue
        print('world frame',n,'start interval ms',round(dt/1e6,3))
        for phase in phases:
            sub=[(a,b,cpu) for k,a,b,cpu in parts if k==phase]
            if not sub:continue
            inside=[(state,stack) for t,u,state,stack in samples if any(a<=t<=u<b for a,b,cpu in sub)]
            print(phase,len(sub),'wall, thread CPU ms',round(sum(b-a for a,b,c in sub)/1e6,3),
                  round(sum(c for a,b,c in sub)/1e6,3),'samples',len(inside),dict(Counter(state for state,_ in inside)))
            for order,count in Counter(tuple(stack[:7]) for _,stack in inside).most_common(2):
                print(count,' > '.join(order))
            paths=Counter(next((fn for fn in stack if fn.startswith('dev.mispla.wayfarer.')),'other') for _,stack in inside)
            print('closest mod method',dict(paths))


if __name__=='__main__':main(*sys.argv[1:])
