"""Replay Mariner's T88/T89 actions, then optionally check the source and both save directories."""
from pathlib import Path
from collections import Counter
from itertools import groupby
import math,hashlib,sys,gzip

here=Path(__file__).resolve().parent
sys.path.insert(0,str(here/'../../crossing23/approach'))
sys.path.insert(0,str(here.parent))
from clocks24 import cost
from dock23 import block,chunk,state,keel_position,decode,clock,nbtlib
stopped='船还在动，停稳后再点。原设置不变。'
accepted='只收 灯笼 · 船桶补到 2 件就停，副手样品保留。'

def disk(root,extra):
    data=nbtlib.load(root/'level.dat')['Data']
    p=data['Player']
    assert p['Health']==20 and p['playerGameType']==0
    drive=block(root,-28669952,119,12290048)
    owner=tuple(p['UUID'])
    assert tuple(drive['Pilot'])==owner
    source=block(root,12,70,-106)['Freight']
    dest=block(root,-28669943,121,12290061)['Freight']
    ship=block(root,-28669943,121,12290064)
    shore=[block(root,x,70,-103) for x in range(12,17)]
    assert state(root,14,73,-103)['Name']=='minecraft:lantern'
    assert owner==tuple(dest['Owner'])==tuple(source['Owner'])
    assert tuple(dest['Seal'])==tuple(ship['wayfarer:berth'])
    assert tuple(source['Seal'])==tuple(shore[0]['wayfarer:berth'])
    assert tuple(dest['Seal'])!=tuple(source['Seal'])
    request=dest['Request']
    assert request['id']=='minecraft:lantern' and request['Count']==1+extra
    total=Counter({'minecraft:lantern':1})
    def count(stacks):
        result=Counter()
        for s in stacks:
            result[str(s['id'])]+=int(s['Count'])
        total.update(result)
        return result
    bag=count(p['Inventory'])
    hold=count(ship['Items'])
    pier,press,wheel,_,stock=[count(b['Items']) for b in shore]
    assert bag['minecraft:lantern']==2 and bag['wayfarer:link_rule']==1
    assert hold['minecraft:lantern']==1+extra and pier['minecraft:lantern']==1-extra
    assert bag['minecraft:torch']==5 and press['minecraft:torch']==extra and wheel['minecraft:torch']==5+3*extra
    assert stock['minecraft:coal']==stock['minecraft:stick']==1-extra
    assert total['minecraft:lantern']==5 and total['minecraft:torch']==10+4*extra
    for region in sorted((root/'entities').glob('r.*.*.mca')):
        with region.open('rb') as f:
            for i in range(1024):
                assert not any(e['id']=='minecraft:item' for e in (chunk(f,i) or {}).get('Entities',[]))
    fix=root/'data/wayfarer_last_keel.dat'
    point=keel_position(root)
    if fix.exists():
        mark,=nbtlib.load(fix)['data']['Fixes']
        assert tuple(mark['Captain'])==owner and mark['Dimension']=='minecraft:overworld'
        assert decode(int(mark['Keel']))==tuple(map(math.floor,point))
    print(root.name,'time',int(data['Time']),'target',int(request['Count']),'offhand',
          sum(int(i['Count']) for i in p['Inventory'] if i['Slot']==-106 and i['id']=='minecraft:lantern'),
          'keel',tuple(round(k,6) for k in point),'recorded',fix.exists())
    print('level.dat',hashlib.sha256((root/'level.dat').read_bytes()).hexdigest(),'items',dict(total))
    def canonical(t):
        return tuple(sorted((k,canonical(v)) for k,v in t.items())) if isinstance(t,dict) else t.snbt()
    if extra:
        total.subtract({'minecraft:torch':4})
        total.update({'minecraft:coal':1,'minecraft:stick':1})
    return owner,total,canonical(source),canonical({k:v for k,v in dest.items() if k!='Request'})


