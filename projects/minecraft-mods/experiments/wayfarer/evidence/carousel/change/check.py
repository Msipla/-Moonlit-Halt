"""Compare a repurposed shift cabinet with and without the new tool guide."""
from collections import Counter
from itertools import groupby
from pathlib import Path
import csv
import re
import runpy

ROOT=Path(__file__).resolve().parent
helpers=runpy.run_path(str(ROOT.parent/"priority/check.py"))
contents,films=helpers["contents"],helpers["films"]


def series(data,key):
    return [val for val,_ in groupby(r[key] for r in data)]


def trace(name,root=ROOT,*,busy_target='2'):
    def file(ext):
        return root/(name+ext)
    def read(ext):
        with file(ext).open(encoding="utf-8",newline="") as f:
            return list(csv.DictReader(f))
    actions=file("-actions.txt").read_text(encoding="utf-8").splitlines()
    log=file("-inputs.txt").read_text(encoding="utf-8").splitlines()
    assert [v.split(' ',1)[1] for v in log if re.match(r'^\d+ \d+ ',v)]==actions
    assert not any(" cmd " in s for s in actions[next(i for i,s in enumerate(actions) if " rec " in s):])
    hits=[v for v in log if ' RAY ' in v]
    assert len(hits)==sum(s.endswith(" tap") for s in actions)==13
    assert all(h.endswith(' SUCCESS') for h in hits)
    assert not any('MISS ' in s or 'Exception' in s for s in log)
    data=read(".csv")
    ticks=[int(r['world']) for r in data]
    assert ticks==list(range(ticks[0],ticks[-1]+1))
    expected=Counter(bread=3,torch=68,coal=1,comparator=1,string=1,link_rule=1,redstone=1)
    expected.update({"海盐@9":1,"岩盐@9":1,"裁霞@21":1,"裁霞@58":1})
    for r in data:
        assert r['hp']=='20.0' and r['mode']=='survival'
        assert r['paired']==r['present']==r['filtered']=='true'
        assert (r['watched'],r['knot'],r['bell'],r['clips'])==('14','1','1','6')
        assert r['chute']=='0.coal=1|' and r['lit']==r['pulse']
        stock=sum((contents(r[k]) for k in ('bag','wheel','box','chute')),Counter())
        assert stock==expected,(r['world'],stock)
        assert '岩盐@9' in r['bag'] and '海盐@9' in r['box']
    # Reject without spilling into a free dish or swapping the existing tool.
    assert sum(s.endswith(" borrow bread=2") for s in log)==1
    assert series(data,'wheel')==[
        '1.bread=1|2.torch=2|','1.bread=1|2.torch=64|',
        '1.bread=1|2.torch=64|3.裁霞@21=1|','1.bread=3|2.torch=64|3.裁霞@21=1|',
        '1.bread=2|2.torch=64|3.裁霞@21=1|','1.bread=2|2.torch=63|3.裁霞@21=1|',
        '1.bread=2|2.torch=63|','1.bread=2|2.torch=63|3.裁霞@58=1|',
        '1.bread=1|2.torch=63|3.裁霞@58=1|','1.bread=1|2.torch=62|3.裁霞@58=1|',
        '1.bread=1|2.torch=62|']
    for step in (284,437):
        samples=[r for r in data if step+3<=int(r['step'])<=step+10]
        assert samples and any(s.startswith(str(step)+' RAY ') and 'shears' in s for s in hits)
        for r in samples:
            if step==284:
                assert r['rest']=='海盐' and '裁霞@21' in r['bag']
            else:
                assert r['rest']=='裁霞' and '裁霞@21' in r['wheel'] and '裁霞@58' in r['bag']
    assert series(data,'rest')==['海盐','','裁霞']
    assert series(data,'type')==['minecraft:iron_pickaxe','','minecraft:shears']
    assert series(data,'target')==['-1','1','2','3','-1','1','2','3','-1']
    assert series(data,'remaining')==['0','12','8','0','12','8','0']
    assert series(data,'pulse')==series(data,'litGauge')==['false','true','false','true','false']
    starts=[i for i in range(1,len(data)) if data[i]['target']=='1' and data[i-1]['target']=='-1']
    assert len(starts)==2
    for i in starts:
        assert data[i-1]['pulse']=='false' and data[i]['pulse']==data[i-1]['litGauge']=='true'
    # A panel tap occurred while the first set was already in flight.
    panel=[int(h.split()[0]) for h in hits if 'x=34, y=71, z=52' in h]
    assert busy_target in ('2','3')
    assert len(panel)==1 and any(abs(int(r['step'])-panel[0])<=1 and r['target']==busy_target for r in data)
    assert all('0.' not in r['wheel'] for r in data)
    assert data[-1]['wheel']=='1.bread=1|2.torch=62|'
    assert data[-1]['box']=='0.bread=2|1.torch=4|2.海盐@9=1|3.裁霞@21=1|4.裁霞@58=1|'
    for pair in [('岩盐@9','bag'),('海盐@9','box'),('裁霞@21','wheel'),('裁霞@58','wheel')]:
        assert any(pair[0] in row[pair[1]] for row in data)
    disk=file('-disk.txt').read_text(encoding='utf-8')
    assert 'ToolRest3:' in disk and 'Name: "裁霞"' in disk and 'Watched: 14b' in disk
    assert disk.count('id: "minecraft:shears"')==2 and all(f'Damage: {n},' in disk for n in (21,58))
    assert 'ground items in 3x3 chunks 0' in file('-world.txt').read_text(encoding='utf-8')
    print(name,len(data),ticks[0],ticks[-1],'redstone starts',*[ticks[i] for i in starts])
    n=len(read('-frames.csv'))
    films(name+'-frames.csv',n,[(name,0,n-1)],root)
    return data,re.sub(r'Clock: \d+L','Clock: *',disk)


def compare():
    base,save=trace("before")
    assert (ROOT/"before-actions.txt").read_bytes()==(ROOT/"after-actions.txt").read_bytes()
    actual,cold=trace("after")
    for col in "front target stroke remaining waiting stopping wheel box bag chute litGauge lit pulse rest type".split():
        assert series(base,col)==series(actual,col),col
    assert cold==save
    print("Input, mechanical transitions and stopped inventory match.")


if __name__=="__main__":
    compare()
