"""Read only the lamp station, the ship barrel and the carried items in a stopped T85 copy."""
import hashlib
import json
from pathlib import Path
import runpy
import sys

import nbtlib


def inspect(world):
    chunk=runpy.run_path(str(Path(__file__).resolve().parents[2]/"return/inspect_world.py"))['chunk']
    def entity(x,y,z):
        data=chunk(world,"region",x//16,z//16)
        return next(e for e in data['block_entities'] if (e['x'],e['y'],e['z'])==(x,y,z))
    record={'level':hashlib.sha256((world/'level.dat').read_bytes()).hexdigest()}
    for x in range(12,17):
        machine=entity(x,70,-103)
        record[str(x)]={k:v for k,v in machine.unpack().items() if k not in ('Clock','Time','wayfarer:berth')}
    record['ship']=entity(-28669952+9,119+2,12290048+16)['Items'].unpack()
    record['carried']=nbtlib.load(world/'level.dat')['Data']['Player']['Inventory'].unpack()
    drops=[]
    for cx,cz in ((0,-7),(1,-7),((-28669952+9)//16,(12290048+16)//16)):
        nearby=chunk(world,"entities",cx,cz)
        if nearby is not None:
            drops.extend(e['Item'].unpack() for e in nearby['Entities'] if e['id']=='minecraft:item')
    record['ground']=drops
    return record


if __name__=='__main__':
    print(json.dumps(inspect(Path(sys.argv[1])),ensure_ascii=False,indent=2))
