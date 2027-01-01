"""Each accepted pie uses one egg, one pumpkin and one sugar. Each honey leaves a bottle."""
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
        total=sum((contents(r[k]) for k in ('raw','press','wheel','pastry','box','bag')),Counter())
        honey=4-total['honey_bottle']
        pie=total['pumpkin_pie']-1
        assert 0<=honey<=2 and 0<=pie<=4
        expected=Counter(honey_bottle=4-honey,glass_bottle=1+honey,sugar=3+3*honey-pie,
                         pumpkin=5-pie,egg=5-pie,pumpkin_pie=1+pie,link_rule=1)
        assert total==expected,(r['world'],total,expected)
    assert 'ground items in 3x3 chunks 0' in file('-world.txt').read_text(encoding='utf-8')
    print(name,len(data),ticks[0],ticks[-1],len(hits),'hits')
    n=len(read('-frames.csv'))
    films(name+'-frames.csv',n,[(name,0,n-1)],ROOT)
    return data


def strokes(rows,key,manual,automatic):
    # A hand-taught recipe starts before the block ticks. Automatic jobs
    # start inside the block tick. Sample each on END_SERVER_TICK.
    values=[int(r[key]) for r in rows if r[key]!='0']
    assert values==list(range(2,32))*manual+list(range(1,32))*automatic,values
    assert rows[0][key]==rows[-1][key]=='0'
    assert sum(x=='0' for x in seq(rows,key))==1+manual+automatic


def stop(name):
    data=trace(name)
    assert seq(data,'clips')==['0','2']
    assert seq(data,'filter')==['false','true']
    assert seq(data,'minimum')==['0','1']
    assert seq(data,'call')==seq(data,'dish')==seq(data,'jam')==['false','true']
    assert seq(data,'rawTurn')==['-1']
    strokes(data,'progress',1,0)
    assert all(r['press']=='14.glass_bottle=1|' and r['jam']=='true' for r in data[-40:])
    assert contents(data[-1]['wheel'])==Counter(egg=4,pumpkin=4,sugar=4)
    return data


def trade(name,last):
    data=trace(name)
    for key in 'raw press minimum call dish wheel clips filter pastry box bag'.split():
        assert data[0][key]==last[key],key
    assert seq(data,'jam')==['true','false']
    assert seq(data,'clips')==['2','10']
    assert seq(data,'box')==['-','0.pumpkin_pie=1|']*4
    strokes(data,'progress',0,1)
    strokes(data,'stamp',1,3)
    assert contents(data[-1]['wheel'])==Counter(egg=1,pumpkin=1,sugar=4,glass_bottle=3)
    assert data[-1]['press']==data[-1]['pastry']=='-'
    assert contents(data[-1]['bag'])==Counter(sugar=1,pumpkin_pie=4,link_rule=1)
    return data


def readback(name):
    s=(ROOT/(name+'-disk.txt')).read_text(encoding='utf-8')
    assert 'Recipe: "minecraft:sugar_from_honey_bottle"' in s
    assert 'Dish: 1b' in s and 'Filtered: 1b' in s and 'Jam:' not in s
    if name in ('stopped','lift'):
        assert 'Slot: 14b, id: "minecraft:glass_bottle", Count: 1b' in s
        assert 'Clips: 2b' in s
    else:
        assert 'Slot: 3b, id: "minecraft:glass_bottle", Count: 3b' in s
        assert 'Recipe: "minecraft:pumpkin_pie"' in s and 'Clips: 10b' in s
        assert s.count('Items: []')==2 and s.count('Call: 1b')==2
    return re.sub(r'(Clock|Time): \d+L',r'\1: *',s)


def counter(data):
    def bottles(r):
        return contents(r['wheel'])['glass_bottle']
    sample=next(i for i,r in enumerate(data) if bottles(r)==1)
    mark=next(i for i,r in enumerate(data) if r['clips']=='10')
    returned=next(i for i,r in enumerate(data) if bottles(r)==2)
    assert sample<mark<=returned
    assert all(r['jam']=='true' and r['press']=='14.glass_bottle=1|' for r in data[:returned])
    assert data[returned]['jam']=='false' and data[returned]['press']=='-'
    assert [n for n,_ in groupby(bottles(r) for r in data)]==[0,1,2,3]
    assert seq(data,'turn')==['-1']+['2','-1','1','-1','0','-1']*3
    assert seq(data,'rawTurn')==['-1','0','-1']
    assert seq(data,'stock')==['0','1']*4
    assert all(r['rawTurn']=='-1' and int(r['progress'])==0 for r in data if r['mark']!='sale3')
    assert all(r['reading']=='1' for r in data if r['press']=='-' and bottles(r)==3)
    assert any(r['progress']!='0' and r['stamp']!='0' for r in data)
    print('bottle placed, pinned, joined by remainder',*[data[i]['world'] for i in (sample,mark,returned)])


if __name__=='__main__':
    first=stop('stopped')
    assert (ROOT/'stopped-actions.txt').read_bytes()==(ROOT/'lift-actions.txt').read_bytes()
    lifted=stop('lift')
    for key in 'raw press minimum reading call dish jam wheel clips filter pastry box bag'.split():
        assert seq(first,key)==seq(lifted,key),key
    assert readback('stopped')==readback('lift')
    assert (ROOT/'control-actions.txt').read_bytes()==(ROOT/'tray-actions.txt').read_bytes()
    old=trade('control',first[-1])
    new=trade('tray',first[-1])
    counter(old)
    counter(new)
    assert readback('control')==readback('tray')
    for key in 'raw rawTurn press minimum reading progress call dish jam wheel clips turn next filter pastry quota stock stamp calls paused box bag'.split():
        assert seq(old,key)==seq(new,key),key
    print('Two independent loads match by input, transition sequence and stopped inventory.')
