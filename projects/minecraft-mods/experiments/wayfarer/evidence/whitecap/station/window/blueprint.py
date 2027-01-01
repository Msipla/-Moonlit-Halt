"""Rebuild the add-on and check the skiff landing, shell and bedrooms against both templates."""
from pathlib import Path
from tempfile import TemporaryDirectory

import nbtlib as n
import steps
import window

structures=Path(__file__).resolve().parents[4]/'src/main/resources/data/wayfarer/structures'

def blocks(tag, offset):
    result={}
    assert not tag['entities']
    for b in tag['blocks']:
        assert 'nbt' not in b
        pos=tuple(int(a)+v for a,v in zip(b['pos'],offset))
        assert pos not in result
        result[pos]=tag['palette'][int(b['state'])].unpack()
    return result

def check():
    source=n.load(structures/'whale_window.nbt')
    with TemporaryDirectory() as temp:
        dest=Path(temp)/'window.nbt'
        window.companionway()
        window.gallery()
        window.reef()
        window.save(dest)
        assert n.load(dest)==source
        blank=Path(temp)/'steps.nbt'
        steps.prepare(dest,blank)
        assert n.load(blank)==n.load(structures/'whale_steps.nbt')
    station=blocks(n.load(structures/'lantern.nbt'),(12,63,-112))
    room=blocks(source,(14,57,-91))
    assert room.keys().isdisjoint(station)
    glass=blocks(n.load(structures/'whale_steps.nbt'),(14,57,-91))
    stairs={p for p,b in room.items() if b['Name'].endswith('_stairs')}
    assert len(stairs)==27 and stairs==glass.keys()
    assert all(b=={'Name':'minecraft:glass'} for b in glass.values())
    assert sum(y<68 for x,y,z in stairs)==24
    for x in (22,23):
        assert (x,68,-92) in station and (x,68,-91) in room
        for z in (-92,-91):
            for y in (69,70):
                assert (x,y,z) not in station and (x,y,z) not in room
    for x,front in [(18,'east'),(28,'west')]:
        for z in (-73,-72):
            bed=room[x,60,z]
            assert bed['Name']=='wayfarer:day_berth' and bed['Properties']['facing']==front
            assert room[x,61,z]['Name']=='minecraft:air'
    for x in (22,25):
        assert room[x,58,-66]['Name']=='minecraft:soul_sand'
        assert all((x,y,-66) not in room for y in range(59,68))
    # Open cells cannot touch unassigned water through the side, ceiling or stair back.
    for (x,y,z),cell in room.items():
        name=cell['Name']
        if y>=68:continue
        if name=='minecraft:air' or name.endswith('_stairs') or (name.startswith('wayfarer:')
                  and name not in ('wayfarer:teak_floor','wayfarer:ribbed_ceiling')):
            for dx,dy,dz in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)):
                if y+dy<68:
                    assert (x+dx,y+dy,z+dz) in room,(x,y,z,name)
    print('No overlap with',len(station),'station positions. Berths, shell and rising water lanes checked.')

if __name__=='__main__':
    check()