def replay(name,extra):
    with gzip.open(here/(name+'.txt.gz'),'rt') as f:
        events=[s.split() for s in f if s.strip()]
    def rows(tag):return [r for r in events if r[0]==tag]
    cargo,travel=rows('cargo'),rows('trim')
    print(name,'samples',len(travel))
    assert len(cargo)==len(travel)>2000 and len(rows('done'))==1
    assert all(c[1]==t[1] for c,t in zip(cargo,travel))
    assert all(int(b[1])==int(a[1])+1 for a,b in zip(travel,travel[1:]))
    assert all(float(r[14])==20 and r[12]=='false' and r[18]=='1' and r[17]=='5' for r in travel)
    assert all(r[11]=='true' for r in travel if r[19]=='true')
    assert [r[1] for r in rows('OK') if r[1] in ('open','close')]==['open','close']*4
    print('cruising with passage open',sum(r[19]=='true' and r[15]=='false' for r in travel))
    assert all(int(c[4])+int(c[5])+int(c[6])+int(c[8])==4 for c in cargo)
    assert [s[1:] for s in rows('FAIL')]==([] if extra else [['delivery','receipt']])
    assert all(['OK',i] in events for i in ['ashore','close','open'])
    sequence=[(int(s[1]),*k) for k,g in groupby(cargo,lambda t:tuple(map(int,t[4:9]))) for s in [next(g)]]
    print('world shore aboard player offhand cursor',sequence)
    assert sequence[0][1:]==(1,1,2,1,0) and sequence[-1][1:]==(1-extra,1+extra,2,2,0)
    assert sum(a[4]!=b[4] for a,b in zip(cargo,cargo[1:]))==extra
    assert all(r[4]==r[20]=='true' and c[2]=='2' and c[3]=='0' for i,(r,c) in enumerate(zip(travel,cargo))
               if i and c[4]!=cargo[i-1][4])
    press=[(int(next(g)[1]),k) for k,g in groupby(cargo,lambda t:tuple(map(int,t[9:12])))]
    print('press torch, wheel torch, wheel coal',press)
    assert press[0][1]==(0,5,1)
    if extra:
        assert press[-1][1]==(1,8,0)
        assert int(sequence[-1][0])<=press[1][0]
        assert [s[1][2] for s in press]==sorted([s[1][2] for s in press],reverse=True)
    else:assert len(press)==1
    def point(t):return (float(t[5]),float(t[7]))
    distance=sum(math.dist(point(a),point(b)) for a,b in zip(travel,travel[1:]))
    error=math.dist(point(travel[0]),point(travel[-1]))
    print('keel travel',round(distance,6),'horizontal error',round(error,6))
    assert 170<distance<180 and error<.1
    events_at_sea=[(int(t[1]),k) for k,g in groupby(travel,lambda r:(r[4],r[19],r[20])) for t in [next(g)]]
    print('static cruise docked',events_at_sea)
    messages=[(int(r[1]),' '.join(r[2:])) for r in rows('notice')]
    order,=[n for n,s in messages if s==(accepted if extra else stopped)]
    assert not any(s==(stopped if extra else accepted) or '设置这盏灯的收货桶' in s for _,s in messages)
    frame=min(travel,key=lambda t:abs(int(t[2])-order))
    print('notice step',order,'near world',frame[1],frame[4],frame[19],frame[20])
    assert abs(int(frame[2])-order)<=2 and (frame[4]=='true')==bool(extra)
    assert (frame[19]=='true')!=bool(extra)
    assert frame[20]=='false' or extra
    for tag in ('frame','start'):
        clock(tag,rows(tag))
    clock('frame after step 163',[r for r in rows('frame') if int(r[1])>163])
    clock('server START observed',[r for r in rows('start') if int(travel[0][1])<=int(r[1])<=int(travel[-1][1])])
    cost(events)


if __name__=='__main__':
    if len(sys.argv)>1:
        source=disk(Path(sys.argv[1]),0)
        for i,path in enumerate(sys.argv[2:]):assert disk(Path(path),i)==source
    for name in ('Rush24','Rest24'):
        if (here/(name+'.txt.gz')).exists():replay(name,int(name=='Rest24'))
