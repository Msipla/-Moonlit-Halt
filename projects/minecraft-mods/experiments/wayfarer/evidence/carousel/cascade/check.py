"""Verify per-tick inventories, press strokes, manual actions and presentation timing."""
from collections import Counter
from itertools import groupby
from pathlib import Path
import csv
import re
import runpy

ROOT=Path(__file__).resolve().parent
helper=runpy.run_path(str(ROOT.parent/'priority'/'check.py'))
contents,films=helper['contents'],helper['films']
boxes="raw press wheel lantern box bag".split()


def seq(data,col):
    return [x for x,_ in groupby(r[col] if isinstance(col,str) else col(r) for r in data)]


def amount(box,item):
    return lambda r:contents(r[box])[item]


def trace(name):
    def file(ext):
        return ROOT/(name+ext)

    def read(ext):
        with file(ext).open(encoding="utf-8",newline="") as f:
            return list(csv.DictReader(f))

    data=read(".csv")
    actions=file("-actions.txt").read_text(encoding="utf-8").splitlines()
    inputs=file("-inputs.txt").read_text(encoding="utf-8").splitlines()
    rec=next(i for i,s in enumerate(actions) if " rec " in s)
    assert not any(" cmd " in s for s in actions[rec:])
    assert [s.split(" ",1)[1] for s in inputs if re.match(r"^\d+ \d+ ",s)]==actions
    taps=[s for s in inputs if " RAY " in s]
    assert len(taps)==sum(s.endswith(" tap") for s in actions) and all(s.endswith(" SUCCESS") for s in taps)
    assert all("Exception" not in s and "MISS " not in s for s in inputs)
    ticks=[int(r['world']) for r in data]
    assert ticks==list(range(ticks[0],ticks[-1]+1))
    for r in data:
        assert r['mode']=='survival' and r['hp']=='20.0'
        count=sum((contents(r[k]) for k in boxes),Counter())
        # Reverse completed recipes only. A part in flight still belongs to one inventory.
        if name=='supply':
            a,b=4-count['coal'],count['lantern']-1
            expected=Counter(coal=4-a,stick=4-a,torch=3+4*a-b,iron_nugget=17-8*b,lantern=1+b,link_rule=1)
        else:
            a,b=5-count['coal'],0
            expected=Counter(coal=5-a,stick=5-a,torch=1+4*a,lantern=1,link_rule=1)
        assert a in (0,1) and b in (0,1) and count==expected,(ticks[0],r['world'],count,expected)
    n=len(read('-frames.csv'))
    assert 'ground items in 3x3 chunks 0' in file('-world.txt').read_text(encoding='utf-8')
    print(name,len(ticks),ticks[0],ticks[-1])
    films(name+'-frames.csv',n,[(name,0,n-1)],ROOT)
    return data


def supply():
    data=trace("supply")
    assert seq(data,'paused')==['true','false']
    assert seq(data,'calls')==['true','false','true']
    assert seq(data,'clips')==['0','2']
    assert seq(data,'minimum')==['0','1']
    assert seq(data,'dish')==['false','true']
    assert seq(data,'call')==['false','true']
    assert seq(data,'jam')==['false']
    assert seq(data,'reading')==['0','1','0','1']
    assert seq(data,'stock')==['-1','1','0','1']
    assert seq(data,amount('box','lantern'))==[1,0,1]
    assert seq(data,amount('bag','lantern'))==[0,1]
    assert seq(data,amount('wheel','torch'))==[0,2,1,2,3,4,5]
    assert seq(data,amount('wheel','iron_nugget'))==[0,*range(17,8,-1)]
    assert seq(data,amount('press','torch'))==[0,4,3,2,1,0]
    for key in ('progress','stamp'):
        assert seq(data,lambda r:int(r[key]))==[*range(32),0]
    def first(test):
        return next(i for i,r in enumerate(data) if test(r))
    take=first(lambda r:r['box']=='-')
    last=first(lambda r:amount('wheel','torch')(r)==1)
    feed=first(lambda r:r['rawTurn']!='-1')
    refill=first(lambda r:amount('wheel','torch')(r)==5)
    done=first(lambda r:r['box']!='-' and r['stock']=='1' and amount('bag','lantern')(r)==1)
    assert take<last<feed<refill<done
    assert all(r['turn']=='-1' and r['lantern']=='-' for r in data[:take])
    assert data[refill]['reading']=='1' and data[refill]['press']=='-'
    assert data[done-1]['box']=='-' and data[done]['box']!='-'
    assert len(data)-done>300
    assert all(r['turn']==r['rawTurn']=='-1' and r['press']==r['lantern']=='-' for r in data[done:])
    print('take, last loose torch, call, refill, done',*[data[i]['world'] for i in (take,last,feed,refill,done)])


if __name__=="__main__":
    supply()
