"""C replay of A's precise return. Run after stopping the client."""
from pathlib import Path
from itertools import groupby
from math import dist
import sys, gzip, json
here=Path(__file__).resolve().parent

def inspect(n):
    source=json.loads((here/'before.json').read_text())
    end=json.loads((here/f'after{n}.json').read_text())
    # The idle carousel saves its latest game clock on each chunk write.
    ticks=[s["wheel"].pop("Clock") for s in [source,end]]
    assert ticks[0]<=ticks[1]<=end["time"]
    print("wheel clocks",ticks)
    for key in ['player','stove','out','wheel','return','panel','store','plate','feed','drop','dispenser','crop']:
        assert end[key]==source[key],key
    assert source['bridge']['Length']==2 and end['bridge'] is None
    with gzip.open(here/f't{n}.txt.gz','rt',encoding='utf8') as f:
        data=[s.split()[2:] for s in f if s.strip()]
    def rows(tag):return [s[1:] for s in data if s[0]==tag]
    assert not rows('FAIL'),rows('FAIL')
    assert len(rows('RMB'))==len(rows('trade'))==2
    assert [r[1] for r in rows('arrive')]==['lip','ashore','awning','turn','tread','return']
    a=rows('cross')
    items=rows('stock')
    assert len(a)==len(items)>0
    for i,(step,inv) in enumerate(zip(a,items)):
        assert int(step[0])==int(a[0][0])+i and step[0]==inv[0]
        assert step[6]=='false' and step[8]=='20.0'
        assert step[12:]==['1','1'] and inv[4:8]==['1','金梭','1','2']
        assert int(step[11])+int(inv[2])==1 and int(inv[1])+int(inv[3])==1
    assert [v for v,g in groupby(r[1] for r in items)]==['1','0','1']
    assert a[-1][7:11]==['true','20.0','0','false']
    assert not any(r[-1]!='false' or r[-3]!='false' for r in rows('foot'))
    print("client not grounded",[(r[0],r[2]) for r in rows("foot") if r[-4]=="false"])
    points=[list(map(float,r[2:5])) for r in a]
    print(n,'server',len(a),'range',a[0][0],a[-1][0],'client',len(rows('foot')))
    print('X max',max(x for x,y,z in points),'Y bounds',min(y for x,y,z in points),max(y for x,y,z in points))
    print('distance',sum(dist(a,b) for a,b in zip(points,points[1:])))
    print('not grounded',[(step[0],step[2:5]) for step in a if step[5]=='false'][:12])
    for tag,lo,hi in [('start',int(a[0][0]),int(a[-1][0])),('frame',164,int(a[-1][1]))]:
        times=[(int(i),int(t)) for i,t in rows(tag) if lo<=int(i)<=hi]
        d=[((u-t)/1e6,i,j) for (i,t),(j,u) in zip(times,times[1:])]
        print(tag,len(d),'max ms and bounds',max(d),'over 250',[v for v in d if v[0]>250])
    for series,index in ((items,1),(a,7),(a,9)):
        print([(v,next(g)[0]) for v,g in groupby(series,key=lambda r:r[index])])

if __name__=='__main__':
    for n in sys.argv[1:] or ['58']:inspect(n)
