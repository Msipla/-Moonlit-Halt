"""Check the seven-and-one lantern refill against the same inputs before and after."""
from collections import Counter
from itertools import groupby
from pathlib import Path
import csv
import re
import runpy

ROOT=Path(__file__).resolve().parent
helpers=runpy.run_path(str(ROOT.parent/'priority/check.py'))
contents,films=helpers['contents'],helpers['films']


def seq(data,col):
    return [v for v,_ in groupby(r[col] for r in data)]


def trace(name):
    def file(ext):
        return ROOT/(name+ext)
    def read(ext):
        with file(ext).open(encoding='utf-8',newline='') as f:
            return list(csv.DictReader(f))
    actions=file('-actions.txt').read_text(encoding='utf-8').splitlines()
    log=file('-inputs.txt').read_text(encoding='utf-8').splitlines()
    assert [s.split(' ',1)[1] for s in log if re.match(r'^\d+ \d+ ',s)]==actions
    assert all(' cmd ' not in s for s in actions[next(i for i,s in enumerate(actions) if ' rec ' in s):])
    assert not any('MISS ' in s or 'Exception' in s or 'unexpected ' in s for s in log)
    hits=[s for s in log if ' RAY ' in s]
    assert len(hits)==sum(s.endswith(' tap') for s in actions)
    assert all(s.endswith(' SUCCESS') for s in hits)
    data=read('.csv')
    ticks=[int(r['world']) for r in data]
    assert ticks==list(range(ticks[0],ticks[-1]+1))
    for r in data:
        assert r['hp']=='20.0' and r['mode']=='survival'
        total=sum((contents(r[k]) for k in ('raw','press','wheel','lantern','box','bag')),Counter())
        done=total['lantern']
        assert done in (0,1)
        assert total==Counter(coal=3,stick=3,torch=6-done,iron_nugget=8-8*done,
                              gold_nugget=1,lantern=done),(r['world'],total)
        assert r['clips']=='2'
        assert r['raw']=='0.coal=3|1.stick=3|' and r['rawTurn']=='-1' and r['press']=='-'
        assert r['call']==r['calls']==r['dish']=='true' and r['paused']==r['jam']=='false'
        assert r['minimum']==r['reading']=='4' and r['quota']=='1'
        assert r['wheel'].startswith('1.torch=5|')
    assert 'ground items in 3x3 chunks 0' in file('-world.txt').read_text(encoding='utf-8')
    assert seq(data,'mark')==['shop','wrong','return']
    first=next(int(r['world']) for r in data if 'iron_nugget' in r['wheel'])
    start=next(int(r['world']) for r in data if r['turn']=='3')
    assert start-first=={'before':3,'after':0}[name]
    assert seq(data,'next')==['1','3']
    assert seq(data,'turn')==['-1']+['3','-1']*8
    assert [len(list(g)) for k,g in groupby(data,key=lambda r:r['turn']) if k=='3']==[28]+[10]*7
    assert seq(data,'box')==['-','0.lantern=1|'] and seq(data,'stock')==['0','1']
    assert [int(r['stamp']) for r in data if r['stamp']!='0']==list(range(1,32))
    assert seq(data,'bag')==['0.iron_nugget=7|1.iron_nugget=1|2.gold_nugget=1|',
                             '1.iron_nugget=1|2.gold_nugget=1|','2.gold_nugget=1|']
    assert len(hits)==5 and all('x=37, y=71, z=52' in hit for hit in hits[:4])
    x=[float(h.split('} (')[1].split(',')[0]) for h in hits[:4]]
    assert all(abs(u-v)<.01 for u,v in zip(x,[37.2,37.2,37.5,37.8]))
    assert all('1 iron_nugget' in hit for hit in hits[1:4])
    wrong=[r for r in data if r['mark']=='wrong']
    assert len(wrong)>90
    assert all(r['turn']=='-1' and r['wheel']=='1.torch=5|' and r['bag'].startswith('1.iron_nugget=1|')
               and contents(r['lantern'])==Counter(iron_nugget=7,torch=1) for r in wrong)
    events=[]
    for k,g in groupby(data,key=lambda r:contents(r['lantern'])['iron_nugget']):
        events.append((k,int(next(g)['world'])))
    assert [k for k,t in events]==list(range(9))+[0]
    placed=next(int(r['world']) for r in data if r['bag']=='2.gold_nugget=1|')
    ready=events[-2][1]
    made=next(int(r['world']) for r in data if r['lantern']=='9.lantern=1|')
    stored=next(int(r['world']) for r in data if r['box']!='-')
    assert int(wrong[-1]['world'])<placed<ready<made<stored
    print(name,len(data),ticks[0],ticks[-1],len(hits),'hits',events,'last',placed,ready,made,stored)
    n=len(read('-frames.csv'))
    films(name+'-frames.csv',n,[(name,0,n-1)],ROOT)
    disk=file('-disk.txt').read_text(encoding='utf-8')
    assert 'Clips: 2b, Front: 3' in disk and 'Slot: 1b, id: "minecraft:torch", Count: 5b' in disk
    assert 'Slot: 0b, id: "minecraft:lantern", Count: 1b' in disk
    assert disk.count('Items: []')==2 and disk.count('Call: 1b')==2
    assert 'bag [{Slot: 2b, id: "minecraft:gold_nugget", Count: 1b}]' in disk
    cols='raw rawTurn press minimum reading progress call dish jam wheel clips turn next lantern quota stock stamp calls paused box bag'.split()
    states=[k for k,g in groupby(data,key=lambda r:tuple(r[c] for c in cols))]
    return actions,states,re.sub(r'(Clock|Time): \d+L',r'\1: *',disk)


if __name__=='__main__':
    before=trace('before')
    after=trace('after')
    assert before[0]==after[0] and before[2]==after[2]
    # The first tap coincided with the eight-tick poll only in the second run.
    # Keep the extra idle state and assert the exact one-column difference.
    assert len(before[1])==52 and len(after[1])==51
    idle,turning=before[1][1:3]
    assert idle[9]=='1.torch=5|3.iron_nugget=7|' and idle[11]=='-1'
    assert idle[:11]+('3',)+idle[12:]==turning
    assert before[1][:1]+before[1][2:]==after[1]
    print('One extra idle state before first turn. Other 51 states and saved inventories match.')
