"""Read a stopped copy of the lighthouse station (nbtlib, world directory)."""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / 'market' / 'joint'))
from disk import block_at, read


def cell(world,x):
    state=block_at(world,x,70,-103)
    contents=None if state['Name']=='minecraft:air' else read(world,x,70,-103)
    # Compare the binding to the beacon in freight.py without printing its UUID.
    if contents and contents.pop('wayfarer:berth',None) is not None:
        contents['paired']=True
    return dict(block=state, data=contents)


def snapshot(world):
    return {
        'crossing': [block_at(world, x, y, z)['Name']
                     for x in range(12,18) for z in (-102,-101) for y in (70,71)],
        'ceiling': [block_at(world, x, y, -103) for x in range(12,17) for y in (72,73,74)],
        'landing': block_at(world, 12, 69, -102),
        'cabinet': [cell(world,x)
                    for x in range(12, 17)],
        'terrace': [block_at(world, x, 70, -106) for x in range(12, 17)],
    }


if __name__ == '__main__':
    print(json.dumps(snapshot(Path(sys.argv[1])), ensure_ascii=False, indent=2))
