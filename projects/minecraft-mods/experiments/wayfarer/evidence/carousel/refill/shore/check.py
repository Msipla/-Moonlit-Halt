"""T89 copy, only eleven new nuggets. The ship remains full throughout."""
import gzip
import json
from pathlib import Path

ROOT=Path(__file__).resolve().parent


def disk():
    a,b=(json.loads((ROOT/(name+'.json')).read_text(encoding='utf-8')) for name in ('initial','saved'))
    assert a['level']=='955df539d82d1fb7d9067f3a7e9f79d54fb00b5ebda84c51aafb89a1609013f3'
    assert a['ship']==b['ship']==[dict(Slot=0,id='minecraft:lantern',Count=2)]
    assert not a['ground'] and not b['ground']
    assert a['carried']==[s for s in b['carried'] if s['Slot']!=6]
    assert [s for s in b['carried'] if s['Slot']==6]==[dict(Slot=6,id='minecraft:iron_nugget',Count=3)]
    assert not a['12']['Items'] and b['12']['Items']==[dict(Slot=0,id='minecraft:lantern',Count=1)]
    assert a['13']['Items']==[dict(Slot=4,id='minecraft:torch',Count=1)] and not b['13']['Items']
    assert a['13']['Minimum']==b['13']['Minimum']==1
    assert all(a[k]==b[k] for k in ('14','15','16'))


def verify():
    with gzip.open(ROOT/'shore.txt.gz','rt',encoding='utf-8') as f:
        lines=f.read().splitlines()
    assert not any(s.startswith('FAIL') for s in lines)
    assert 'OK shore 1 ship 2 spare 3' in lines
    def rows(key):
        return [s.split()[1:] for s in lines if s.startswith(key+' ')]
    fixture=rows('fixture')
    assert len(fixture)==1 and fixture[0][1:]==['+11','iron_nugget','slot','6']
    hits=rows('RMB')
    assert len(hits)==3 and 'held=11' in hits[0] and 'held=3' in hits[1]
    assert all(h[1:4]==['13,','70,','-103'] for h in hits[:2])
    ticks=[int(r[0]) for r in rows('rim')]
    assert ticks==list(range(ticks[0],ticks[-1]+1))
    for key in ('frame','start'):
        vals=rows(key)
        gaps=[(int(y[-1])-int(x[-1]))/1e6 for x,y in zip(vals,vals[1:])]
        assert min(gaps)>0
        print(key,len(vals),'max',max(gaps),'over250',sum(v>250 for v in gaps))
        if key=='start':print('after site check',max(g for r,g in zip(vals,gaps) if int(r[0])>=ticks[0]))
    tables={k:rows(k) for k in ('shop','cargo','work','way','access','rim')}
    for t in tables.values():assert [int(r[0]) for r in t]==ticks
    assert any(r[2]=='true' for r in tables['access'])
    changes={}
    for shop,cargo,work,way,_,rim in zip(*tables.values()):
        assert way[4:6]==['false','false'] and way[7:9]==['20.0','true']
        assert cargo[1:]==['2','true','2'] and work[1:4]==['true']*3 and work[5]=='0'
        assert shop[7:]==['true']*4
        bag,box,bed,dial,press,raw=[list(map(int,s.split('/'))) for s in shop[1:7]]
        assert bag[0]==5 and bag[2]==2 and dial[0]==8 and not any(raw) and not any(press)
        assert rim[2:]==['3','-1','-1','true','7']
        assert box[2]+bed[2]<=1
        made=box[2]+bed[2]
        assert sum(r[1] for r in [bag,box,bed,dial,press,raw])==11-8*made
        assert bed[0]==1-made
        stage=(bag[1],bed[1],bed[2],box[2])
        changes.setdefault(stage,int(shop[0]))
        if int(rim[1])>int(hits[1][0]):assert stage==(3,0,0,1)
    assert list(changes)==[(11,0,0,0),(3,8,0,0),(3,0,1,0),(3,0,0,1)]
    print('clicks',[h[0] for h in hits],'ticks',ticks[0],ticks[-1],len(ticks),changes)


if __name__=='__main__':
    disk()
    verify()
