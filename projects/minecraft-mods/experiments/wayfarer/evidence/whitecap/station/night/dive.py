"""Read the local water, both ladder segments and the player's inventory after stopping."""
import json, sys
from pathlib import Path

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'window'))
from room import disk

def mooring(world):
    at=lambda x,y,z:disk.block_at(world,x,y,z)
    data=disk.n.load(world/'level.dat')['Data']
    player=data['Player']
    return {'time':int(data['Time']),'day':int(data['DayTime']),
            'mode':int(player['playerGameType']),'feet':player['Pos'].unpack(),
            'lamp':at(16,67,-92),'beam':at(16,68,-92),
            'ladder':[at(17,y,-91) for y in (67,68)],
            'inventory':player['Inventory'].unpack()}

if __name__=='__main__':
    print(json.dumps(mooring(Path(sys.argv[1])),indent=2,ensure_ascii=False))
