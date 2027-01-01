"""A real, already turning feeder and a hand each try to finish the same lamp."""
from collections import Counter
from itertools import groupby
from pathlib import Path
import csv
import re
import runpy

ROOT=Path(__file__).resolve().parent
helpers=runpy.run_path(str(ROOT.parent/'priority/check.py'))
contents,films=helpers['contents'],helpers['films']


def read(ext):
    return (ROOT/('tray'+ext)).read_text(encoding='utf-8').splitlines()


def main():
    actions=read('-actions.txt')
    log=read('-inputs.txt')
    assert [s.split(' ',1)[1] for s in log if re.match(r'^\d+ \d+ ',s)]==actions
    assert not any(' cmd ' in s for s in actions[next(i for i,s in enumerate(actions) if ' rec ' in s):])
    assert not any('MISS ' in s or 'Exception' in s or 'unexpected ' in s for s in log)
    hits=[s for s in log if ' RAY ' in s]
    assert len(hits)==sum(s.endswith(' tap') for s in actions)==9
    assert all(s.endswith(' SUCCESS') for s in hits)
    lid=[s for s in hits if 'x=38, y=71, z=52' in s]
    assert [s.split(' west ')[-1] for s in lid]==[v+' SUCCESS' for v in
            ['1 gold_nugget','6 iron_nugget','10 iron_nugget','8 iron_nugget','8 iron_nugget']]
    assert [s for s in log if ' take ' in s]==['641 take 1 lantern']
    data=list(csv.DictReader(read('.csv')))
    assert [int(r['world']) for r in data]==list(range(2016,2998))
    def seq(col):
        return [k for k,g in groupby(r[col] for r in data)]
    assert seq('mark')==['first','race','quota','again']
    assert seq('turn')==['-1','3','-1','3','-1','1','-1']
    assert seq('next')==['1','3','1'] and seq('reading')==['4','3','4']
    assert seq('stock')==['0','1','0','1']
    assert [int(r['stamp']) for r in data if r['stamp']!='0']==list(range(1,32))*2
    assert [int(r['progress']) for r in data if r['progress']!='0']==list(range(1,32))
    for r in data:
        t=int(r['world'])
        assert r['mode']=='survival' and r['hp']=='20.0'
        assert r['call']==r['calls']==r['dish']=='true' and r['paused']==r['jam']=='false'
        assert (r['minimum'],r['quota'],r['clips'])==('4','1','2')
        total=sum((contents(r[k]) for k in ('raw','press','wheel','lantern','box','bag')),Counter())
        batch=int(t>=2584)
        lights=int(t>=2272)+int(t>=2832)
        assert total==Counter(coal=3-batch,stick=3-batch,torch=6+4*batch-lights,
                              lantern=lights,iron_nugget=17-8*lights,gold_nugget=1),(t,total)
        bag=contents(r['bag'])
        assert bag['iron_nugget']==17-6*(t>=2116)-(t>=2230)-2*(t>=2251)-7*(t>=2817)
        assert bag['lantern']==(t>=2450)
        assert contents(r['box'])['lantern']==(2289<=t<2450 or t>=2849)
        wheel=contents(r['wheel'])
        assert wheel['iron_nugget']==(2230<=t<2467)
        assert wheel['torch']==5-(t>=2509)+sum(t>=2601+8*i for i in range(4))
        if 2233<=t<2268:assert r['turn']=='3'
        if 2268<=t<2457:assert r['turn']=='-1'
        bed=contents(r['lantern'])
        assert bed['iron_nugget']==6*(2116<=t<2272)+2*(2251<=t<2272)+(2467<=t<2832)+7*(2817<=t<2832)
        assert bed['torch']==(t<2272 or 2509<=t<2832)
    disk='\n'.join(read('-disk.txt'))
    assert disk.count('Items: []')==2 and disk.count('Call: 1b')==2
    assert 'Clips: 2b, Front: 1' in disk and 'Slot: 1b, id: "minecraft:torch", Count: 8b' in disk
    assert 'Slot: 1b, id: "minecraft:iron_nugget", Count: 1b' in disk
    assert disk.count('id: "minecraft:lantern", Count: 1b')==2
    assert 'ground items in 3x3 chunks 0' in read('-world.txt')
    films('tray-frames.csv',2583,[('tray',0,2582)],ROOT)
    print(len(data),'ticks, nine taps, three strokes. 17 iron in, two lamps and one spare.')


if __name__=='__main__':
    main()
