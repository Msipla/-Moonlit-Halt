"""After stopping the client, inspect the structure in a disposable world. Requires nbtlib."""
from functools import lru_cache
from pathlib import Path
import json, sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2]/'market'/'joint'))
import disk

raw = disk.chunk
@lru_cache(None)
def column(world, x, z):
    return raw(world,x*16,z*16)
disk.chunk=lambda w,x,z:column(w,x//16,z//16)

def readback(world, template):
    tag=disk.n.load(template)
    spots=set()
    air=steps=total=0
    changes=[]
    shades=[]
    for block in tag['blocks']:
        state=tag['palette'][int(block['state'])].unpack()
        x,y,z=(int(a)+b for a,b in zip(block['pos'],(14,57,-91)))
        assert (x,y,z) not in spots and 'nbt' not in block
        spots.add((x,y,z))
        result=disk.block_at(world,x,y,z)
        name=state['Name']
        if name=='minecraft:air': air+=1
        if name.endswith('_stairs'):
            steps+=1
            assert result['Properties']['waterlogged']=='false'
        if z==-69 and 20<=x<=26 and y in (61,62):
            shades.append([x,y,result['Properties']])
        if name!=result['Name']:
            changes.append([x,y,z,name,result['Name']])
        total+=1
    data=disk.n.load(world/'level.dat')['Data']
    return dict(time=int(data['Time']),mode=int(data['Player']['playerGameType']),
                feet=data['Player']['Pos'].unpack(),cells=total,air=air,stairs=steps,
                changes=changes,circuit=sorted(shades))

if __name__=='__main__':
    print(json.dumps(readback(Path(sys.argv[1]),Path(sys.argv[2])),indent=2))
