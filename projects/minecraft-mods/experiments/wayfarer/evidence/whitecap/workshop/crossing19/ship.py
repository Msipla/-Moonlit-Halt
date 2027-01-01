"""Read the fixed berth furniture and both halves of the door on a stopped test world."""
from pathlib import Path
import sys,json
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'market'/'joint'))
from disk import n,block_at,read

def ship(path):
    data=n.load(path/'level.dat')['Data']
    owner=data['Player']
    x,y,z=-28669952,119,12290048
    record={'day':int(data['DayTime']),'cycle':str(data['GameRules']['doDaylightCycle']),
            'spawn':{k:owner[k].unpack() for k in owner if k.startswith('Spawn')},
            'mode':int(owner['playerGameType']),
            'pantry':read(path,x+6,y+2,z+8)}
    for i in (-4,-5,-6):
        record[f'wall {i}']=block_at(path,x+i,y+4,z+16)
    for j in (2,3):
        record[f'door {j}']=block_at(path,x,y+j,z-11)
    for i in (-4,4):
        for j in range(-16,-12):
            record[f'watch {i} {j}']=block_at(path,x+i,y+3,z+j)
    return record

if __name__=='__main__':
    print(json.dumps(ship(Path(sys.argv[1])),indent=2,ensure_ascii=False))
