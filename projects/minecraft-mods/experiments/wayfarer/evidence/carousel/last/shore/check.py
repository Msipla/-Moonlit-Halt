"""Read the survival shore visit including the two rejected placements."""
from itertools import groupby
import gzip
import json
from pathlib import Path
import re

ROOT=Path(__file__).resolve().parent


def disk():
    a,b=(json.loads((ROOT/(name+'.json')).read_text(encoding='utf-8')) for name in ('initial','saved'))
    assert a['level']=='60b6588e72a7a10a9cf16e0cee74887517289a7b11441059a587e3fb96fd89ff'
    assert a['ship']==b['ship']==[dict(Slot=0,id='minecraft:lantern',Count=1)]
    assert not a['ground'] and not b['ground']
    assert [s for s in a['carried'] if s['Slot']!=6]==b['carried']
    assert [s for s in a['carried'] if s['Slot']==6]==[dict(Slot=6,id='minecraft:iron_nugget',Count=1)]
    assert not a['12']['Items'] and b['12']['Items']==b['ship']
    assert a['13']['Items']==[dict(Slot=i,id='minecraft:'+('torch' if i==4 else 'iron_nugget'),Count=1) for i in range(8)]
    assert not b['13']['Items']
    assert a['15']==b['15'] and a['16']==b['16']
    assert a['14']['Front']==1 and b['14']['Front']==0
    assert a['14']['Items']==b['14']['Items']==[dict(Slot=3,id='minecraft:torch',Count=5)]
    assert a['14']['Clips']==b['14']['Clips']==8


def verify():
    with gzip.open(ROOT/'shore.txt.gz','rt',encoding='utf-8') as f:
        lines=f.read().splitlines()
    assert not any(s.startswith('FAIL') for s in lines)
    assert 'OK one each' in lines
    def rows(key):
        return [s.split()[1:] for s in lines if s.startswith(key+' ')]
    def times(key):
        return [int(r[-1]) for r in rows(key)]
    hits=rows('RMB')
    assert len(hits)==4
    taps=[int(r[0]) for r in hits]
    points=[re.search(r'at=\(([^,]+), [^,]+, ([^)]+)\)', ' '.join(hit)) for hit in hits]
    for v,(x,z) in zip(points,[(14.77,-102.5),(14.5,-102.5),(14.5,-102.23)]):
        assert abs(float(v[1])-x)<.012 and abs(float(v[2])-z)<.012
    for key in ('frame','start'):
        vals=times(key)
        assert all(y>x for x,y in zip(vals,vals[1:]))
        gaps=[(y-x)/1e6 for x,y in zip(vals,vals[1:])]
        print(key,len(vals),'max',max(gaps),'over250',sum(v>250 for v in gaps))
    ticks=[int(r[0]) for r in rows('rim')]
    assert ticks==list(range(ticks[0],ticks[-1]+1))
    tables={k:rows(k) for k in ('shop','cargo','work','way','access','rim')}
    for t in tables.values():assert [int(r[0]) for r in t]==ticks
    def seq(data):
        return [k for k,g in groupby(data)]
    assert seq(r[2] for r in tables['rim'])==['1','0']
    assert seq(r[3] for r in tables['rim'])==['-1','0','-1']
    assert seq(r[4] for r in tables['rim'])==['-1','0','-1']
    assert any(r[2]=='true' for r in tables['access'])
    transitions={}
    for shop,cargo,work,way,_,rim in zip(*tables.values()):
        assert rim[5:]==['true','4'] and way[4:6]==['false','false'] and way[7:9]==['20.0','true']
        assert cargo[1:]==['1','true','2'] and work[1:4]==['true']*3 and work[5]=='0'
        assert shop[7:]==['true']*4
        bag,box,bed,dial,press,raw=[list(map(int,s.split('/'))) for s in shop[1:7]]
        assert bag[0]==5 and bag[2]==2 and dial[0]==5 and raw[3:5]==[1,1]
        assert not any(press)
        assert box[2]+bed[2]<=1
        made=box[2]+bed[2]
        assert sum(r[1] for r in [bag,box,bed,dial,press,raw])==8*(1-made)
        assert bed[0]==1-made
        if int(rim[1])<taps[2]-1:assert bag[1]==1 and bed[1]==7 and dial[1]==0
        for key,hit in [('placed',dial[1]),('ready',bed[1]==8),('made',bed[2]),('stored',box[2])]:
            if hit:transitions.setdefault(key,int(shop[0]))
    assert list(transitions)==['placed','ready','made','stored']
    print('taps',taps,'world',ticks[0],ticks[-1],len(ticks),transitions)


if __name__=='__main__':
    disk()
    verify()
