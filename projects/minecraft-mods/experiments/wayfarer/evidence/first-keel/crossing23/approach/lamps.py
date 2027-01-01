"""Cross-check C's T83 and A's return in two independent closed saves, plus every lamp sample."""
import gzip,hashlib,math,sys
from pathlib import Path
from collections import Counter
from itertools import groupby
import nbtlib
from dock23 import block,chunk,state,keel_position,decode


def disk(root,returned):
    data=nbtlib.load(root/'level.dat')['Data']
    player=data['Player']
    assert not player['playerGameType'] and player['Health']==20
    drive=block(root,-28669952,119,12290048)
    owner=tuple(player['UUID'])
    assert owner==tuple(drive['Pilot'])
    shore=[block(root,x,70,-103) for x in range(12,17)]
    ship=block(root,-28669943,121,12290064)
    assert state(root,14,73,-103)['Name']=='minecraft:lantern'
    barrels=tuple(tuple(k['wayfarer:berth']) for k in [shore[0],ship])
    assert barrels[0]!=barrels[1]
    items=Counter({'minecraft:lantern':1})
    def count(stacks):
        result=Counter()
        for s in stacks:
            result[str(s['id'])]+=int(s['Count'])
        items.update(result)
        return result
    bag=count(player['Inventory'])
    hold=count(ship['Items'])
    pier,press,wheel,_,_=map(lambda b:count(b['Items']),shore)
    assert bag['minecraft:lantern']==1+returned
    assert hold['minecraft:lantern']==1 and pier['minecraft:lantern']==1-returned
    assert bag['minecraft:torch']==5 and press['minecraft:torch']==returned and wheel['minecraft:torch']==6-returned
    assert items['minecraft:lantern']==4 and items['minecraft:torch']==11
    for region in (root/'entities').glob('r.*.*.mca'):
        with region.open('rb') as f:
            for i in range(1024):
                assert not any(e['id']=='minecraft:item' for e in (chunk(f,i) or {}).get('Entities',[]))
    fix=root/'data/wayfarer_last_keel.dat'
    point=keel_position(root)
    if returned:
        mark,=nbtlib.load(fix)['data']['Fixes']
        assert tuple(mark['Captain'])==owner and mark['Dimension']=='minecraft:overworld'
        assert decode(int(mark['Keel']))==tuple(map(math.floor,point))
    else:
        assert not fix.exists()
    print(int(data['Time']),hashlib.sha256((root/'level.dat').read_bytes()).hexdigest())
    print('keel',tuple(round(k,6) for k in point),'mark',fix.exists(),'items',dict(items))
    return owner,barrels,items


def audit(path):
    with gzip.open(path,'rt') as f:
        rows=[r[3:] for r in map(str.split,f) if len(r)>3 and r[2]=='lamps']
    assert len(rows)==2054 and all(int(b[0])==int(a[0])+1 for a,b in zip(rows,rows[1:]))
    assert all(r[1]!='-1' and sum(map(int,(r[1],r[2],r[9])))==3 and r[4]=='true' and r[6]=='0' for r in rows)
    key=lambda r:(int(r[1]),int(r[2]),int(r[9]),r[7]=='true',r[8]=='true')
    sequence=[(int(next(group)[0]),*values) for values,group in groupby(rows,key)]
    assert sequence==[(14380,1,1,1,True,True),(14839,1,1,1,False,False),
                      (15172,1,0,2,False,False),(15472,1,0,2,True,True),
                      (15610,1,0,2,False,False),(16130,1,0,2,True,True),(16138,0,1,2,True,True)]
    print(len(rows),'ticks. tick, shore, ship, player, docked, static')
    for r in sequence:print(*r)


if __name__=='__main__':
    assert disk(Path(sys.argv[1]),0)==disk(Path(sys.argv[2]),1)
    audit(Path(sys.argv[3]))
