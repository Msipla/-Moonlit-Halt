from itertools import groupby
from pathlib import Path
import gzip,sys,json
base=Path(__file__).resolve().parent
def rows(n):
    with gzip.open(base/f't{n}.txt.gz','rt',encoding='utf8') as f:
        return [s.split()[2:] for s in f if s.strip()]
def menu(n):
    data=rows(n)
    bad=[e for e in data if e[0]=='FAIL']
    assert len(bad)==(8 if n=='59' else 0),bad
    assert all(e[1]=='clipped' for e in bad)
    assert ['OK','stored'] in data and ['OK','press'] in data
    cells={int(e[1]):tuple(map(int,e[2:])) for e in data if e[0]=='cell'}
    assert all(w>=s+4 or (n=='59' and size==320) for size,(s,w) in cells.items())
    assert cells[320]==(18,20 if n=='59' else 22)
    if n=='65':
        assert any(e[:3]==['OK','heading','320'] and int(e[3])+4<=int(e[4]) for e in data)
    print(n,len(bad),'clipped',cells)
def hand(n):
    data=rows(n)
    bad=[e for e in data if e[0]=='FAIL']
    assert not bad,bad
    w=[e[1:] for e in data if e[0]=='work']
    assert all(r[5:7]==['true','true'] and sum(map(int,r[7:9]))==16 and r[9:12]==['0','0','左舷灯罩'] for r in w)
    assert [v for v,g in groupby(r[7] for r in w)]==['16','0','16']
    assert [v for v,g in groupby(r[12] for r in w)]==['2','1','0','2']
    assert any('船钟' in ' '.join(e) for e in data if e[0]=='notice')
    print(n,len(w),'positions',len(set(r[1] for r in w)),'server ticks')
    for v,g in groupby(w,key=lambda r:r[12]):
        a=list(g);print(v,a[0][1],a[-1][1],'block light',sorted(set(r[-1] for r in a)))
for n in sys.argv[1:]:
    if n in ('59','62','65'):menu(n)
    else: hand(n)
