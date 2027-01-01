"""Measure the same 507 spaces in the two command placements after the client has stopped."""
from collections import Counter
from pathlib import Path
import json, sys

from room import disk

def wet(world, template, origin):
    source=disk.n.load(template)
    steps=Counter()
    air=Counter()
    changes=Counter()
    for b in source['blocks']:
        name=source['palette'][int(b['state'])]['Name']
        pos=[int(a)+v for a,v in zip(b['pos'],origin)]
        block=disk.block_at(world,*pos)
        if name!=block['Name']:
            changes[f"{name} to {block['Name']}"]+=1
        if name=='minecraft:air':
            air[block['Name']]+=1
        elif name.endswith('_stairs'):
            assert name==block['Name']
            steps[block['Properties']['waterlogged']]+=1
    assert sum(air.values())==480 and sum(steps.values())==27
    return {'waterlogged':steps,'room':air,'changes':changes}

if __name__=='__main__':
    path,template=map(Path,sys.argv[1:])
    print(json.dumps({k:wet(path,template,(x,57,-91)) for k,x in [('staged',14),('direct',46)]},
                     indent=2,sort_keys=True))
