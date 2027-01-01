"""Recompute same-package approach, food and walking checks. Keep all failures in the trace."""
import math, gzip, sys
from itertools import groupby


def changes(data, i):
    return [(val, int(next(g)[0])) for val,g in groupby(data, key=lambda r:r[i])]


def clock(name,series):
    ns=[int(r[2]) for r in series]
    gaps=[(b-a)/1e6 for a,b in zip(ns,ns[1:])]
    if not gaps:
        return
    assert min(gaps)>0
    ranked=sorted(gaps)
    print(name, len(gaps), 'median/p95/p99/max ms',
          *[round(ranked[math.ceil(len(gaps)*p)-1],3) for p in (.5,.95,.99,1)],
          'over250', sum(t>250 for t in gaps), 'at step/tick',series[gaps.index(max(gaps))][1])


def run(path):
    with (gzip.open(path,'rt') if path.endswith('.gz') else open(path)) as f:
        events=[s.split() for s in f if s.strip()]
    print('trace',path)
    for tag in ('frame','start'):
        clock(tag,[e for e in events if e[0]==tag])
    for tag in ('entry','arrival'):
        points=[float(e[3].strip(',')) for e in events if e[0]==tag]
        if points:
            print(tag,len(points),'y range',min(points),max(points))
    errors=[e for e in events if e[0]=='FAIL']
    print('probe failures',errors[:4])
    arrivals=[e[2] for e in events if e[0]=='arrive']
    print('arrivals',arrivals)
    for kind in ('sea','cross'):
        rows=[e[1:] for e in events if e[0]==kind]
        if not rows:
            continue
        assert all(int(b[0])==int(a[0])+1 for a,b in zip(rows,rows[1:]))
        print(kind,len(rows),'ticks',rows[0][0],rows[-1][0])
        if kind=='sea':
            stops=[]
            for advance,part in groupby(rows,key=lambda r:r[11]=='true'):
                part=list(part)
                if not advance:
                    stops.append(tuple(float(part[-1][i]) for i in (2,4)))
            print('stops',stops)
            print('bridge',changes(rows,13),'salmon in inventory',changes(rows,16))
            xyz=[tuple(map(float,r[2:5])) for r in rows]
            print('3d path',sum(math.dist(a,b) for a,b in zip(xyz,xyz[1:])))
            if len(stops)==3:
                print('berth XZ error',math.dist(stops[0],stops[-1]))
            if not errors:
                assert len(stops)==3 and math.dist(stops[0],stops[-1])<.1
                assert len(arrivals)==22 and arrivals[-1]=='landing'
                assert all(r[9:11]==['true','20.0'] and r[15]=='1' and int(r[16])+int(r[17])==2 for r in rows)
                assert [item[0] for item in changes(rows,16)]==['1','2','1']
                assert all(r[11]=='true' for r in rows if r[16]=='2')
                assert [item[0] for item in changes(rows,13)]==['0','1','2']
                assert rows[-1][12:15]==['true','2','false']
        else:
            print('bridge',changes(rows,9),'aboard',changes(rows,7),'water',changes(rows,6))
            print('ground',changes(rows,5)[:12])
            if not errors:
                assert arrivals==['lip','ashore','awning','turn','tread','return']
                assert all(r[6]=='false' and r[8]=='20.0' and r[11:14]==['1','1','1'] for r in rows)
                assert [item[0] for item in changes(rows,9)]==['2','1','0']
                assert any(float(r[2])>14 and r[5]=='true' and r[7]=='false' for r in rows)
                assert rows[-1][7:11]==['true','20.0','0','false']
        assert not errors
        return
    raise AssertionError('no trajectory')


if __name__=='__main__':
    for file in sys.argv[1:]:
        run(file)
