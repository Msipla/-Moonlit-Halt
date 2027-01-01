"""Read actual currents and the west desk after a save and reload."""
from pathlib import Path
import json,sys
from room import disk

def west(world):
    state=lambda x,y,z:disk.block_at(world,x,y,z)
    return {
        'daytime':int(disk.n.load(world/'level.dat')['Data']['DayTime']),
        'study':[state(17,y,z) for y in (61,62) for z in (-74,-75,-76)],
        'vents':[[state(x,y,-66) for y in range(59,68)] for x in (22,25)],
        'bunks':[state(x,60,z) for x in (18,28) for z in (-73,-72)]
    }

if __name__=='__main__':
    print(json.dumps(west(Path(sys.argv[1])),indent=2))
